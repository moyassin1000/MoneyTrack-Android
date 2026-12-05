package com.moneytrack.expensemanager
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
@Composable internal fun ProfileDialog(ar:Boolean,store:Store,onClose:()->Unit){AlertDialog(onDismissRequest=onClose,title={Text(tr(ar,"Your account","حسابك"))},text={Text(tr(ar,"Local mode. Google sign-in is not configured.","الوضع المحلي. تسجيل الدخول بجوجل غير مفعل."))},confirmButton={TextButton(onClick=onClose){Text(tr(ar,"Close","إغلاق"))}})}
@Composable internal fun ProDialog(ar:Boolean,onClose:()->Unit){AlertDialog(onDismissRequest=onClose,title={Text("MoneyTrack Pro")},text={Text(tr(ar,"Google Play purchase is not configured.","الشراء عبر Google Play غير مفعل."))},confirmButton={TextButton(onClick=onClose){Text(tr(ar,"Close","إغلاق"))}})}
