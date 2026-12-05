package com.moneytrack.expensemanager

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlin.math.*
import kotlinx.coroutines.delay

private val Emerald = Color(0xFF087F61)
private val Deep = Color(0xFF064638)
private val Mint = Color(0xFFA7F3D0)
private val Expense = Color(0xFFCD4545)
private val cats = listOf("Food","Transport","Shopping","Bills","Health","Other")
private val incomes = listOf("Salary","Freelance","Gift","Other")
private val arabicCats = mapOf("Food" to "الطعام","Transport" to "المواصلات","Shopping" to "التسوق","Bills" to "الفواتير","Health" to "الصحة","Other" to "أخرى","Salary" to "الراتب","Freelance" to "عمل حر","Gift" to "هدية")
internal fun tr(ar: Boolean, en: String, arabic: String) = if(ar) arabic else en
internal fun cat(ar: Boolean, value: String) = if(ar) arabicCats[value] ?: value else value

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(Store(this).get("screenSecure","false")=="true")window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val store=remember{Store(this)}
            var unlocked by remember{mutableStateOf(store.get("deviceLock","false")!="true")}
            val km=getSystemService(android.app.KeyguardManager::class.java)
            val auth=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()){r->unlocked=r.resultCode==RESULT_OK}
            fun authenticate(){km.createConfirmDeviceCredentialIntent("MoneyTrack","Unlock your financial records")?.let{auth.launch(it)}}
            LaunchedEffect(Unit){if(!unlocked)authenticate()}
            if(unlocked) MoneyTrack() else MaterialTheme{Surface(Modifier.fillMaxSize(),color=Deep){Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                Logo(Modifier.size(88.dp));Text("MoneyTrack",fontSize=28.sp,color=Color.White,fontWeight=FontWeight.Bold)
                Button(onClick={authenticate()}){Text("Unlock / فتح القفل")}
                Text("Use your device PIN, pattern or password.",color=Mint,fontSize=13.sp)
            }}}
        }
    }
}

internal class Store(context: Context) {
    private val prefs = context.getSharedPreferences("moneytrack", Context.MODE_PRIVATE)
    private val vault=Vault()
    fun get(key:String,fallback:String):String {
        val raw=prefs.getString(key,null)?:return fallback
        if(raw.startsWith("v2:"))return vault.decrypt(raw)
        put(key,raw)
        return raw
    }
    fun put(key:String,value:String){check(prefs.edit().putString(key,vault.encrypt(value)).commit())}
    fun replaceAll(values:Map<String,String>){val editor=prefs.edit();values.forEach{(k,v)->editor.putString(k,vault.encrypt(v))};check(editor.commit())}
    fun load(): List<Entry> {
        val array = JSONArray(get("entries","[]"))
        return (0 until array.length()).map {
            val o = array.getJSONObject(it)
            Entry(o.getString("id"),o.getLong("cents"),o.getBoolean("income"),o.getString("category"),o.getString("note"),o.getString("date"),o.optString("account","cash"),o.optString("transfer",""))
        }
    }
    fun save(entries: List<Entry>) {
        val array = JSONArray()
        entries.forEach { e -> array.put(JSONObject().put("id",e.id).put("cents",e.cents).put("income",e.income).put("category",e.category).put("note",e.note).put("date",e.date).put("account",e.account).put("transfer",e.transfer)) }
        put("entries",array.toString())
    }
}

@Composable private fun MoneyTrack() {
    val context = LocalContext.current
    val store = remember { Store(context) }
    var ar by remember { mutableStateOf(store.get("lang",if(java.util.Locale.getDefault().language=="ar") "ar" else "en")=="ar") }
    var dark by remember { mutableStateOf(store.get("dark","false")=="true") }
    var currency by remember { mutableStateOf(store.get("currency","EGP")) }
    var entries by remember { mutableStateOf(materializeRecurring(store,store.load())) }
    var accounts by remember { mutableStateOf(loadAccounts(store)) }
    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableIntStateOf(0) }
    var reportMonth by remember { mutableStateOf(YearMonth.now()) }
    var module by remember { mutableStateOf("") }
    var hidden by remember { mutableStateOf(false) }
    var expenseCategories by remember { mutableStateOf(loadCategories(store,false)) }
    var incomeCategories by remember { mutableStateOf(loadCategories(store,true)) }
    var budget by remember { mutableStateOf(store.get("budget","0").toLongOrNull() ?: 0L) }
    var tab by remember { mutableIntStateOf(0) }
    var splash by remember { mutableStateOf(true) }
    var editor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var delete by remember { mutableStateOf<Entry?>(null) }
    val scheme = if(dark) darkColorScheme(primary=Mint,secondary=Mint,background=Color(0xFF101B18),surface=Color(0xFF172823)) else lightColorScheme(primary=Emerald,secondary=Deep,background=Color(0xFFF3F8F5),surface=Color.White)
    MaterialTheme(colorScheme=scheme) {
        CompositionLocalProvider(LocalLayoutDirection provides if(ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            if(splash) {
                Splash(ar) { splash=false }
            } else {
                val month = YearMonth.now()
                val monthly = Ledger.monthly(entries,month)
                val spent = Ledger.total(monthly,false)
                val received = Ledger.total(monthly,true)
                val balance = accounts.sumOf{it.opening}+Ledger.total(entries,true)-Ledger.total(entries,false)
                val money: (Long)->String = { Ledger.format(it)+" "+currency }
                Scaffold(
                    topBar = { Surface(color=Deep) { Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp,14.dp),verticalAlignment=Alignment.CenterVertically) {
                        Logo(Modifier.size(36.dp))
                        Spacer(Modifier.width(10.dp))
                        Column { Text("MoneyTrack",color=Color.White,fontWeight=FontWeight.Bold,fontSize=22.sp); Text(tr(ar,"PERSONAL FINANCE","إدارة الأموال الشخصية"),color=Mint,fontSize=10.sp) }
                    } } },
                    floatingActionButton = { if(tab==0 || tab==1) FloatingActionButton(onClick={editing=null;editor=true},containerColor=Emerald,contentColor=Color.White) { Text("+",fontSize=30.sp) } },
                    bottomBar = { NavigationBar {
                        listOf(tr(ar,"Home","الرئيسية"),tr(ar,"Activity","المعاملات"),tr(ar,"Reports","التقارير"),tr(ar,"More","المزيد")).forEachIndexed { i,label ->
                            NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Text(listOf("⌂","≡","▥","⚙")[i],fontSize=24.sp)},label={Text(label,fontSize=11.sp)})
                        }
                    } }
                ) { padding ->
                    LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp,16.dp,16.dp,88.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        when(tab) {
                            0 -> {
                                item { Surface(shape=RoundedCornerShape(24.dp),color=Deep) {
                                    Column(Modifier.fillMaxWidth().padding(22.dp)) {
                                        Row(verticalAlignment=Alignment.CenterVertically){Text(tr(ar,"Total balance","إجمالي الرصيد"),Modifier.weight(1f),color=Mint);TextButton(onClick={hidden=!hidden}){Text(if(hidden)tr(ar,"Show","إظهار") else tr(ar,"Hide","إخفاء"),color=Mint)}}
                                        Text(if(hidden) "••••••" else money(balance),color=Color.White,fontSize=32.sp,fontWeight=FontWeight.Bold)
                                        Spacer(Modifier.height(14.dp))
                                        Text(month.toString(),color=Mint,fontSize=12.sp)
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                            Column(Modifier.weight(1f)) { Text(tr(ar,"Income","الدخل"),color=Mint);Text(money(received),color=Color.White,fontWeight=FontWeight.Bold) }
                                            Column(Modifier.weight(1f)) { Text(tr(ar,"Expenses","المصروفات"),color=Mint);Text(money(spent),color=Color.White,fontWeight=FontWeight.Bold) }
                                        }
                                    }
                                } }
                                item { BudgetCard(ar,budget,spent,money) }
                                item { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Text(tr(ar,"Recent transactions","آخر المعاملات"),Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=20.sp); TextButton(onClick={tab=1}) { Text(tr(ar,"See all","عرض الكل")) } } }
                                if(entries.isEmpty()) item { EmptyCard(ar) }
                                items(entries.sortedByDescending{it.date}.take(5),key={it.id}) { e -> EntryCard(e,ar,money,{if(e.transfer.isEmpty()){editing=e;editor=true}},{delete=e}) }
                            }
                            1 -> {
                                item { Text(tr(ar,"All transactions","جميع المعاملات"),fontWeight=FontWeight.Bold,fontSize=24.sp) }
                                item { OutlinedTextField(search,{search=it},label={Text(tr(ar,"Search","بحث"))},modifier=Modifier.fillMaxWidth(),singleLine=true) }
                                item { Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf(tr(ar,"All","الكل"),tr(ar,"Income","دخل"),tr(ar,"Expense","مصروف")).forEachIndexed{i,s->FilterChip(selected=typeFilter==i,onClick={typeFilter=i},label={Text(s)})}} }
                                if(entries.isEmpty()) item { EmptyCard(ar) }
                                items(entries.filter{e->(typeFilter==0||(e.transfer.isEmpty()&&e.income==(typeFilter==1)))&&(search.isBlank()||listOf(e.note,e.category,e.date,Ledger.format(e.cents),accounts.find{it.id==e.account}?.name.orEmpty()).any{it.contains(search,true)})}.sortedByDescending{it.date},key={it.id}) { e -> EntryCard(e,ar,money,{if(e.transfer.isEmpty()){editing=e;editor=true}},{delete=e}) }
                            }
                            2 -> {
                                val month=reportMonth
                                val monthly=Ledger.monthly(entries,month)
                                val spent=Ledger.total(monthly,false)
                                val received=Ledger.total(monthly,true)
                                item { Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={reportMonth=month.minusMonths(1)}){Text("‹")};Text(tr(ar,"Monthly report","التقرير الشهري")+" · "+month,Modifier.weight(1f),fontWeight=FontWeight.Bold);TextButton(onClick={reportMonth=month.plusMonths(1)}){Text("›")}} }
                                item { Insights(ar,entries,month,money,budget) }
                                item { Card { Column(Modifier.fillMaxWidth().padding(20.dp)) {
                                    Text(tr(ar,"Income vs expenses","الدخل مقابل المصروفات"),fontWeight=FontWeight.Bold)
                                    Spacer(Modifier.height(15.dp))
                                    val high = maxOf(received,spent,1L)
                                    Text(tr(ar,"Income","الدخل")+": "+money(received))
                                    LinearProgressIndicator(progress={received.toFloat()/high},modifier=Modifier.fillMaxWidth().height(10.dp),color=Emerald)
                                    Spacer(Modifier.height(16.dp))
                                    Text(tr(ar,"Expenses","المصروفات")+": "+money(spent))
                                    LinearProgressIndicator(progress={spent.toFloat()/high},modifier=Modifier.fillMaxWidth().height(10.dp),color=Expense)
                                    Spacer(Modifier.height(16.dp))
                                    Text(tr(ar,"Net cash flow","صافي التدفق النقدي")+": "+money(received-spent),fontWeight=FontWeight.Bold)
                                } } }
                                val groups = monthly.filter{!it.income&&it.transfer.isEmpty()}.groupBy{it.category}.mapValues{(_,v)->v.sumOf{it.cents}}.entries.sortedByDescending{it.value}
                                item { Text(tr(ar,"Spending by category","المصروفات حسب التصنيف"),fontWeight=FontWeight.Bold,fontSize=20.sp) }
                                if(groups.isEmpty()) item { EmptyCard(ar) }
                                items(groups,key={it.key}) { g -> Card { Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text(cat(ar,g.key)+" · "+money(g.value))
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(progress={g.value.toFloat()/maxOf(spent,1L)},modifier=Modifier.fillMaxWidth().height(8.dp))
                                } } }
                            }
                            else -> {
                                item { Text(tr(ar,"More","المزيد"),fontWeight=FontWeight.Bold,fontSize=24.sp) }
                                item { FeatureMenu(ar){module=it} }
                                item { Card { Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                    Text(tr(ar,"Language","اللغة"),fontWeight=FontWeight.Bold)
                                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                        FilterChip(selected=!ar,onClick={ar=false;store.put("lang","en")},label={Text("English")})
                                        FilterChip(selected=ar,onClick={ar=true;store.put("lang","ar")},label={Text("العربية")})
                                    }
                                    HorizontalDivider()
                                    Row(verticalAlignment=Alignment.CenterVertically) { Text(tr(ar,"Dark mode","الوضع الليلي"),Modifier.weight(1f)); Switch(checked=dark,onCheckedChange={dark=it;store.put("dark",it.toString())}) }
                                    HorizontalDivider()
                                    Text(tr(ar,"Ledger currency","عملة السجل"),fontWeight=FontWeight.Bold)
                                    Text(tr(ar,"Currency is locked after adding transactions. No exchange conversion.","تثبت العملة بعد تسجيل المعاملات. لا يوجد تحويل عملات."),fontSize=12.sp)
                                    listOf("EGP","USD","EUR","GBP","SAR","AED","QAR","TRY").chunked(3).forEach{group->
                                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){group.forEach{c->FilterChip(selected=currency==c,enabled=entries.isEmpty()&&budget==0L&&accounts.all{it.opening==0L},onClick={currency=c;store.put("currency",c)},label={Text(c)})}}
                                    }
                                } } }
                                item { BudgetSettings(ar,budget,currency) { budget=it;store.put("budget",it.toString()) } }
                                item { Card { Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text("MoneyTrack V1.2 · Build 3",fontWeight=FontWeight.Bold)
                                    Text(tr(ar,"Test build. Local records encrypted; security and device tests pending. No bank connections.","نسخة اختبارية. السجلات المحلية مشفرة، ولم تكتمل اختبارات الأمان والأجهزة. لا اتصال بالبنوك."),fontSize=13.sp)
                                } } }
                            }
                        }
                    }
                }
                if(module.isNotEmpty()) FeatureDialog(module,ar,currency,store,accounts,entries,budget,onAccounts={accounts=it;saveAccounts(store,it)},onEntries={entries=it;store.save(it)},onRestore={entries=store.load();accounts=loadAccounts(store);budget=store.get("budget","0").toLong();currency=store.get("currency","EGP");module=""},onClose={module="";expenseCategories=loadCategories(store,false);incomeCategories=loadCategories(store,true)})
                if(editor) EntryEditor(ar,editing,currency,accounts,expenseCategories,incomeCategories,onClose={editor=false},onSave={ e ->
                    entries=entries.filterNot{it.id==e.id}+e
                    store.save(entries);editor=false
                })
                delete?.let { e -> AlertDialog(onDismissRequest={delete=null},title={Text(tr(ar,"Delete transaction?","حذف المعاملة؟"))},text={Text(money(e.cents)+" · "+cat(ar,e.category))},confirmButton={TextButton(onClick={entries=entries.filterNot{it.id==e.id||(e.transfer.isNotEmpty()&&it.transfer==e.transfer)};store.save(entries);delete=null}){Text(tr(ar,"Delete","حذف"))}},dismissButton={TextButton(onClick={delete=null}){Text(tr(ar,"Cancel","إلغاء"))}}) }
            }
        }
    }
}

@Composable private fun Logo(modifier:Modifier=Modifier) {
    Canvas(modifier) {
        val w=size.width; val h=size.height
        drawRoundRect(Mint,topLeft=Offset(w*.05f,h*.05f),size=Size(w*.90f,h*.90f),cornerRadius=CornerRadius(w*.22f))
        drawRoundRect(Deep,topLeft=Offset(w*.19f,h*.30f),size=Size(w*.63f,h*.48f),cornerRadius=CornerRadius(w*.10f))
        val points=listOf(Offset(w*.28f,h*.65f),Offset(w*.41f,h*.48f),Offset(w*.53f,h*.56f),Offset(w*.70f,h*.36f))
        points.zipWithNext().forEach { (a,b)->drawLine(Mint,a,b,w*.055f,StrokeCap.Round) }
        drawLine(Mint,Offset(w*.57f,h*.36f),Offset(w*.70f,h*.36f),w*.055f,StrokeCap.Round)
        drawLine(Mint,Offset(w*.70f,h*.36f),Offset(w*.70f,h*.49f),w*.055f,StrokeCap.Round)
    }
}

@Composable private fun Splash(ar:Boolean,done:()->Unit) {
    val progress=remember{Animatable(0f)}
    val context=LocalContext.current
    LaunchedEffect(Unit) {
        val scale=android.provider.Settings.Global.getFloat(context.contentResolver,android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)
        if(scale==0f) { done() } else { progress.animateTo(1f,tween(1450));delay(220);done() }
    }
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF177B60),Deep,Color(0xFF03261F)))),contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val p=progress.value
            val center=Offset(size.width/2,size.height*.43f)
            val unit=min(size.width,size.height)
            val base=unit*.24f
            val radius=base*(1f-(p/.77f).coerceIn(0f,1f))
            val fade=1f-((p-.62f)/.20f).coerceIn(0f,1f)
            repeat(6) { i ->
                val angle=i*PI.toFloat()/3+p*4.0f
                val orbit=Offset(center.x+cos(angle)*radius,center.y+sin(angle)*radius)
                val r=unit*.075f*(.72f+.28f*sin(angle+1.5f))
                drawCircle(Color.Black.copy(alpha=.18f*fade),r,orbit+Offset(4f,7f))
                drawRoundRect(Mint.copy(alpha=fade),topLeft=orbit-Offset(r,r),size=Size(r*2,r*2),cornerRadius=CornerRadius(r*.36f))
                val ink=Deep.copy(alpha=fade)
                val sw=r*.13f
                when(i%3) {
                    0 -> { drawRoundRect(ink,topLeft=orbit-Offset(r*.65f,r*.40f),size=Size(r*1.3f,r*.8f),cornerRadius=CornerRadius(r*.14f));drawLine(Mint.copy(alpha=fade),orbit+Offset(-r*.5f,-r*.08f),orbit+Offset(r*.5f,-r*.08f),sw) }
                    1 -> { drawCircle(ink,r*.62f,orbit);drawCircle(Mint.copy(alpha=fade),r*.33f,orbit);drawLine(ink,orbit+Offset(0f,-r*.28f),orbit+Offset(0f,r*.28f),sw) }
                    else -> { drawLine(ink,orbit+Offset(-r*.55f,r*.38f),orbit+Offset(-r*.15f,-r*.03f),sw,StrokeCap.Round);drawLine(ink,orbit+Offset(-r*.15f,-r*.03f),orbit+Offset(r*.13f,r*.12f),sw,StrokeCap.Round);drawLine(ink,orbit+Offset(r*.13f,r*.12f),orbit+Offset(r*.57f,-r*.49f),sw,StrokeCap.Round) }
                }
            }
        }
        if(progress.value>.65f) Column(Modifier.offset(y=(-12).dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Logo(Modifier.size(90.dp))
            Spacer(Modifier.height(16.dp))
            Text("MoneyTrack",fontSize=32.sp,fontWeight=FontWeight.Bold,color=Color.White)
            Text(tr(ar,"Track smart. Save more.","تابع أموالك بذكاء وادخر أكثر"),color=Mint,fontSize=14.sp)
        }
    }
}

@Composable private fun EmptyCard(ar:Boolean) {
    Card { Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Text("＋",fontSize=32.sp,color=Emerald)
        Text(tr(ar,"No transactions yet","لا توجد معاملات حتى الآن"),fontWeight=FontWeight.Bold)
        Text(tr(ar,"Add income or expenses to get started.","أضف الدخل أو المصروفات للبدء."),fontSize=13.sp)
    } }
}

@Composable private fun EntryCard(e:Entry,ar:Boolean,money:(Long)->String,edit:()->Unit,delete:()->Unit) {
    Card { Row(Modifier.fillMaxWidth().clickable(onClick=edit).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
        Surface(shape=RoundedCornerShape(12.dp),color=if(e.income) Color(0xFFD4F8E4) else Color(0xFFFFE5E5)) { Text(if(e.income)"↙" else "↗",Modifier.padding(12.dp),fontSize=20.sp,color=if(e.income) Deep else Expense) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) { Text(if(e.transfer.isNotEmpty())tr(ar,"Transfer","تحويل داخلي") else cat(ar,e.category),fontWeight=FontWeight.Bold);Text(e.date+(if(e.note.isBlank()) "" else " · "+e.note),fontSize=12.sp,maxLines=2) }
        Column(horizontalAlignment=Alignment.End) { Text((if(e.income) "+" else "−")+money(e.cents),fontWeight=FontWeight.Bold,color=if(e.income) MaterialTheme.colorScheme.primary else Expense);TextButton(onClick=delete,contentPadding=PaddingValues(0.dp)){Text(tr(ar,"Delete","حذف"),fontSize=11.sp)} }
    } }
}

@Composable private fun BudgetCard(ar:Boolean,budget:Long,spent:Long,money:(Long)->String) {
    Card { Column(Modifier.fillMaxWidth().padding(18.dp)) {
        Text(tr(ar,"Monthly budget","الميزانية الشهرية"),fontWeight=FontWeight.Bold,fontSize=18.sp)
        if(budget==0L) Text(tr(ar,"Set your budget in Settings.","حدد ميزانيتك من الإعدادات.")) else {
            Spacer(Modifier.height(8.dp))
            Text(money(spent)+" / "+money(budget))
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress={(spent.toFloat()/budget).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(10.dp),color=if(spent>budget) Expense else Emerald)
            Spacer(Modifier.height(8.dp))
            Text(tr(ar,"Remaining: ","المتبقي: ")+money(budget-spent))
        }
    } }
}

@Composable private fun BudgetSettings(ar:Boolean,budget:Long,currency:String,save:(Long)->Unit) {
    var value by remember(budget){mutableStateOf(if(budget==0L) "" else Ledger.format(budget))}
    val parsed=Ledger.parseMoney(value)
    Card { Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(tr(ar,"Monthly budget","الميزانية الشهرية"),fontWeight=FontWeight.Bold)
        OutlinedTextField(value=value,onValueChange={value=it},label={Text(currency)},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
        Row { Button(onClick={parsed?.let(save)},enabled=parsed!=null){Text(tr(ar,"Save","حفظ"))};TextButton(onClick={save(0L);value=""}){Text(tr(ar,"Clear","إزالة"))} }
    } }
}

@Composable private fun EntryEditor(ar:Boolean,entry:Entry?,currency:String,accounts:List<Account>,expenseCategories:List<String>,incomeCategories:List<String>,onClose:()->Unit,onSave:(Entry)->Unit) {
    var account by remember{mutableStateOf(entry?.account ?: "cash")}
    var income by remember{mutableStateOf(entry?.income ?: false)}
    var amount by remember{mutableStateOf(entry?.let{Ledger.format(it.cents)} ?: "")}
    var category by remember{mutableStateOf(entry?.category ?: "Food")}
    var note by remember{mutableStateOf(entry?.note ?: "")}
    var date by remember{mutableStateOf(entry?.date ?: LocalDate.now().toString())}
    val parsed=Ledger.parseMoney(amount)
    val validDate=runCatching{LocalDate.parse(date)}.isSuccess
    AlertDialog(onDismissRequest=onClose,title={Text(if(entry==null)tr(ar,"New transaction","معاملة جديدة") else tr(ar,"Edit transaction","تعديل المعاملة"))},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(selected=!income,onClick={income=false;category="Food"},label={Text(tr(ar,"Expense","مصروف"))})
                FilterChip(selected=income,onClick={income=true;category="Salary"},label={Text(tr(ar,"Income","دخل"))})
            }
            OutlinedTextField(value=amount,onValueChange={amount=it},label={Text(tr(ar,"Amount","المبلغ")+" ("+currency+")")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,isError=amount.isNotBlank()&&parsed==null)
            var open by remember{mutableStateOf(false)}
            Box { OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){Text(cat(ar,category)+" ▾")}; DropdownMenu(expanded=open,onDismissRequest={open=false}) { (if(income)incomeCategories else expenseCategories).plus(category).distinct().forEach { c->DropdownMenuItem(text={Text(cat(ar,c))},onClick={category=c;open=false}) } } }
            AccountPicker(ar,accounts,account){account=it}
            OutlinedTextField(value=date,onValueChange={date=it},label={Text("YYYY-MM-DD")},singleLine=true,isError=!validDate)
            OutlinedTextField(value=note,onValueChange={note=it.take(200)},label={Text(tr(ar,"Note","ملاحظات"))},maxLines=2)
        }
    },confirmButton={Button(enabled=parsed!=null&&validDate,onClick={parsed?.let{onSave(Entry(entry?.id ?: UUID.randomUUID().toString(),it,income,category,note.trim(),date,account))}}){Text(tr(ar,"Save","حفظ"))}},dismissButton={TextButton(onClick=onClose){Text(tr(ar,"Cancel","إلغاء"))}})
}
