plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")
val billingKey = (System.getenv("MONEYTRACK_PLAY_PUBLIC_KEY") ?: "").trim().takeIf { it.matches(Regex("[A-Za-z0-9+/=]{100,2048}")) } ?: ""
val billingTest = System.getenv("MONEYTRACK_ENABLE_BILLING_TEST") == "true" && billingKey.isNotEmpty()
android {
    namespace = "com.moneytrack.expensemanager"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.moneytrack.expensemanager"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.4.0"
        resValue("string", "moneytrack_play_public_key", billingKey.ifBlank { "NOT_CONFIGURED" })
    }
    buildTypes {
        debug { resValue("bool", "moneytrack_billing_enabled", billingTest.toString()) }
        release { resValue("bool", "moneytrack_billing_enabled", "false") }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-analytics")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("com.android.billingclient:billing:8.0.0")
    implementation("androidx.compose.animation:animation")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    debugImplementation("com.google.android.gms:play-services-ads:23.6.0")
    debugImplementation("com.google.android.ump:user-messaging-platform:3.1.0")
    testImplementation("junit:junit:4.13.2")
}
