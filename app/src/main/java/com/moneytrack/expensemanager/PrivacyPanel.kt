package com.moneytrack.expensemanager
import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.*
import java.util.concurrent.TimeUnit

class ReminderWorker(context:Context,params:WorkerParameters):Worker(context,params){
    override fun doWork():Result{
        return try{
            val store=Store(applicationContext)
            if(store.get("reminders","false")!="true")return Result.success()
            if(Build.VERSION.SDK_INT>=33&&applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return Result.success()
            val nm=applicationContext.getSystemService(NotificationManager::class.java)
            val channel="moneytrack_reminders";nm.createNotificationChannel(NotificationChannel(channel,"MoneyTrack reminders",NotificationManager.IMPORTANCE_DEFAULT))
            val intent=PendingIntent.getActivity(applicationContext,10,Intent(applicationContext,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val ar=store.get("lang","en")=="ar"
            nm.notify(10,Notification.Builder(applicationContext,channel).setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle("MoneyTrack").setContentText(tr(ar,"Review your transactions, budgets and upcoming bills.","راجع معاملاتك وميزانيتك وفواتيرك القادمة.")).setContentIntent(intent).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
            Result.success()
        }catch(_:Exception){Result.retry()}
    }
}
private fun reminders(context:Context,store:Store,on:Boolean){
    store.put("reminders",on.toString())
    val manager=WorkManager.getInstance(context)
    if(on)manager.enqueueUniquePeriodicWork("moneytrack_daily",ExistingPeriodicWorkPolicy.UPDATE,PeriodicWorkRequestBuilder<ReminderWorker>(1,TimeUnit.DAYS).setInitialDelay(1,TimeUnit.DAYS).build())else manager.cancelUniqueWork("moneytrack_daily")
}
@Composable internal fun PrivacyPanel(ar:Boolean,store:Store){
    val context=LocalContext.current;val activity=context as? Activity
    val km=context.getSystemService(KeyguardManager::class.java)
    var lock by remember{mutableStateOf(store.get("deviceLock","false")=="true")};var secure by remember{mutableStateOf(store.get("screenSecure","false")=="true")}
    var remind by remember{mutableStateOf(store.get("reminders","false")=="true")};var status by remember{mutableStateOf("")}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ok->if(ok){reminders(context,store,true);remind=true}else status=tr(ar,"Notification permission denied","تم رفض إذن الإشعارات")}
    val auth=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){r->if(r.resultCode==Activity.RESULT_OK){lock=!lock;store.put("deviceLock",lock.toString())}}
    Row{Text(tr(ar,"Require device credentials at startup","طلب رمز قفل الجهاز عند التشغيل"),Modifier.weight(1f));Switch(checked=lock,onCheckedChange={if(km.isDeviceSecure){km.createConfirmDeviceCredentialIntent("MoneyTrack","Confirm security setting")?.let{auth.launch(it)}}else status=tr(ar,"Set a device screen lock first.","فعّل قفل شاشة الهاتف أولًا.")})}
    Row{Text(tr(ar,"Block screenshots","منع تصوير الشاشة"),Modifier.weight(1f));Switch(secure,{v->secure=v;store.put("screenSecure",v.toString());if(v)activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)else activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)})}
    Row{Text(tr(ar,"Daily reminder","تذكير يومي"),Modifier.weight(1f));Switch(remind,{v->if(v&&Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)request.launch(Manifest.permission.POST_NOTIFICATIONS)else{reminders(context,store,v);remind=v}})}
    Text(tr(ar,"Reminders are approximate and contain no amounts. The lock uses your Android device credentials, not a separate MoneyTrack PIN.","التذكير تقريبي ولا يحتوي على مبالغ. القفل يستخدم رمز الجهاز وليس رمزًا مستقلًا للتطبيق."))
    Text(status)
}
