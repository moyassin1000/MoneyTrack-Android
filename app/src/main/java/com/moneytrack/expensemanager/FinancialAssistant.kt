package com.moneytrack.expensemanager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import java.time.LocalDate
import java.time.YearMonth
import java.math.BigDecimal
import java.math.RoundingMode

internal data class Advice(val spent:Long,val income:Long,val previous:Long,val remaining:Long,val dailyAllowance:Long?,val projected:Long,val week:Long,val lastWeek:Long,val duplicatePairs:Int)
internal fun advice(entries:List<Entry>,budget:Long,today:LocalDate):Advice{
    val m=YearMonth.from(today);val actual=entries.filter{it.transfer.isEmpty()&&runCatching{!LocalDate.parse(it.date).isAfter(today)}.getOrDefault(false)}
    val rows=Ledger.monthly(actual,m);val spent=Ledger.total(rows,false);val income=Ledger.total(rows,true)
    val prev=Ledger.total(Ledger.monthly(actual,m.minusMonths(1)).filter{LocalDate.parse(it.date).dayOfMonth<=today.dayOfMonth},false)
    fun week(start:LocalDate,end:LocalDate)=Ledger.total(actual.filter{val d=LocalDate.parse(it.date);!d.isBefore(start)&&!d.isAfter(end)},false)
    val days=maxOf(1,m.lengthOfMonth()-today.dayOfMonth+1)
    val projected=BigDecimal.valueOf(spent).multiply(BigDecimal.valueOf(m.lengthOfMonth().toLong())).divide(BigDecimal.valueOf(today.dayOfMonth.toLong()),0,RoundingMode.HALF_UP).longValueExact()
    val duplicates=rows.filter{!it.income}.groupBy{listOf(it.date,it.cents.toString(),it.account,it.category,it.note.trim().lowercase())}.values.count{it.size>1}
    return Advice(spent,income,prev,budget-spent,if(budget>0)maxOf(0L,budget-spent)/days else null,projected,week(today.minusDays(6),today),week(today.minusDays(13),today.minusDays(7)),duplicates)
}
private fun due(store:Store,today:LocalDate)=listOf("bills","debts").flatMap{trackers(store,it)}.filter{it.paid<it.target&&!LocalDate.parse(it.due).isAfter(today.plusDays(7))}.sortedBy{it.due}
@Composable internal fun AssistantSummary(ar:Boolean,entries:List<Entry>,budget:Long,store:Store,money:(Long)->String,hidden:Boolean,open:()->Unit){
    val today=LocalDate.now();val a=advice(entries,budget,today);val due=due(store,today)
    Card(onClick=open,colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){MoneyIcon(Icons.Rounded.Insights,MaterialTheme.colorScheme.primary,44.dp);Spacer(Modifier.width(10.dp));Text(tr(ar,"Your money assistant","مساعدك المالي"),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Icon(Icons.Rounded.ChevronRight,null)}
            if(hidden)Text(tr(ar,"Financial amounts hidden","المبالغ المالية مخفية"))
            else if(a.dailyAllowance!=null)Text(tr(ar,"Available per day: ","المتاح يوميًا: ")+money(a.dailyAllowance),fontWeight=FontWeight.Bold)
            else Text(tr(ar,"Set a monthly budget to calculate your daily allowance.","حدد ميزانية شهرية لحساب المبلغ المتاح يوميًا."))
            Text(tr(ar,"Due or overdue in the next 7 days: ","التزامات مستحقة أو متأخرة خلال 7 أيام: ")+due.size)
            Text(tr(ar,"View tips and upcoming bills","عرض النصائح والفواتير القادمة"),style=MaterialTheme.typography.labelLarge)
        }
    }
}
@Composable internal fun AssistantPanel(ar:Boolean,entries:List<Entry>,budget:Long,store:Store,money:(Long)->String){
    val today=LocalDate.now();val a=advice(entries,budget,today);val due=due(store,today)
    fun delta(current:Long,previous:Long):String{
        if(previous==0L)return tr(ar,"No comparison baseline","لا توجد قيمة سابقة للمقارنة")
        val pct=BigDecimal.valueOf(current-previous).multiply(BigDecimal(100)).divide(BigDecimal.valueOf(previous),1,RoundingMode.HALF_UP)
        return (if(pct.signum()>0)"+"else "")+pct.toPlainString()+"%"
    }
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
        Text(tr(ar,"Monthly spending plan","خطة الإنفاق الشهرية"),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
        Text(tr(ar,"Spent so far: ","الإنفاق حتى الآن: ")+money(a.spent))
        Text(tr(ar,"Net income minus expenses: ","صافي الدخل والمصروفات: ")+money(a.income-a.spent))
        if(a.dailyAllowance!=null){Text(tr(ar,"Remaining budget: ","المتبقي من الميزانية: ")+money(a.remaining));Text(tr(ar,"Suggested daily maximum (including today): ","الحد اليومي المقترح (بما فيه اليوم): ")+money(a.dailyAllowance),fontWeight=FontWeight.Bold);if(a.remaining<0)Text(tr(ar,"You have exceeded your budget. Review optional spending.","تجاوزت الميزانية. راجع المصروفات غير الضرورية."),color=MaterialTheme.colorScheme.error)}
        else Text(tr(ar,"Set a monthly budget under More to get a daily spending limit.","حدد الميزانية الشهرية من المزيد للحصول على حد يومي."))
        Text(tr(ar,"Estimated month-end spending: ","الإنفاق المتوقع بنهاية الشهر: ")+money(a.projected))
        Text(tr(ar,"Estimate uses spending recorded so far; it is not a guarantee.","التوقع يعتمد على الإنفاق المسجل حتى الآن وليس ضمانًا."),style=MaterialTheme.typography.bodySmall)
    }}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr(ar,"Spending changes","تغير الإنفاق"),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        Text(tr(ar,"Same period last month: ","مقارنة بنفس الفترة الشهر السابق: ")+delta(a.spent,a.previous))
        Text(tr(ar,"Last 7 days: ","آخر 7 أيام: ")+money(a.week))
        Text(tr(ar,"Previous 7 days: ","الأيام السبعة السابقة: ")+money(a.lastWeek))
        Text(tr(ar,"Weekly change: ","التغير الأسبوعي: ")+delta(a.week,a.lastWeek))
        Text(tr(ar,"Possible duplicate expense groups: ","مجموعات مصروفات قد تكون مكررة: ")+a.duplicatePairs)
        if(a.duplicatePairs>0)Text(tr(ar,"Review matching dates, amounts, categories and notes. No transaction is deleted automatically.","راجع المعاملات المتطابقة في التاريخ والمبلغ والتصنيف والملاحظات. لا يتم حذف أي معاملة تلقائيًا."),style=MaterialTheme.typography.bodySmall)
    }}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr(ar,"Upcoming and overdue bills","الفواتير والديون القادمة والمتأخرة"),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        if(due.isEmpty())Text(tr(ar,"No recorded unpaid commitments due in the next 7 days.","لا توجد التزامات مسجلة غير مدفوعة مستحقة خلال 7 أيام."))
        else{
            Text(tr(ar,"Total remaining: ","إجمالي المتبقي: ")+money(due.sumOf{it.target-it.paid}),fontWeight=FontWeight.Bold)
            due.take(30).forEach{r->HorizontalDivider();Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(r.name,fontWeight=FontWeight.SemiBold);Text(r.due,style=MaterialTheme.typography.bodySmall,color=if(LocalDate.parse(r.due).isBefore(today))MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)};Text(money(r.target-r.paid))}}
            if(due.size>30)Text(tr(ar,"See all under bills and debts.","عرض الكل من الفواتير والديون."))
        }
    }}
    Text(tr(ar,"All insights are calculated locally. No paid AI service or banking connection.","جميع التحليلات محلية. لا توجد خدمة ذكاء اصطناعي مدفوعة أو اتصال بالبنوك."),style=MaterialTheme.typography.bodySmall)
}
