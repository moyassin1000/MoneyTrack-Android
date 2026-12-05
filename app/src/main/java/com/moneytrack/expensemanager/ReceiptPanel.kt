package com.moneytrack.expensemanager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.time.LocalDate
import java.util.UUID

@Composable internal fun ReceiptPanel(ar:Boolean,accounts:List<Account>,store:Store,onSave:(Entry)->Unit){
    val context=LocalContext.current
    val recognizer=remember{TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)}
    var active by remember{mutableStateOf(true)}
    DisposableEffect(Unit){onDispose{active=false;recognizer.close()}}
    var text by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")};var account by remember{mutableStateOf("cash")};var category by remember{mutableStateOf("Other")}
    var date by remember{mutableStateOf(LocalDate.now().toString())}
    fun recognize(image:InputImage){busy=true;status="";recognizer.process(image).addOnSuccessListener{result->if(active){
        text=result.text.take(2000)
        val line=result.text.lineSequence().filter{it.contains("total",true)&&!it.contains("subtotal",true)}.lastOrNull()
        val match=Regex("[0-9]+[.][0-9]{2}").findAll(line.orEmpty()).lastOrNull()?.value
        if(match!=null)amount=match
        status=tr(ar,"Review the extracted text and amount before saving.","راجع النص والمبلغ المستخرج قبل الحفظ.");busy=false
    }}.addOnFailureListener{if(active){status=tr(ar,"Recognition failed. Enter manually.","تعذرت القراءة. أدخل البيانات يدويًا.");busy=false}}}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)runCatching{recognize(InputImage.fromFilePath(context,uri))}.onFailure{status=tr(ar,"Unable to open image","تعذر فتح الصورة");busy=false}}
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()){bitmap->if(bitmap!=null)recognize(InputImage.fromBitmap(bitmap,0))}
    Text(tr(ar,"On-device Latin-script OCR. Arabic-script extraction is not supported in this build. Review all values manually.","التعرف المحلي على النص اللاتيني. قراءة النص العربي غير مدعومة في هذا الإصدار. راجع القيم يدويًا."),fontSize=12.sp)
    Button(onClick={gallery.launch("image/*")},enabled=!busy){Text(tr(ar,"Choose receipt image","اختيار صورة الفاتورة"))}
    Button(onClick={runCatching{camera.launch(null)}.onFailure{status=tr(ar,"Camera unavailable","الكاميرا غير متاحة")}},enabled=!busy){Text(tr(ar,"Take photo","التقاط صورة"))}
    if(busy)CircularProgressIndicator()
    OutlinedTextField(text,{text=it.take(2000)},label={Text(tr(ar,"Recognized text / notes","النص المقروء / الملاحظات"))},maxLines=5)
    OutlinedTextField(amount,{amount=it},label={Text(tr(ar,"Total amount","إجمالي المبلغ"))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
    OutlinedTextField(date,{date=it},label={Text("YYYY-MM-DD")})
    AccountPicker(ar,accounts,account){account=it}
    var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text(cat(ar,category))};DropdownMenu(expanded=open,onDismissRequest={open=false}){loadCategories(store,false).forEach{c->DropdownMenuItem(text={Text(cat(ar,c))},onClick={category=c;open=false})}}}
    val cents=Ledger.parseMoney(amount);Button(enabled=!busy&&cents!=null&&runCatching{LocalDate.parse(date)}.isSuccess,onClick={cents?.let{onSave(Entry(UUID.randomUUID().toString(),it,false,category,text.take(200),date,account));amount="";text="";status=tr(ar,"Expense saved","تم حفظ المصروف")}}){Text(tr(ar,"Save reviewed expense","حفظ المصروف بعد المراجعة"))}
    Text(status)
}
