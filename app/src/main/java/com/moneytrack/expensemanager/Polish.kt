package com.moneytrack.expensemanager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val forest=Color(0xFF075B48)
private val mint=Color(0xFFB6F3D8)
private val palette=listOf(Color(0xFF0F9274),Color(0xFF5B87E5),Color(0xFFE2A54D),Color(0xFFB57BCB),Color(0xFFE36F76),Color(0xFF39A6B3))
internal val moneyShapes=Shapes(extraSmall=RoundedCornerShape(10.dp),small=RoundedCornerShape(14.dp),medium=RoundedCornerShape(18.dp),large=RoundedCornerShape(24.dp),extraLarge=RoundedCornerShape(30.dp))
internal fun moneyScheme(dark:Boolean)=if(dark)darkColorScheme(primary=mint,onPrimary=forest,primaryContainer=Color(0xFF184A3D),onPrimaryContainer=mint,secondary=Color(0xFF91D8CC),tertiary=Color(0xFFECC878),tertiaryContainer=Color(0xFF4A381C),background=Color(0xFF0D1816),surface=Color(0xFF172521),surfaceVariant=Color(0xFF243630),onSurface=Color(0xFFF1F8F4),onSurfaceVariant=Color(0xFFB7C9C1),error=Color(0xFFFFA7A7))else lightColorScheme(primary=Color(0xFF087C60),onPrimary=Color.White,primaryContainer=Color(0xFFD9F5E8),onPrimaryContainer=forest,secondary=Color(0xFF347B78),tertiary=Color(0xFF906117),tertiaryContainer=Color(0xFFFFF0CB),background=Color(0xFFF3F7F5),surface=Color.White,surfaceVariant=Color(0xFFEAF1ED),onSurface=Color(0xFF172B25),onSurfaceVariant=Color(0xFF53685F),error=Color(0xFFBA3B47))
@Composable internal fun MoneyIcon(icon:ImageVector,color:Color,size:Dp=44.dp){Box(Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha=.12f)),contentAlignment=Alignment.Center){Icon(icon,null,tint=color,modifier=Modifier.size(size*.52f))}}
internal fun categoryIcon(category:String,income:Boolean):ImageVector=when(category){
    "Food"->Icons.Rounded.Restaurant
    "Transport"->Icons.Rounded.DirectionsBus
    "Shopping","Clothes"->Icons.Rounded.ShoppingBag
    "Bills"->Icons.Rounded.ReceiptLong
    "Health"->Icons.Rounded.LocalHospital
    "Rent","Rent income"->Icons.Rounded.Home
    "Education"->Icons.Rounded.School
    "Travel"->Icons.Rounded.Flight
    "Entertainment"->Icons.Rounded.Movie
    "Fuel"->Icons.Rounded.LocalGasStation
    "Insurance"->Icons.Rounded.Shield
    "Salary","Freelance","Business"->Icons.Rounded.Work
    "Gift","Bonus"->Icons.Rounded.CardGiftcard
    else->if(income)Icons.Rounded.ArrowDownward else Icons.Rounded.Payments
}
internal fun featureIcon(key:String):ImageVector=when(key){
    "assistant"->Icons.Rounded.Insights
    "accounts"->Icons.Rounded.AccountBalanceWallet
    "goals"->Icons.Rounded.Savings
    "debts"->Icons.Rounded.CreditCard
    "receivables"->Icons.Rounded.RequestQuote
    "bills"->Icons.Rounded.ReceiptLong
    "calendar"->Icons.Rounded.CalendarMonth
    "tools"->Icons.Rounded.Calculate
    "export"->Icons.Rounded.CloudDownload
    "receipt"->Icons.Rounded.DocumentScanner
    "recurring"->Icons.Rounded.Repeat
    "categories"->Icons.Rounded.Category
    "categoryBudget"->Icons.Rounded.PieChart
    "privacy"->Icons.Rounded.Security
    "ads"->Icons.Rounded.SmartDisplay
    else->Icons.Rounded.Settings
}
@Composable internal fun MoneyHeader(ar:Boolean,onAccount:()->Unit,onPro:()->Unit){
    Surface(color=MaterialTheme.colorScheme.surface){Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal=18.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(forest),contentAlignment=Alignment.Center){Icon(Icons.Rounded.AccountBalanceWallet,null,tint=mint,modifier=Modifier.size(26.dp))}
        Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text("MoneyTrack",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold);Text(tr(ar,"PERSONAL FINANCE","إدارة الأموال الشخصية"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        IconButton(onClick=onPro){Icon(Icons.Rounded.WorkspacePremium,tr(ar,"MoneyTrack Pro","النسخة الاحترافية"),tint=MaterialTheme.colorScheme.tertiary)}
        IconButton(onClick=onAccount){Icon(Icons.Rounded.AccountCircle,tr(ar,"Account","الحساب"),modifier=Modifier.size(29.dp))}
    }}
}
@Composable internal fun BalanceHero(ar:Boolean,balance:Long,received:Long,spent:Long,money:(Long)->String,hidden:Boolean,toggle:()->Unit){
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xFF063D33),Color(0xFF087B5E))))){
        Canvas(Modifier.matchParentSize()){drawCircle(Color.White.copy(alpha=.06f),size.width*.36f,Offset(size.width*.92f,size.height*.03f));drawCircle(Color.White.copy(alpha=.05f),size.width*.24f,Offset(size.width*.86f,size.height*.02f))}
        Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.AccountBalanceWallet,null,tint=mint);Spacer(Modifier.width(8.dp));Text(tr(ar,"Total balance","إجمالي الرصيد"),color=mint,modifier=Modifier.weight(1f));IconButton(onClick=toggle){Icon(if(hidden)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,tr(ar,"Toggle balance visibility","إظهار أو إخفاء الرصيد"),tint=Color.White)}}
            Text(money(balance),fontSize=34.sp,fontWeight=FontWeight.ExtraBold,color=Color.White,maxLines=2)
            HorizontalDivider(color=Color.White.copy(alpha=.16f))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                HeroMetric(tr(ar,"Monthly income","دخل الشهر"),money(received),Icons.Rounded.ArrowDownward,mint,Modifier.weight(1f))
                HeroMetric(tr(ar,"Monthly expenses","مصروفات الشهر"),money(spent),Icons.Rounded.ArrowUpward,Color(0xFFFFC6BD),Modifier.weight(1f))
            }
        }
    }
}
@Composable private fun HeroMetric(label:String,value:String,icon:ImageVector,color:Color,modifier:Modifier){
    Row(modifier,verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha=.13f)),contentAlignment=Alignment.Center){Icon(icon,null,tint=color,modifier=Modifier.size(20.dp))};Spacer(Modifier.width(7.dp));Column{Text(label,color=color,style=MaterialTheme.typography.labelSmall,maxLines=2);Text(value,color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=2)}}
}
@Composable internal fun QuickActions(ar:Boolean,onIncome:()->Unit,onExpense:()->Unit,onWallet:()->Unit,onReceipt:()->Unit){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        val actions=listOf(Triple(Icons.Rounded.ArrowDownward,tr(ar,"Income","دخل"),onIncome),Triple(Icons.Rounded.ArrowUpward,tr(ar,"Expense","مصروف"),onExpense),Triple(Icons.Rounded.AccountBalanceWallet,tr(ar,"Wallets","محافظ"),onWallet),Triple(Icons.Rounded.DocumentScanner,tr(ar,"Scan","فاتورة"),onReceipt))
        actions.forEachIndexed{i,(icon,label,action)->Card(onClick=action,modifier=Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),shape=RoundedCornerShape(18.dp)){
            Column(Modifier.fillMaxWidth().padding(vertical=12.dp,horizontal=2.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){MoneyIcon(icon,if(i==1)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,40.dp);Text(label,style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)}
        }}
    }
}
@Composable internal fun SpendingDonut(ar:Boolean,entries:List<Entry>,money:(Long)->String){
    val groups=entries.filter{!it.income&&it.transfer.isEmpty()}.groupBy{it.category}.mapValues{(_,v)->v.sumOf{it.cents}}.entries.sortedByDescending{it.value}
    val total=groups.sumOf{it.value}
    val top=groups.take(5).map{it.key to it.value}+if(groups.size>5)listOf("Other" to groups.drop(5).sumOf{it.value})else emptyList()
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(tr(ar,"Spending breakdown","توزيع المصروفات"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(158.dp),contentAlignment=Alignment.Center){
            val track=MaterialTheme.colorScheme.surfaceVariant
            Canvas(Modifier.size(150.dp)){val w=18.dp.toPx();val o=Offset(w/2,w/2);val s=Size(size.width-w,size.height-w);drawArc(track,0f,360f,false,topLeft=o,size=s,style=Stroke(w));if(total>0){var angle=-90f;top.forEachIndexed{i,p->val sweep=p.second.toFloat()/total*360f;drawArc(palette[i%palette.size],angle,sweep,false,topLeft=o,size=s,style=Stroke(w));angle+=sweep}}}
            Column(horizontalAlignment=Alignment.CenterHorizontally){Text(tr(ar,"Spent","الإنفاق"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(money(total),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=2)}
        }
        if(top.isEmpty())Text(tr(ar,"Add expenses to see your breakdown.","أضف مصروفات لعرض توزيعها."),style=MaterialTheme.typography.bodySmall)
        top.forEachIndexed{i,p->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(palette[i%palette.size]));Spacer(Modifier.width(9.dp));Text(cat(ar,p.first),Modifier.weight(1f));Text(money(p.second),fontWeight=FontWeight.SemiBold)}}
    }}
}
@Composable internal fun ProBanner(ar:Boolean,onClick:()->Unit){
    Card(onClick=onClick,colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.tertiaryContainer)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){MoneyIcon(Icons.Rounded.WorkspacePremium,MaterialTheme.colorScheme.tertiary,46.dp);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text("MoneyTrack Pro",fontWeight=FontWeight.Bold);Text(tr(ar,"Premium tools","أدوات احترافية"),style=MaterialTheme.typography.bodySmall)};Icon(Icons.Rounded.ChevronRight,null)}}
}
@Composable internal fun ProfileCard(ar:Boolean,name:String?,onClick:()->Unit){
    Card(onClick=onClick,colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){MoneyIcon(Icons.Rounded.AccountCircle,MaterialTheme.colorScheme.primary,46.dp);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(name?:tr(ar,"Your account","حسابك"),fontWeight=FontWeight.Bold);Text(tr(ar,"Account and privacy","الحساب والخصوصية"),style=MaterialTheme.typography.bodySmall)};Icon(Icons.Rounded.ChevronRight,null)}}
}

@Composable internal fun AdvancedTrend(ar:Boolean,entries:List<Entry>,month:java.time.YearMonth,money:(Long)->String){
    val months=(5 downTo 0).map{month.minusMonths(it.toLong())}
    val pairs=months.map{val rows=Ledger.monthly(entries,it);Ledger.total(rows,true) to Ledger.total(rows,false)}
    val max=maxOf(1L,pairs.maxOf{maxOf(it.first,it.second)})
    val income=MaterialTheme.colorScheme.primary;val expense=MaterialTheme.colorScheme.error
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr(ar,"Six-month cash flow","التدفق النقدي خلال 6 شهور"),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        Canvas(Modifier.fillMaxWidth().height(120.dp)){val col=size.width/6f;val w=col*.22f
            pairs.forEachIndexed{i,(a,b)->val x=col*(i+.5f);val ha=a.toFloat()/max*size.height;val hb=b.toFloat()/max*size.height
                drawLine(income,Offset(x-w*.65f,size.height),Offset(x-w*.65f,size.height-ha),w)
                drawLine(expense,Offset(x+w*.65f,size.height),Offset(x+w*.65f,size.height-hb),w)
            }
        }
        Row(Modifier.fillMaxWidth()){months.forEach{Text(it.monthValue.toString(),Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){Text(tr(ar,"Income","الدخل"),color=income);Text(tr(ar,"Expenses","المصروفات"),color=expense)}
        Text(tr(ar,"Net over six months: ","الصافي خلال 6 شهور: ")+money(pairs.sumOf{it.first-it.second}),fontWeight=FontWeight.Bold)
        pairs.zip(months).forEach{(p,m)->Text(m.toString()+" · "+money(p.first-p.second),style=MaterialTheme.typography.bodySmall)}
    }}
}
