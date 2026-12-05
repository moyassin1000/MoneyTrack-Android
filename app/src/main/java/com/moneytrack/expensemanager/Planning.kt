package com.moneytrack.expensemanager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

private val baseExpense=listOf("Food","Transport","Shopping","Bills","Health","Rent","Education","Travel","Entertainment","Clothes","Fuel","Insurance","Other")
private val baseIncome=listOf("Salary","Freelance","Gift","Rent income","Business","Bonus","Other")
internal fun loadCategories(store:Store,income:Boolean):List<String>{
    val a=JSONArray(store.get(if(income)"customIncome" else "customExpense","[]"))
    return ((if(income)baseIncome else baseExpense)+(0 until a.length()).map{a.getString(it)}).distinct()
}
@Composable internal fun CategoriesPanel(ar:Boolean,store:Store){
    var income by remember{mutableStateOf(false)};var name by remember{mutableStateOf("")};var rev by remember{mutableIntStateOf(0)}
    val list=remember(income,rev){loadCategories(store,income)}
    val base=if(income)baseIncome else baseExpense
    fun save(custom:List<String>){store.put(if(income)"customIncome" else "customExpense",JSONArray(custom).toString());rev++}
    Row{FilterChip(!income,{income=false},label={Text(tr(ar,"Expense","مصروف"))});Spacer(Modifier.width(8.dp));FilterChip(income,{income=true},label={Text(tr(ar,"Income","دخل"))})}
    list.forEach{c->Row{Text(cat(ar,c),Modifier.weight(1f));if(c !in base)TextButton(onClick={save(list.filter{it !in base&&it!=c})}){Text(tr(ar,"Remove","إزالة"))}}}
    OutlinedTextField(name,{name=it.take(60)},label={Text(tr(ar,"New category","تصنيف جديد"))})
    Button(enabled=name.isNotBlank()&&list.none{it.equals(name.trim(),true)},onClick={save(list.filter{it !in base}+name.trim());name=""}){Text(tr(ar,"Add","إضافة"))}
    Text(tr(ar,"Existing transactions keep their original categories.","المعاملات القديمة تحتفظ بتصنيفها الأصلي."),fontSize=12.sp)
}
private data class Rule(val id:String,val cents:Long,val income:Boolean,val category:String,val note:String,val account:String,val next:LocalDate,val frequency:String,val anchor:Int)
private fun rules(store:Store):List<Rule>{
    val a=JSONArray(store.get("recurring","[]"));return (0 until a.length()).map{val o=a.getJSONObject(it);Rule(o.getString("id"),o.getLong("cents"),o.getBoolean("income"),o.getString("category"),o.getString("note"),o.getString("account"),LocalDate.parse(o.getString("next")),o.getString("frequency"),o.getInt("anchor"))}
}
private fun serializeRules(rows:List<Rule>):String{val a=JSONArray();rows.forEach{r->a.put(JSONObject().put("id",r.id).put("cents",r.cents).put("income",r.income).put("category",r.category).put("note",r.note).put("account",r.account).put("next",r.next.toString()).put("frequency",r.frequency).put("anchor",r.anchor))};return a.toString()}
private fun entryJson(entries:List<Entry>):String{val a=JSONArray();entries.forEach{e->a.put(JSONObject().put("id",e.id).put("cents",e.cents).put("income",e.income).put("category",e.category).put("note",e.note).put("date",e.date).put("account",e.account).put("transfer",e.transfer))};return a.toString()}
private fun nextDate(date:LocalDate,r:Rule):LocalDate=when(r.frequency){"daily"->date.plusDays(1);"weekly"->date.plusWeeks(1);"yearly"->{val m=YearMonth.from(date).plusYears(1);m.atDay(minOf(r.anchor,m.lengthOfMonth()))};else->{val m=YearMonth.from(date).plusMonths(1);m.atDay(minOf(r.anchor,m.lengthOfMonth()))}}
internal fun materializeRecurring(store:Store,entries:List<Entry>):List<Entry>{
    val old=rules(store);if(old.isEmpty())return entries
    val result=entries.toMutableList();val known=entries.mapTo(mutableSetOf()){it.id};val today=LocalDate.now()
    val updated=old.map{r->var d=r.next;var count=0;while(!d.isAfter(today)&&count<366){
        val id="recurring:"+r.id+":"+d;if(known.add(id))result.add(Entry(id,r.cents,r.income,r.category,r.note,d.toString(),r.account));d=nextDate(d,r);count++
    };r.copy(next=d)}
    if(updated!=old)store.replaceAll(mapOf("entries" to entryJson(result),"recurring" to serializeRules(updated)))
    return result
}
@Composable internal fun RecurringPanel(ar:Boolean,accounts:List<Account>,entries:List<Entry>,store:Store,onEntries:(List<Entry>)->Unit){
    var rows by remember{mutableStateOf(rules(store))}
    var name by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var income by remember{mutableStateOf(false)}
    var date by remember{mutableStateOf(LocalDate.now().toString())};var account by remember{mutableStateOf("cash")};var frequency by remember{mutableStateOf("monthly")};var category by remember{mutableStateOf("Food")}
    rows.forEach{r->Card{Column(Modifier.padding(12.dp)){Text(r.note.ifBlank{r.category},fontWeight=FontWeight.Bold);Text(Ledger.format(r.cents)+" · "+r.frequency+" · "+r.next);TextButton(onClick={rows=rows.filterNot{it.id==r.id};store.put("recurring",serializeRules(rows))}){Text(tr(ar,"Stop future entries","إيقاف التكرار"))}}}}
    Row{FilterChip(!income,{income=false;category="Food"},label={Text(tr(ar,"Expense","مصروف"))});Spacer(Modifier.width(8.dp));FilterChip(income,{income=true;category="Salary"},label={Text(tr(ar,"Income","دخل"))})}
    OutlinedTextField(name,{name=it.take(100)},label={Text(tr(ar,"Description","الوصف"))})
    OutlinedTextField(amount,{amount=it},label={Text(tr(ar,"Amount","المبلغ"))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
    var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text(cat(ar,category))};DropdownMenu(expanded=open,onDismissRequest={open=false}){loadCategories(store,income).forEach{c->DropdownMenuItem(text={Text(cat(ar,c))},onClick={category=c;open=false})}}}
    AccountPicker(ar,accounts,account){account=it}
    OutlinedTextField(date,{date=it},label={Text("YYYY-MM-DD")})
    var freqOpen by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={freqOpen=true}){Text(frequency)};DropdownMenu(expanded=freqOpen,onDismissRequest={freqOpen=false}){listOf("daily","weekly","monthly","yearly").forEach{v->DropdownMenuItem(text={Text(v)},onClick={frequency=v;freqOpen=false})}}}
    val cents=Ledger.parseMoney(amount);val start=runCatching{LocalDate.parse(date)}.getOrNull()
    Button(enabled=cents!=null&&start!=null&&!start.isBefore(LocalDate.now().minusYears(1)),onClick={if(cents!=null&&start!=null){rows=rows+Rule(UUID.randomUUID().toString(),cents,income,category,name.trim(),account,start,frequency,start.dayOfMonth);store.put("recurring",serializeRules(rows));onEntries(materializeRecurring(store,entries));rows=rules(store);amount="";name=""}}){Text(tr(ar,"Add schedule","إضافة تكرار"))}
    Text(tr(ar,"Due transactions are posted when the app opens; duplicate IDs are prevented.","تضاف المعاملات المستحقة عند فتح التطبيق مع منع التكرار."),fontSize=12.sp)
}
@Composable internal fun CategoryBudgetPanel(ar:Boolean,entries:List<Entry>,store:Store,money:(Long)->String){
    fun load():Map<String,Long>{val a=JSONArray(store.get("categoryBudgets","[]"));return(0 until a.length()).associate{val o=a.getJSONObject(it);o.getString("category") to o.getLong("limit")}}
    var budgets by remember{mutableStateOf(load())};var category by remember{mutableStateOf("Food")};var amount by remember{mutableStateOf("")};var open by remember{mutableStateOf(false)}
    fun persist(v:Map<String,Long>){val a=JSONArray();v.forEach{(k,n)->a.put(JSONObject().put("category",k).put("limit",n))};store.put("categoryBudgets",a.toString());budgets=v}
    val month=Ledger.monthly(entries,YearMonth.now())
    budgets.forEach{(c,limit)->val spent=Ledger.total(month.filter{it.category==c},false);Card{Column(Modifier.padding(12.dp)){Text(cat(ar,c),fontWeight=FontWeight.Bold);Text(money(spent)+" / "+money(limit));LinearProgressIndicator(progress={(spent.toFloat()/limit).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth());Text(tr(ar,"Remaining: ","المتبقي: ")+money(limit-spent));TextButton(onClick={persist(budgets-c)}){Text(tr(ar,"Remove limit","إزالة الحد"))}}}}
    Box{OutlinedButton(onClick={open=true}){Text(cat(ar,category))};DropdownMenu(expanded=open,onDismissRequest={open=false}){loadCategories(store,false).forEach{c->DropdownMenuItem(text={Text(cat(ar,c))},onClick={category=c;open=false})}}}
    OutlinedTextField(amount,{amount=it},label={Text(tr(ar,"Monthly limit","الحد الشهري"))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
    val v=Ledger.parseMoney(amount);Button(enabled=v!=null,onClick={v?.let{persist(budgets+(category to it));amount=""}}){Text(tr(ar,"Save limit","حفظ الحد"))}
}
