package com.moneytrack.expensemanager
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.*
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.*

internal class MoneyAds(private val activity:Activity?){
    var ready by mutableStateOf(false);private set
    var privacyRequired by mutableStateOf(false);private set
    var busy by mutableStateOf(false);private set
    var notice by mutableStateOf("");private set
    private var active=false
    private var initialized=false
    private var generation=0
    private var lastReward:Long?=null
    private val main=Handler(Looper.getMainLooper())
    private fun post(block:()->Unit){main.post{block()}}
    private val consent=activity?.let{UserMessagingPlatform.getConsentInformation(it)}
    val enabled=activity?.resources?.getBoolean(R.bool.moneytrack_ads_enabled)==true
    fun start(){
        if(!enabled||active||activity==null||consent==null)return
        active=true;val g=++generation
        consent.requestConsentInfoUpdate(activity,ConsentRequestParameters.Builder().build(),{
            if(active&&g==generation)UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity){
                if(active&&g==generation)afterConsent()
            }
        },{if(active&&g==generation){privacyRequired=consent.privacyOptionsRequirementStatus==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;if(consent.canRequestAds())afterConsent()}})
    }
    private fun afterConsent(){
        val a=activity?:return;val c=consent?:return
        privacyRequired=c.privacyOptionsRequirementStatus==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if(!active||!c.canRequestAds()){ready=false;return}
        if(initialized){ready=true;return}
        val g=generation
        MobileAds.initialize(a.applicationContext){post{initialized=true;if(active&&g==generation&&c.canRequestAds())ready=true}}
    }
    fun stop(){active=false;generation++;ready=false;busy=false}
    fun privacy(){
        val a=activity?:return
        if(!active||!privacyRequired||busy)return
        ready=false
        UserMessagingPlatform.showPrivacyOptionsForm(a){if(active)afterConsent()}
    }
    fun reward(onEarned:()->Unit){
        val a=activity?:return
        val last=lastReward
        if(!active||!ready||busy||consent?.canRequestAds()!=true||(last!=null&&SystemClock.elapsedRealtime()-last<120000L))return
        val g=generation;busy=true;notice=""
        RewardedAd.load(a,a.getString(R.string.moneytrack_reward_id),AdRequest.Builder().build(),object:RewardedAdLoadCallback(){
            override fun onAdFailedToLoad(error:LoadAdError){if(active&&g==generation){busy=false;notice="unavailable"}}
            override fun onAdLoaded(ad:RewardedAd){
                if(!active||g!=generation||a.isFinishing||a.isDestroyed||!a.hasWindowFocus()||consent?.canRequestAds()!=true){if(active&&g==generation){busy=false;notice="unavailable"};return}
                lastReward=SystemClock.elapsedRealtime()
                ad.fullScreenContentCallback=object:FullScreenContentCallback(){
                    override fun onAdDismissedFullScreenContent(){if(active&&g==generation)busy=false}
                    override fun onAdFailedToShowFullScreenContent(error:AdError){if(active&&g==generation){busy=false;notice="unavailable"}}
                }
                ad.show(a){if(active&&g==generation)onEarned()}
            }
        })
    }
}
@Composable internal fun rememberMoneyAds(allowed:Boolean):MoneyAds{
    val context=LocalContext.current;val ads=remember(context){MoneyAds(context as? Activity)}
    DisposableEffect(ads,allowed){if(allowed)ads.start();onDispose{ads.stop()}}
    return ads
}
@Composable internal fun MoneyBanner(ar:Boolean,ads:MoneyAds){
    if(!ads.ready)return
    val context=LocalContext.current
    val view=remember{AdView(context).apply{setAdSize(AdSize.BANNER);adUnitId=context.getString(R.string.moneytrack_banner_id)}}
    var loaded by remember{mutableStateOf(false)}
    DisposableEffect(view){
        view.adListener=object:AdListener(){override fun onAdLoaded(){loaded=true};override fun onAdFailedToLoad(error:LoadAdError){loaded=false}}
        view.loadAd(AdRequest.Builder().build())
        onDispose{view.destroy()}
    }
    Column(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally){
        if(loaded)Text(tr(ar,"Advertisement","إعلان"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        AndroidView(factory={view},modifier=Modifier.width(320.dp).height(if(loaded)50.dp else 0.dp))
    }
}
@Composable internal fun RewardReportButton(ar:Boolean,ads:MoneyAds,onEarned:()->Unit){
    if(!ads.ready)return
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
        OutlinedButton(onClick={ads.reward(onEarned)},enabled=!ads.busy,modifier=Modifier.fillMaxWidth()){
            if(ads.busy)CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)else Text(tr(ar,"Watch an optional ad · unlock report for this session","شاهد إعلانًا اختياريًا وافتح التقرير لهذه الجلسة"))
        }
        if(ads.notice=="unavailable")Text(tr(ar,"Ad unavailable. Basic reports remain free.","الإعلان غير متاح. التقارير الأساسية تظل مجانية."),style=MaterialTheme.typography.bodySmall)
    }
}
@Composable internal fun AdPrivacyButton(ar:Boolean,ads:MoneyAds){
    OutlinedButton(onClick={ads.privacy()},enabled=!ads.busy,modifier=Modifier.fillMaxWidth()){Text(tr(ar,"Ad privacy choices","خيارات خصوصية الإعلانات"))}
}
