package com.moneytrack.expensemanager
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private fun googleClient(context:Context):String{
    val id=context.resources.getIdentifier("default_web_client_id","string",context.packageName)
    return if(id!=0)context.getString(id)else ""
}
private fun configured(context:Context)=FirebaseApp.getApps(context).isNotEmpty()&&googleClient(context).isNotBlank()
private fun applyAnalytics(context:Context,allowed:Boolean){
    if(!configured(context))return
    val a=FirebaseAnalytics.getInstance(context)
    a.setConsent(mapOf(FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE to if(allowed)FirebaseAnalytics.ConsentStatus.GRANTED else FirebaseAnalytics.ConsentStatus.DENIED,
        FirebaseAnalytics.ConsentType.AD_STORAGE to FirebaseAnalytics.ConsentStatus.DENIED,
        FirebaseAnalytics.ConsentType.AD_USER_DATA to FirebaseAnalytics.ConsentStatus.DENIED,
        FirebaseAnalytics.ConsentType.AD_PERSONALIZATION to FirebaseAnalytics.ConsentStatus.DENIED))
    a.setAnalyticsCollectionEnabled(allowed)
}
private suspend fun signIn(activity:Activity):FirebaseUser{
    val option=GetSignInWithGoogleOption.Builder(googleClient(activity)).build()
    val request=GetCredentialRequest.Builder().addCredentialOption(option).build()
    val result=CredentialManager.create(activity).getCredential(activity,request)
    val credential=result.credential
    require(credential is CustomCredential&&credential.type==GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
    val google=GoogleIdTokenCredential.createFrom(credential.data)
    return requireNotNull(FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(google.idToken,null)).await().user)
}
@Composable internal fun GoogleGate(store:Store,content:@Composable (FirebaseUser?)->Unit){
    val context=LocalContext.current
    if(!configured(context)){
        if(store.get("googleOwner","").isEmpty())content(null)
        else MaterialTheme{Surface(Modifier.fillMaxSize()){Box(contentAlignment=Alignment.Center){Text("Google configuration is required to unlock this ledger. / يلزم إعداد جوجل لفتح السجل.")}}}
        return
    }
    val auth=remember{FirebaseAuth.getInstance()}
    var user by remember{mutableStateOf(auth.currentUser)}
    var owner by remember{mutableStateOf(store.get("googleOwner",""))}
    var status by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val ar=store.get("lang",if(java.util.Locale.getDefault().language=="ar")"ar"else "en")=="ar"
    DisposableEffect(auth){
        val listener=FirebaseAuth.AuthStateListener{a->user=a.currentUser;owner=store.get("googleOwner","")}
        auth.addAuthStateListener(listener);onDispose{auth.removeAuthStateListener(listener)}
    }
    LaunchedEffect(user?.uid){
        val u=user
        if(u!=null){
            val bound=store.get("googleOwner","")
            if(bound.isEmpty()){store.put("googleOwner",u.uid);owner=u.uid}
            else if(bound!=u.uid){status=tr(ar,"This local ledger belongs to another Google account. Use the original account.","السجل المحلي مرتبط بحساب آخر. استخدم الحساب الأصلي.");auth.signOut();runCatching{CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())}}
        }
        applyAnalytics(context,u!=null&&owner==u.uid&&store.get("analyticsOptIn","false")=="true")
    }
    if(user!=null&&owner==user?.uid){content(user);return}
    MaterialTheme(colorScheme=moneyScheme(store.get("dark","false")=="true"),shapes=moneyShapes){
        Surface(Modifier.fillMaxSize()){
            Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF064638),Color(0xFF092B24)))).statusBarsPadding().navigationBarsPadding().padding(26.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                Box(Modifier.size(96.dp).background(Color(0xFFB6F3D8),RoundedCornerShape(28.dp)),contentAlignment=Alignment.Center){Icon(Icons.Rounded.AccountBalanceWallet,null,tint=Color(0xFF075B48),modifier=Modifier.size(54.dp))}
                Spacer(Modifier.height(20.dp));Text("MoneyTrack",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.ExtraBold,color=Color.White)
                Text(tr(ar,"Track smart. Save more.","تابع أموالك بذكاء وادخر أكثر"),color=Color(0xFFB6F3D8))
                Spacer(Modifier.height(34.dp))
                Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Text(tr(ar,"Welcome","مرحبًا بك"),fontWeight=FontWeight.Bold,color=Color(0xFF172B25),style=MaterialTheme.typography.titleLarge)
                    Text(tr(ar,"Sign in to access your local ledger. Financial records are not synced to Google.","سجل الدخول للوصول إلى السجل المحلي. لا تتم مزامنة المعاملات المالية مع جوجل."),color=Color(0xFF53685F))
                    Button(onClick={val activity=context as? Activity;if(activity!=null){busy=true;status="";scope.launch{try{signIn(activity)}catch(_:Exception){status=tr(ar,"Sign-in was not completed. Check connection and account.","لم يكتمل تسجيل الدخول. تحقق من الاتصال والحساب.")}finally{busy=false}}}},enabled=!busy,modifier=Modifier.fillMaxWidth()){if(busy)CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp,color=MaterialTheme.colorScheme.onPrimary)else Text(tr(ar,"Sign in with Google","تسجيل الدخول باستخدام Google"))}
                    if(status.isNotBlank())Text(status,color=Color(0xFFBA3B47),style=MaterialTheme.typography.bodySmall)
                }}
            }
        }
    }
}
@Composable internal fun ProfileDialog(ar:Boolean,user:FirebaseUser?,store:Store,onClose:()->Unit){
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var allowed by remember{mutableStateOf(store.get("analyticsOptIn","false")=="true")}
    var confirm by remember{mutableStateOf(false)};var busy by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest={if(!busy)onClose()},icon={Icon(Icons.Rounded.AccountCircle,null)},title={Text(tr(ar,"Your account","حسابك"))},text={
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            if(user==null)Text(tr(ar,"Local mode. Google sign-in and statistics are not configured in this build.","الوضع المحلي. لم يتم إعداد تسجيل الدخول بجوجل والإحصائيات في هذه النسخة."))
            else{
                Text(user.displayName.orEmpty(),fontWeight=FontWeight.Bold);Text(user.email.orEmpty())
                Text(tr(ar,"Your ledger stays on this phone. Signing out locks it until the original account signs in.","يظل السجل على هاتفك. بعد الخروج يلزم نفس الحساب للوصول إليه."))
                HorizontalDivider()
                Row(verticalAlignment=Alignment.CenterVertically){Text(tr(ar,"Share usage statistics","مشاركة إحصائيات الاستخدام"),Modifier.weight(1f));Switch(checked=allowed,onCheckedChange={v->allowed=v;store.put("analyticsOptIn",v.toString());applyAnalytics(context,v);if(!v)FirebaseAnalytics.getInstance(context).resetAnalyticsData()},enabled=!busy)}
                Text(tr(ar,"Optional usage analytics; no amounts, notes, categories or email are supplied as custom analytics events.","إحصائيات اختيارية؛ لا تُرسل مبالغ أو ملاحظات أو تصنيفات أو بريد كأحداث تحليلية مخصصة."),style=MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick={busy=true;scope.launch{applyAnalytics(context,false);runCatching{CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())};FirebaseAuth.getInstance().signOut();onClose()}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Icon(Icons.Rounded.Logout,null);Spacer(Modifier.width(8.dp));Text(tr(ar,"Sign out","تسجيل الخروج"))}
                TextButton(onClick={confirm=true},enabled=!busy){Text(tr(ar,"Delete account and local data","حذف الحساب والبيانات المحلية"),color=MaterialTheme.colorScheme.error)}
                if(confirm){
                    Text(tr(ar,"Permanently delete the Firebase account and local ledger including local backups? Export a backup first.","حذف حساب Firebase والسجل والنسخ المحلية نهائيًا؟ صدّر نسخة احتياطية أولًا."),color=MaterialTheme.colorScheme.error)
                    Button(onClick={busy=true;user.delete().addOnCompleteListener{task->if(task.isSuccessful){applyAnalytics(context,false);FirebaseAnalytics.getInstance(context).resetAnalyticsData();if(store.get("googleOwner","")==user.uid)store.clear();val auth=FirebaseAuth.getInstance();if(auth.currentUser==null||auth.currentUser?.uid==user.uid)auth.signOut();onClose()}else{status=tr(ar,"Deletion failed. Reauthenticate and retry.","تعذر الحذف. سجل الدخول مجددًا وأعد المحاولة.")};busy=false}},enabled=!busy){Text(tr(ar,"Permanently delete","حذف نهائي"))}
                    TextButton(onClick={confirm=false},enabled=!busy){Text(tr(ar,"Cancel","إلغاء"))}
                }
            }
            Text(status)
        }
    },confirmButton={TextButton(onClick=onClose,enabled=!busy){Text(tr(ar,"Close","إغلاق"))}})
}
