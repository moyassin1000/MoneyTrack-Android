package com.moneytrack.expensemanager
import android.app.Activity
import android.content.Context
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.*
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

private const val PRO_ID="moneytrack_pro_lifetime"
internal class Commerce(private val context:Context){
    val enabled=context.resources.getBoolean(R.bool.moneytrack_billing_enabled)
    private val publicKey=context.getString(R.string.moneytrack_play_public_key)
    var pro by mutableStateOf(false);private set
    var ready by mutableStateOf(false);private set
    var busy by mutableStateOf(false);private set
    var status by mutableStateOf("idle");private set
    var price by mutableStateOf<String?>(null);private set
    private var detail:ProductDetails?=null
    private var disposed=false
    private var client:BillingClient?=null
    private val main=android.os.Handler(android.os.Looper.getMainLooper())
    private fun ui(block:()->Unit){main.post{if(!disposed)block()}}
    private fun verify(purchase:Purchase):Boolean=runCatching{
        val key=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.decode(publicKey,Base64.DEFAULT)))
        Signature.getInstance("SHA1withRSA").run{initVerify(key);update(purchase.originalJson.toByteArray(Charsets.UTF_8));verify(Base64.decode(purchase.signature,Base64.DEFAULT))}
    }.getOrDefault(false)
    fun connect(){
        if(!enabled||disposed||busy)return
        if(client?.isReady==true){refresh();return}
        busy=true;status="connecting";client?.endConnection()
        client=BillingClient.newBuilder(context).setListener{result,purchases->ui{
            busy=false
            when(result.responseCode){
                BillingClient.BillingResponseCode.OK->{handle(purchases.orEmpty(),false);refresh()}
                BillingClient.BillingResponseCode.USER_CANCELED->status="cancelled"
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED->refresh()
                else->status="error"
            }
        }}.enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).enableAutoServiceReconnection().build()
        client?.startConnection(object:BillingClientStateListener{
            override fun onBillingSetupFinished(result:BillingResult){ui{busy=false;ready=result.responseCode==BillingClient.BillingResponseCode.OK;if(ready){status="ready";refresh()}else status="error"}}
            override fun onBillingServiceDisconnected(){ui{ready=false;busy=false;status="disconnected"}}
        })
    }
    fun refresh(){
        val c=client?:return;if(!c.isReady)return
        val params=QueryProductDetailsParams.newBuilder().setProductList(listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(PRO_ID).setProductType(BillingClient.ProductType.INAPP).build())).build()
        c.queryProductDetailsAsync(params){r,result->ui{
            detail=if(r.responseCode==BillingClient.BillingResponseCode.OK)result.productDetailsList.firstOrNull{it.productId==PRO_ID}else null
            price=detail?.let{it.oneTimePurchaseOfferDetailsList?.firstOrNull()?:it.oneTimePurchaseOfferDetails}?.formattedPrice
            if(detail==null&&!pro&&status!="pending")status="unavailable"
        }}
        c.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()){r,list->ui{if(r.responseCode==BillingClient.BillingResponseCode.OK)handle(list,true)else status="error"}}
    }
    private fun handle(list:List<Purchase>,authoritative:Boolean){
        val valid=list.filter{PRO_ID in it.products&&it.purchaseState==Purchase.PurchaseState.PURCHASED&&verify(it)}
        if(authoritative&&valid.isEmpty())pro=false
        if(valid.isEmpty()){
            if(list.any{PRO_ID in it.products&&it.purchaseState==Purchase.PurchaseState.PENDING})status="pending"
            else if(list.any{PRO_ID in it.products&&it.purchaseState==Purchase.PurchaseState.PURCHASED})status="verification"
            return
        }
        valid.forEach{p->if(p.isAcknowledged){pro=true;status="owned"}else{
            client?.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()){r->ui{if(r.responseCode==BillingClient.BillingResponseCode.OK){pro=true;status="owned"}else status="error"}}
        }}
    }
    fun buy(activity:Activity){
        val c=client?:return;val d=detail?:return
        if(!enabled||!c.isReady||pro||busy||price==null)return
        val offer=d.oneTimePurchaseOfferDetailsList?.firstOrNull()?:d.oneTimePurchaseOfferDetails?:return
        val builder=BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
        offer.offerToken?.takeIf{it.isNotBlank()}?.let{builder.setOfferToken(it)}
        val result=c.launchBillingFlow(activity,BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(builder.build())).build())
        busy=result.responseCode==BillingClient.BillingResponseCode.OK
        if(!busy)status=if(result.responseCode==BillingClient.BillingResponseCode.USER_CANCELED)"cancelled"else "error"
    }
    fun close(){disposed=true;client?.endConnection();client=null}
}
@Composable internal fun rememberCommerce():Commerce{
    val context=LocalContext.current
    val value=remember{Commerce(context.applicationContext)}
    DisposableEffect(value){value.connect();onDispose{value.close()}}
    return value
}
@Composable internal fun ProDialog(ar:Boolean,commerce:Commerce,onClose:()->Unit){
    val activity=LocalContext.current as? Activity
    AlertDialog(onDismissRequest=onClose,icon={Icon(Icons.Rounded.WorkspacePremium,null,tint=MaterialTheme.colorScheme.tertiary,modifier=Modifier.size(36.dp))},title={Text("MoneyTrack Pro",fontWeight=FontWeight.ExtraBold)},text={
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text(tr(ar,"One-time purchase • No monthly subscription","شراء مرة واحدة • بدون اشتراك شهري"),fontWeight=FontWeight.Bold)
            listOf(tr(ar,"Advanced six-month cash flow report","تقرير التدفق النقدي المتقدم لمدة 6 شهور"),tr(ar,"Ad-free experience","تجربة بدون إعلانات"),tr(ar,"Restore eligible purchases via Google Play","استعادة المشتريات المؤهلة عبر Google Play")).forEach{label->Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.CheckCircle,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(8.dp));Text(label)}}
            HorizontalDivider()
            if(!commerce.enabled)Text(tr(ar,"Purchases disabled until Google Play setup and production verification are complete.","الشراء غير مفعل حتى يكتمل إعداد Google Play والتحقق التجاري."),style=MaterialTheme.typography.bodySmall)
            else{
                Text(tr(ar,"Developer test only. Use a Google Play license tester. No real payment methods.","اختبار للمطور فقط. استخدم حساب اختبار مرخصًا ولا تستخدم دفعًا حقيقيًا."),style=MaterialTheme.typography.bodySmall)
                val label=if(commerce.pro)tr(ar,"Pro active","Pro مفعل")else commerce.price?.let{tr(ar,"Buy for ","شراء مقابل ")+it}?:tr(ar,"Price unavailable","السعر غير متاح")
                Button(onClick={activity?.let{commerce.buy(it)}},enabled=activity!=null&&commerce.ready&&!commerce.busy&&!commerce.pro&&commerce.price!=null,modifier=Modifier.fillMaxWidth()){Text(label)}
                OutlinedButton(onClick={if(commerce.ready)commerce.refresh()else commerce.connect()},enabled=!commerce.busy,modifier=Modifier.fillMaxWidth()){Text(tr(ar,"Restore / refresh purchases","استعادة / تحديث المشتريات"))}
                val status=when(commerce.status){"pending"->tr(ar,"Payment pending","الدفع معلق");"owned"->tr(ar,"Purchase verified on this device","تم التحقق من الشراء على الهاتف");"unavailable"->tr(ar,"Product not available in Google Play","المنتج غير متاح على Google Play");"verification"->tr(ar,"Purchase could not be verified","تعذر التحقق من الشراء");"error","disconnected"->tr(ar,"Google Play unavailable. Retry.","Google Play غير متاح. أعد المحاولة.");"cancelled"->tr(ar,"Purchase cancelled","تم إلغاء الشراء");else->""}
                if(status.isNotEmpty())Text(status,style=MaterialTheme.typography.bodySmall)
                if(commerce.busy)CircularProgressIndicator(Modifier.size(22.dp),strokeWidth=2.dp)
            }
        }
    },confirmButton={TextButton(onClick=onClose){Text(tr(ar,"Close","إغلاق"))}})
}
