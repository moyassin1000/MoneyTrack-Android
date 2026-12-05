package com.moneytrack.expensemanager
import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.*

internal fun adsAvailable()=true
private object TestAdIds{
    const val banner="ca-app-pub-3940256099942544/6300978111"
    const val interstitial="ca-app-pub-3940256099942544/1033173712"
    const val rewarded="ca-app-pub-3940256099942544/5224354917"
}
@Composable internal fun TestAdsPanel(ar:Boolean){
    val context=LocalContext.current;val activity=context as? Activity
    var ready by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    var banner by remember{mutableStateOf(false)};var rewarded by remember{mutableIntStateOf(0)};var active by remember{mutableStateOf(true)}
    var lastFull by remember{mutableLongStateOf(0L)}
    val consent=remember{UserMessagingPlatform.getConsentInformation(context)}
    val adView=remember{AdView(context).apply{setAdSize(AdSize.BANNER);adUnitId=TestAdIds.banner}}
    DisposableEffect(Unit){onDispose{active=false;adView.destroy()}}
    fun start(){val a=activity?:return;busy=true
        consent.requestConsentInfoUpdate(a,ConsentRequestParameters.Builder().build(),{
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(a){error->
                if(!active)return@loadAndShowConsentFormIfRequired
                if(consent.canRequestAds()){MobileAds.initialize(context){if(active){ready=true;busy=false;status=tr(ar,"Test ads ready","الإعلانات التجريبية جاهزة")}}}
                else{busy=false;status=error?.message?:tr(ar,"Consent required","يلزم إذن الخصوصية")}
            }
        },{error->if(active){busy=false;status=error.message}})
    }
    Text(tr(ar,"Developer-only sandbox. Demo IDs; no revenue. No transaction data is supplied to ads.","وضع اختبار للمطور فقط. معرفات تجريبية بلا أرباح. لا ترسل بيانات المعاملات للإعلانات."))
    Button(onClick={start()},enabled=activity!=null&&!ready&&!busy){Text(tr(ar,"Initialize test ads","تهيئة الإعلانات التجريبية"))}
    if(consent.privacyOptionsRequirementStatus==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED&&activity!=null)TextButton(onClick={UserMessagingPlatform.showPrivacyOptionsForm(activity){err->status=err?.message.orEmpty();if(!consent.canRequestAds()){ready=false;banner=false}}}){Text(tr(ar,"Privacy options","خيارات الخصوصية"))}
    if(ready){
        Button(onClick={if(!banner){banner=true;adView.loadAd(AdRequest.Builder().build())}else banner=false}){Text(if(banner)tr(ar,"Hide test banner","إخفاء البانر")else tr(ar,"Show test banner","عرض بانر تجريبي"))}
        if(banner)AndroidView(factory={adView},modifier=Modifier.fillMaxWidth())
        Button(enabled=!busy,onClick={if(System.currentTimeMillis()-lastFull<60000L){status=tr(ar,"Frequency cap: one per minute","الحد: إعلان واحد بالدقيقة")}else if(activity!=null){busy=true;InterstitialAd.load(context,TestAdIds.interstitial,AdRequest.Builder().build(),object:InterstitialAdLoadCallback(){
            override fun onAdFailedToLoad(error:LoadAdError){if(active){busy=false;status=error.message}}
            override fun onAdLoaded(ad:InterstitialAd){if(!active)return;ad.fullScreenContentCallback=object:FullScreenContentCallback(){override fun onAdDismissedFullScreenContent(){if(active)busy=false};override fun onAdFailedToShowFullScreenContent(error:AdError){if(active){busy=false;status=error.message}}};lastFull=System.currentTimeMillis();ad.show(activity)}
        })}}){Text(tr(ar,"Test interstitial","اختبار إعلان كامل"))}
        Button(enabled=!busy,onClick={if(System.currentTimeMillis()-lastFull<60000L){status=tr(ar,"Frequency cap: one per minute","الحد: إعلان واحد بالدقيقة")}else if(activity!=null){busy=true;RewardedAd.load(context,TestAdIds.rewarded,AdRequest.Builder().build(),object:RewardedAdLoadCallback(){
            override fun onAdFailedToLoad(error:LoadAdError){if(active){busy=false;status=error.message}}
            override fun onAdLoaded(ad:RewardedAd){if(!active)return;ad.fullScreenContentCallback=object:FullScreenContentCallback(){override fun onAdDismissedFullScreenContent(){if(active)busy=false};override fun onAdFailedToShowFullScreenContent(error:AdError){if(active){busy=false;status=error.message}}};lastFull=System.currentTimeMillis();ad.show(activity){if(active)rewarded++}}
        })}}){Text(tr(ar,"Watch test ad for one demo reward","شاهد إعلانًا تجريبيًا لمكافأة اختبار"))}
        Text(tr(ar,"Demo rewards: ","المكافآت التجريبية: ")+rewarded)
    }
    if(busy)CircularProgressIndicator()
    Text(status)
}
