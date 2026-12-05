package com.moneytrack.expensemanager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.math.BigDecimal
import java.math.RoundingMode

internal data class Account(val id:String,val name:String,val opening:Long)
internal fun loadAccounts(store:Store):List<Account>{
    val a=JSONArray(store.get("accounts","[]"))
    return if(a.length()==0)listOf(Account("cash","Cash",0)) else (0 until a.length()).map{val o=a.getJSONObject(it);Account(o.getString("id"),o.getString("name"),o.getLong("opening"))}
}
internal fun saveAccounts(store:Store,accounts:List<Account>){
    val a=JSONArray();accounts.forEach{a.put(JSONObject().put("id",it.id).put("name",it.name).put("opening",it.opening))};store.put("accounts",a.toString())
}
internal fun accountBalance(a:Account,entries:List<Entry>)=a.opening+entries.filter{it.account==a.id}.sumOf{if(it.income)it.cents else -it.cents}
@Composable internal fun AccountPicker(ar:Boolean,accounts:List<Account>,selected:String,onSelect:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){Text(tr(ar,"Account: ","الحساب: ")+(accounts.find{it.id==selected}?.let{if(it.id=="cash")tr(ar,"Cash","نقدي")else it.name}?:"—"))}
        DropdownMenu(expanded=open,onDismissRequest={open=false}){accounts.forEach{a->DropdownMenuItem(text={Text(if(a.id=="cash")tr(ar,"Cash","نقدي")else a.name)},onClick={onSelect(a.id);open=false})}}
    }
}
internal data class Tracker(val id:String,val name:String,val target:Long,val paid:Long,val due:String,val frequency:String="once")
internal fun trackers(store:Store,key:String):List<Tracker>{
    val a=JSONArray(store.get(key,"[]"));return (0 until a.length()).map{val o=a.getJSONObject(it);Tracker(o.getString("id"),o.getString("name"),o.getLong("target"),o.getLong("paid"),o.getString("due"),o.optString("frequency","once"))}
}
private fun saveTrackers(store:Store,key:String,rows:List<Tracker>){val a=JSONArray();rows.forEach{a.put(JSONObject().put("id",it.id).put("name",it.name).put("target",it.target).put("paid",it.paid).put("due",it.due).put("frequency",it.frequency))};store.put(key,a.toString())}
private fun features(ar:Boolean)=listOf("assistant" to tr(ar,"Financial assistant","المساعد المالي"),"accounts" to tr(ar,"Accounts & transfers","الحسابات والتحويلات"),"goals" to tr(ar,"Savings goals","أهداف الادخار"),"debts" to tr(ar,"Debts payable","الديون المستحقة عليك"),"receivables" to tr(ar,"Money owed to you","الديون المستحقة لك"),"bills" to tr(ar,"Bills & subscriptions","الفواتير والاشتراكات"),"calendar" to tr(ar,"Financial calendar","التقويم المالي"),"tools" to tr(ar,"Financial calculators","الحاسبات المالية"),"export" to tr(ar,"Reports & backup","التقارير والنسخ الاحتياطي"),"receipt" to tr(ar,"Scan receipt","قراءة فاتورة"),"recurring" to tr(ar,"Recurring transactions","المعاملات المتكررة"),"categories" to tr(ar,"Custom categories","التصنيفات المخصصة"),"categoryBudget" to tr(ar,"Category budgets","ميزانيات التصنيفات"),"privacy" to tr(ar,"Privacy & reminders","الخصوصية والتذكيرات")) + if(adsAvailable())listOf("ads" to tr(ar,"Test ads","اختبار الإعلانات"))else emptyList()
@Composable internal fun FeatureMenu(ar:Boolean,pro:Boolean,select:(String)->Unit){
    val list=features(ar).toMap()
    val sections=listOf(
        tr(ar,"Plan & manage","التخطيط والإدارة") to listOf("assistant","accounts","goals","categoryBudget"),
        tr(ar,"Bills & commitments","الفواتير والالتزامات") to listOf("bills","debts","receivables","recurring","calendar"),
        tr(ar,"Tools & settings","الأدوات والإعدادات") to listOf("receipt","tools","categories","export","privacy","ads")
    )
    Column(verticalArrangement=Arrangement.spacedBy(14.dp)){
        sections.forEach{(title,keys)->
            Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Card(shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
                Column(Modifier.fillMaxWidth()){
                    val visible=keys.filter{it in list&&!(pro&&it=="ads")}
                    visible.forEachIndexed{i,k->
                        Row(Modifier.fillMaxWidth().clickable{select(k)}.padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                            MoneyIcon(featureIcon(k),MaterialTheme.colorScheme.primary,44.dp)
                            Spacer(Modifier.width(12.dp));Text(list.getValue(k),Modifier.weight(1f),fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.bodyLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                            Icon(Icons.Rounded.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if(i<visible.lastIndex)HorizontalDivider(Modifier.padding(start=70.dp),color=MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}
@Composable internal fun Insights(ar:Boolean,entries:List<Entry>,month:YearMonth,money:(Long)->String,budget:Long){
    val spent=Ledger.total(Ledger.monthly(entries,month),false)
    val previous=Ledger.total(Ledger.monthly(entries,month.minusMonths(1)),false)
    val days=if(month==YearMonth.now())LocalDate.now().dayOfMonth else month.lengthOfMonth()
    val forecast=BigDecimal.valueOf(spent).multiply(BigDecimal.valueOf(month.lengthOfMonth().toLong())).divide(BigDecimal.valueOf(days.toLong()),0,RoundingMode.HALF_UP).longValueExact()
    Card{Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(tr(ar,"Local financial insights","تحليل مالي محلي"),fontWeight=FontWeight.Bold)
        Text(tr(ar,"Average daily expense: ","متوسط الإنفاق اليومي: ")+money(spent/days))
        Text(tr(ar,"Previous month: ","الشهر السابق: ")+money(previous))
        if(month==YearMonth.now())Text(tr(ar,"Estimated month-end spending: ","الإنفاق المتوقع نهاية الشهر: ")+money(forecast))
        if(budget>0)Text(tr(ar,"Budget remaining: ","الميزانية المتبقية: ")+money(budget-spent))
        Text(tr(ar,"Estimates are not guarantees.","التوقعات تقديرية."),fontSize=12.sp)
    }}
}
@Composable internal fun FeatureDialog(key:String,ar:Boolean,currency:String,store:Store,accounts:List<Account>,entries:List<Entry>,budget:Long,onAccounts:(List<Account>)->Unit,onEntries:(List<Entry>)->Unit,onRestore:()->Unit,onClose:()->Unit){
    val money:(Long)->String={Ledger.format(it)+" "+currency}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()){
                Surface(color=MaterialTheme.colorScheme.surface){Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
                    IconButton(onClick=onClose){Icon(Icons.Rounded.ArrowBack,tr(ar,"Back","رجوع"))}
                    MoneyIcon(featureIcon(key),MaterialTheme.colorScheme.primary,42.dp);Spacer(Modifier.width(10.dp))
                    Text(features(ar).first{it.first==key}.second,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                }}
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            when(key){
                "assistant"->AssistantPanel(ar,entries,budget,store,money)
                "accounts"->AccountsPanel(ar,accounts,entries,money,onAccounts,onEntries)
                "goals","debts","receivables","bills"->TrackerPanel(key,ar,store,money)
                "calendar"->CalendarPanel(ar,entries,money,store)
                "tools"->ToolsPanel(ar)
                "export"->ExportPanel(ar,currency,entries,accounts,store,onRestore)
                "receipt"->ReceiptPanel(ar,accounts,store,onSave={onEntries(entries+it)})
                "recurring"->RecurringPanel(ar,accounts,entries,store,onEntries)
                "categories"->CategoriesPanel(ar,store)
                "categoryBudget"->CategoryBudgetPanel(ar,entries,store,money)
                "privacy"->PrivacyPanel(ar,store)
                "ads"->TestAdsPanel(ar)
            }
        }
                }
            }
        }
    }
}
@Composable private fun AccountsPanel(ar:Boolean,accounts:List<Account>,entries:List<Entry>,money:(Long)->String,onAccounts:(List<Account>)->Unit,onEntries:(List<Entry>)->Unit){
    var name by remember{mutableStateOf("")};var opening by remember{mutableStateOf("")}
    var from by remember{mutableStateOf("cash")};var to by remember{mutableStateOf(accounts.last().id)};var amount by remember{mutableStateOf("")}
    accounts.forEach{a->Card{Column(Modifier.fillMaxWidth().padding(12.dp)){Text(if(a.id=="cash")tr(ar,"Cash","نقدي")else a.name,fontWeight=FontWeight.Bold);Text(money(accountBalance(a,entries)));if(a.id!="cash"&&entries.none{it.account==a.id}&&a.opening==0L)TextButton(onClick={onAccounts(accounts.filterNot{it.id==a.id});from="cash";to="cash"}){Text(tr(ar,"Remove empty account","حذف الحساب الفارغ"))}}}}
    OutlinedTextField(name,{name=it.take(60)},label={Text(tr(ar,"Account name","اسم الحساب"))},singleLine=true)
    AmountField(opening,{opening=it},tr(ar,"Opening balance (optional)","الرصيد الافتتاحي (اختياري)"))
    Button(onClick={onAccounts(accounts+Account(UUID.randomUUID().toString(),name.trim(),Ledger.parseMoney(opening)?:0L));name="";opening=""},enabled=name.isNotBlank()&&(opening.isBlank()||Ledger.parseMoney(opening)!=null)){Text(tr(ar,"Add account","إضافة حساب"))}
    if(accounts.size>1){
        HorizontalDivider();Text(tr(ar,"Internal transfer","تحويل داخلي"),fontWeight=FontWeight.Bold)
        Text(tr(ar,"From","من"));AccountPicker(ar,accounts,from){from=it}
        Text(tr(ar,"To","إلى"));AccountPicker(ar,accounts,to){to=it}
        AmountField(amount,{amount=it},tr(ar,"Amount","المبلغ"))
        val value=Ledger.parseMoney(amount)
        Button(enabled=value!=null&&from!=to&&accounts.any{it.id==from}&&accounts.any{it.id==to}&&(value?:0L)<=accountBalance(accounts.firstOrNull{it.id==from}?:accounts.first(),entries),onClick={
            val v=value?:return@Button;val id=UUID.randomUUID().toString();val date=LocalDate.now().toString()
            onEntries(entries+Entry(UUID.randomUUID().toString(),v,false,"Transfer","",date,from,id)+Entry(UUID.randomUUID().toString(),v,true,"Transfer","",date,to,id));amount=""
        }){Text(tr(ar,"Transfer","تحويل"))}
        Text(tr(ar,"Transfers are excluded from income and expense totals.","التحويلات لا تدخل ضمن إجمالي الدخل والمصروفات."),fontSize=12.sp)
    }
}
@Composable private fun AmountField(v:String,change:(String)->Unit,label:String){OutlinedTextField(v,change,label={Text(label)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())}
@Composable private fun TrackerPanel(key:String,ar:Boolean,store:Store,money:(Long)->String){
    var rows by remember(key){mutableStateOf(trackers(store,key))}
    var editing by remember{mutableStateOf<Tracker?>(null)}
    var name by remember{mutableStateOf("")};var target by remember{mutableStateOf("")};var paid by remember{mutableStateOf("")};var due by remember{mutableStateOf(LocalDate.now().toString())};var frequency by remember{mutableStateOf("once")}
    var deleting by remember{mutableStateOf<Tracker?>(null)}
    fun reset(){editing=null;name="";target="";paid="";due=LocalDate.now().toString();frequency="once"}
    fun persist(next:List<Tracker>){saveTrackers(store,key,next);rows=next}
    rows.sortedBy{it.due}.forEach{r->Card{Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(r.name,fontWeight=FontWeight.Bold);Text(money(r.paid)+" / "+money(r.target))
        LinearProgressIndicator(progress={(r.paid.toFloat()/r.target).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
        Text(tr(ar,"Remaining: ","المتبقي: ")+money(r.target-r.paid))
        Text(r.due+" · "+if(r.paid>=r.target)tr(ar,"Completed","مكتمل")else if(LocalDate.parse(r.due).isBefore(LocalDate.now()))tr(ar,"Overdue","متأخر")else tr(ar,"Open","مفتوح"))
        if(key=="goals"&&r.paid<r.target){val months=maxOf(1L,ChronoUnit.MONTHS.between(YearMonth.now(),YearMonth.from(LocalDate.parse(r.due)))+1);Text(tr(ar,"Monthly saving needed: ","الادخار المطلوب شهريًا: ")+money((r.target-r.paid+months-1)/months))}
        Row{TextButton(onClick={editing=r;name=r.name;target=Ledger.format(r.target);paid=Ledger.format(r.paid);due=r.due;frequency=r.frequency}){Text(tr(ar,"Edit/payment","تعديل/دفعة"))};TextButton(onClick={deleting=r}){Text(tr(ar,"Delete","حذف"))}}
        if(key=="bills"&&r.frequency!="once"&&r.paid>=r.target)TextButton(onClick={val d=LocalDate.parse(r.due);val next=when(r.frequency){"weekly"->d.plusWeeks(1);"yearly"->d.plusYears(1);else->d.plusMonths(1)};persist(rows.map{if(it.id==r.id)it.copy(paid=0,due=next.toString())else it})}){Text(tr(ar,"Next billing period","دورة الفاتورة التالية"))}
    }}}
    deleting?.let{r->Text(tr(ar,"Delete ","حذف ")+r.name+"?");Row{Button(onClick={persist(rows.filterNot{it.id==r.id});deleting=null;if(editing?.id==r.id)reset()}){Text(tr(ar,"Confirm","تأكيد"))};TextButton(onClick={deleting=null}){Text(tr(ar,"Cancel","إلغاء"))}}}
    HorizontalDivider();Text(if(editing==null)tr(ar,"New item","عنصر جديد")else tr(ar,"Edit item","تعديل العنصر"),fontWeight=FontWeight.Bold)
    OutlinedTextField(name,{name=it.take(80)},label={Text(tr(ar,"Name","الاسم"))},singleLine=true)
    AmountField(target,{target=it},tr(ar,"Total amount","المبلغ الإجمالي"));AmountField(paid,{paid=it},tr(ar,"Paid/saved so far","المدفوع/المدخر حتى الآن"))
    OutlinedTextField(due,{due=it},label={Text(tr(ar,"Due date YYYY-MM-DD","تاريخ الاستحقاق YYYY-MM-DD"))},singleLine=true)
    if(key=="bills"){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text(frequency)};DropdownMenu(expanded=open,onDismissRequest={open=false}){listOf("once","weekly","monthly","yearly").forEach{f->DropdownMenuItem(text={Text(f)},onClick={frequency=f;open=false})}}}}
    val t=Ledger.parseMoney(target);val p=if(paid.isBlank()||paid=="0"||paid=="0.00")0L else Ledger.parseMoney(paid)
    Button(enabled=name.isNotBlank()&&t!=null&&p!=null&&p<=t&&runCatching{LocalDate.parse(due)}.isSuccess,onClick={if(t!=null&&p!=null){val r=Tracker(editing?.id?:UUID.randomUUID().toString(),name.trim(),t,p,due,frequency);persist(rows.filterNot{it.id==r.id}+r);reset()}}){Text(tr(ar,"Save","حفظ"))}
    Text(tr(ar,"Tracking only: record actual cash movements separately in Transactions.","للمتابعة فقط: سجل الحركة النقدية الفعلية في المعاملات بشكل منفصل."),fontSize=12.sp)
}
@Composable private fun CalendarPanel(ar:Boolean,entries:List<Entry>,money:(Long)->String,store:Store){
    var month by remember{mutableStateOf(YearMonth.now())};var day by remember{mutableStateOf(LocalDate.now())}
    Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={month=month.minusMonths(1);day=month.atDay(1)}){Text("‹")};Text(month.toString(),Modifier.weight(1f));TextButton(onClick={month=month.plusMonths(1);day=month.atDay(1)}){Text("›")}}
    val cells=(List(month.atDay(1).dayOfWeek.value-1){0}+(1..month.lengthOfMonth()).toList()).chunked(7)
    cells.forEach{week->Row(Modifier.fillMaxWidth()){(week+List(7-week.size){0}).forEach{d->if(d==0)Spacer(Modifier.weight(1f))else TextButton(onClick={day=month.atDay(d)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text(d.toString(),fontWeight=if(day==month.atDay(d))FontWeight.Bold else FontWeight.Normal)}}}}
    Text(day.toString(),fontWeight=FontWeight.Bold);val rows=entries.filter{it.date==day.toString()}
    Text(tr(ar,"Income: ","الدخل: ")+money(Ledger.total(rows,true)));Text(tr(ar,"Expense: ","المصروفات: ")+money(Ledger.total(rows,false)))
    rows.forEach{Text(cat(ar,it.category)+" · "+money(it.cents))}
    listOf("goals","debts","receivables","bills").flatMap{trackers(store,it)}.filter{it.due==day.toString()&&it.paid<it.target}.forEach{Text(it.name+" · "+money(it.target-it.paid))}
}
@Composable private fun ToolsPanel(ar:Boolean){
    var tool by remember{mutableIntStateOf(0)};var amount by remember{mutableStateOf("")};var factor by remember{mutableStateOf("")};var open by remember{mutableStateOf(false)}
    val names=listOf(tr(ar,"Discount","خصم"),tr(ar,"Tax","ضريبة"),tr(ar,"Split bill","تقسيم فاتورة"),tr(ar,"Exchange (manual)","تحويل عملة يدوي"),tr(ar,"Savings per month","ادخار شهري"))
    Box{OutlinedButton(onClick={open=true}){Text(names[tool])};DropdownMenu(expanded=open,onDismissRequest={open=false}){names.forEachIndexed{i,n->DropdownMenuItem(text={Text(n)},onClick={tool=i;factor="";open=false})}}}
    AmountField(amount,{amount=it.take(30)},tr(ar,"Amount","المبلغ"));AmountField(factor,{factor=it.take(30)},when(tool){0,1->"%";2->tr(ar,"People","عدد الأشخاص");3->tr(ar,"Exchange rate","سعر الصرف");else->tr(ar,"Months","عدد الشهور")})
    val result=runCatching{val a=BigDecimal(amount);val b=BigDecimal(factor);require(a.signum()>=0&&b.signum()>0&&a.scale() in 0..8&&b.scale() in 0..8);when(tool){0->{require(b<=BigDecimal(100));a.multiply(BigDecimal.ONE-b.divide(BigDecimal(100)))};1->a.multiply(BigDecimal.ONE+b.divide(BigDecimal(100)));2,4->{require(b.stripTrailingZeros().scale()<=0);a.divide(b,2,RoundingMode.HALF_UP)};else->a.multiply(b)}.setScale(2,RoundingMode.HALF_UP).toPlainString()}.getOrNull()
    Text(tr(ar,"Result: ","النتيجة: ")+(result?:"—"),fontWeight=FontWeight.Bold,fontSize=20.sp)
}
