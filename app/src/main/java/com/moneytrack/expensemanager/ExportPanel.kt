package com.moneytrack.expensemanager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.util.Base64
import org.json.JSONObject
import org.json.JSONArray
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.GCMParameterSpec
import java.security.SecureRandom
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

private val keys=listOf("entries","accounts","budget","currency","goals","debts","receivables","bills","recurring","customIncome","customExpense","categoryBudgets")
private fun default(k:String)=when(k){"budget"->"0";"currency"->"EGP";else->"[]"}
private fun snapshot(store:Store)=JSONObject().put("schema",1).also{obj->keys.forEach{obj.put(it,store.get(it,default(it)))}}
private fun derive(password:String,salt:ByteArray):SecretKeySpec{
    val spec=PBEKeySpec(password.toCharArray(),salt,210000,256)
    return try{SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES")}finally{spec.clearPassword()}
}
private fun seal(text:String,password:String):String{
    val random=SecureRandom();val salt=ByteArray(16).also{random.nextBytes(it)};val iv=ByteArray(12).also{random.nextBytes(it)}
    val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,derive(password,salt),GCMParameterSpec(128,iv))
    return "MTB1:"+Base64.encodeToString(salt+iv+c.doFinal(text.toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)
}
private fun unseal(text:String,password:String):String{
    require(text.startsWith("MTB1:"));val b=Base64.decode(text.removePrefix("MTB1:"),Base64.NO_WRAP);require(b.size>=44)
    val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,derive(password,b.copyOfRange(0,16)),GCMParameterSpec(128,b.copyOfRange(16,28)))
    return c.doFinal(b.copyOfRange(28,b.size)).toString(Charsets.UTF_8)
}
private fun validated(obj:JSONObject):Map<String,String>{
    require(obj.getInt("schema")==1)
    val result=keys.associateWith{obj.optString(it,default(it))}
    require(result.getValue("currency") in listOf("EGP","USD","EUR","GBP","SAR","AED","QAR","TRY"));require(result.getValue("budget").toLong() in 0..99999999999L)
    fun rows(k:String):List<JSONObject>{val a=JSONArray(result.getValue(k));require(a.length()<=50000);return (0 until a.length()).map{a.getJSONObject(it)}}
    val accounts=rows("accounts");val accountIds=if(accounts.isEmpty())setOf("cash")else accounts.map{it.getString("id")}.toSet()
    require("cash" in accountIds);require(accounts.isEmpty()||accounts.size==accountIds.size);accounts.forEach{require(it.getLong("opening") in 0..99999999999L);require(it.getString("name").isNotBlank())}
    val entries=rows("entries");require(entries.map{it.getString("id")}.toSet().size==entries.size)
    entries.forEach{e->require(e.getLong("cents") in 1..99999999999L);require(e.optString("account","cash") in accountIds);e.getBoolean("income");e.getString("category");e.getString("note");LocalDate.parse(e.getString("date"))}
    entries.filter{it.optString("transfer").isNotEmpty()}.groupBy{it.getString("transfer")}.values.forEach{pair->require(pair.size==2&&pair[0].getBoolean("income")!=pair[1].getBoolean("income")&&pair[0].getLong("cents")==pair[1].getLong("cents")&&pair[0].getString("account")!=pair[1].getString("account"))}
    listOf("goals","debts","receivables","bills").forEach{k->val r=rows(k);require(r.map{it.getString("id")}.toSet().size==r.size);r.forEach{require(it.getString("name").isNotBlank());require(it.getLong("target") in 1..99999999999L);require(it.getLong("paid") in 0..it.getLong("target"));LocalDate.parse(it.getString("due"));require(it.optString("frequency","once") in listOf("once","weekly","monthly","yearly"))}}
    listOf("customIncome","customExpense").forEach{k->val a=JSONArray(result.getValue(k));require(a.length()<=200);(0 until a.length()).forEach{require(a.getString(it).isNotBlank()&&a.getString(it).length<=60)}}
    val budgets=rows("categoryBudgets");budgets.forEach{require(it.getString("category").isNotBlank());require(it.getLong("limit") in 1..99999999999L)}
    val recurring=rows("recurring");require(recurring.map{it.getString("id")}.toSet().size==recurring.size);recurring.forEach{require(it.getLong("cents") in 1..99999999999L);require(it.getString("account") in accountIds);it.getBoolean("income");it.getString("category");it.getString("note");LocalDate.parse(it.getString("next"));require(it.getString("frequency") in listOf("daily","weekly","monthly","yearly"));require(it.getInt("anchor") in 1..31)}
    return result
}
@Composable internal fun ExportPanel(ar:Boolean,currency:String,entries:List<Entry>,accounts:List<Account>,store:Store,onRestore:()->Unit){
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var status by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    var pending by remember{mutableStateOf<Map<String,String>?>(null)}
    val csv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->if(uri!=null){busy=true;scope.launch{status=withContext(Dispatchers.IO){runCatching{
        fun quote(s:String):String {val v=if(s.firstOrNull() in listOf('=','+','-','@','\t','\r')) "'"+s else s;return "\""+v.replace("\"","\"\"")+"\""}
        val text=buildString{append("id,date,type,category,amount,currency,account,note,transfer\n");entries.forEach{e->append(listOf(e.id,e.date,if(e.income)"income"else "expense",e.category,Ledger.format(e.cents),currency,accounts.find{it.id==e.account}?.name.orEmpty(),e.note,e.transfer).joinToString(","){quote(it)});append("\n")}}
        requireNotNull(context.contentResolver.openOutputStream(uri)).use{it.write(text.toByteArray(Charsets.UTF_8))};tr(ar,"CSV saved","تم حفظ CSV")
    }.getOrElse{tr(ar,"Export failed","فشل التصدير")}};busy=false}}}
    val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->if(uri!=null){busy=true;scope.launch{status=withContext(Dispatchers.IO){runCatching{
        val doc=PdfDocument();try{val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=12f};val pages=entries.sortedByDescending{it.date}.chunked(35).ifEmpty{listOf(emptyList())}
        pages.forEachIndexed{i,pageRows->val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create());val c=page.canvas;paint.textSize=22f;c.drawText("MoneyTrack",35f,45f,paint);paint.textSize=12f;c.drawText("Income: "+Ledger.format(Ledger.total(entries,true))+" "+currency,35f,70f,paint);c.drawText("Expenses: "+Ledger.format(Ledger.total(entries,false))+" "+currency,35f,90f,paint);pageRows.forEachIndexed{j,e->c.drawText(e.date+"  "+e.category.take(25)+"  "+(if(e.income)"+"else "-")+Ledger.format(e.cents)+" "+currency,35f,120f+j*19,paint)};doc.finishPage(page)}
        requireNotNull(context.contentResolver.openOutputStream(uri)).use{doc.writeTo(it)}}finally{doc.close()};tr(ar,"PDF saved","تم حفظ PDF")
    }.getOrElse{tr(ar,"Export failed","فشل التصدير")}};busy=false}}}
    val backup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null){val pass=password;busy=true;scope.launch{status=withContext(Dispatchers.IO){runCatching{val data=seal(snapshot(store).toString(),pass);requireNotNull(context.contentResolver.openOutputStream(uri)).use{it.write(data.toByteArray())};tr(ar,"Backup saved","تم حفظ النسخة")}.getOrElse{tr(ar,"Backup failed","فشل النسخ")}};busy=false}}}
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){val pass=password;busy=true;scope.launch{
        val result=withContext(Dispatchers.IO){runCatching{val data=requireNotNull(context.contentResolver.openInputStream(uri)).use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=20_000_000);out.write(buf,0,n)};out.toString("UTF-8")};validated(JSONObject(unseal(data,pass)))}}
        pending=result.getOrNull();status=if(pending!=null)tr(ar,"Backup validated. Confirm replacement.","تم التحقق من النسخة. أكد استبدال البيانات.")else tr(ar,"Invalid backup or password.","نسخة أو كلمة مرور غير صالحة.");busy=false
    }}}
    Text(tr(ar,"Exports contain personal financial data. Save securely.","التقارير تحتوي على بيانات مالية شخصية. احفظها بأمان."))
    Button(onClick={csv.launch("MoneyTrack-transactions.csv")},enabled=!busy){Text(tr(ar,"Export CSV","تصدير CSV"))}
    Button(onClick={pdf.launch("MoneyTrack-report.pdf")},enabled=!busy){Text(tr(ar,"Export PDF","تصدير PDF"))}
    HorizontalDivider();Text(tr(ar,"Password-encrypted portable backup","نسخة احتياطية مشفرة بكلمة مرور"))
    OutlinedTextField(password,{password=it.take(128)},label={Text(tr(ar,"Password (8+ characters)","كلمة مرور (8 أحرف فأكثر)"))},visualTransformation=PasswordVisualTransformation(),singleLine=true)
    Button(onClick={backup.launch("MoneyTrack.mtb")},enabled=!busy&&password.length>=8){Text(tr(ar,"Save backup","حفظ النسخة"))}
    Button(onClick={restore.launch(arrayOf("*/*"))},enabled=!busy&&password.length>=8){Text(tr(ar,"Open backup","فتح نسخة"))}
    pending?.let{data->Text(tr(ar,"Replace existing data? A device-local recovery snapshot is saved first.","استبدال البيانات؟ سيتم حفظ نسخة استرجاع محلية أولًا."))
        Button(onClick={runCatching{store.put("recovery",snapshot(store).toString());store.replaceAll(data)}.onSuccess{pending=null;onRestore()}.onFailure{status=tr(ar,"Restore failed","فشل الاستعادة")}},enabled=!busy){Text(tr(ar,"Confirm restore","تأكيد الاستعادة"))}
        TextButton(onClick={pending=null}){Text(tr(ar,"Cancel","إلغاء"))}}
    Text(status)
}
