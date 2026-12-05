plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")
val billingKey = (System.getenv("MONEYTRACK_PLAY_PUBLIC_KEY") ?: "").trim().takeIf { it.matches(Regex("[A-Za-z0-9+/=]{100,2048}")) } ?: ""
val billingTest = System.getenv("MONEYTRACK_ENABLE_BILLING_TEST") == "true" && billingKey.isNotEmpty()
val adTestApp="ca-app-pub-3940256099942544~3347511713"
val adTestBanner="ca-app-pub-3940256099942544/6300978111"
val adTestReward="ca-app-pub-3940256099942544/5224354917"
fun adSetting(name:String,app:Boolean=false):String {
    val value=System.getenv(name)?.trim().orEmpty()
    val pattern=if(app) "ca-app-pub-[0-9]{16}~[0-9]{10}" else "ca-app-pub-[0-9]{16}/[0-9]{10}"
    return value.takeIf{it.matches(Regex(pattern))}.orEmpty()
}
val adApp=adSetting("MONEYTRACK_ADMOB_APP_ID",true)
val adBanner=adSetting("MONEYTRACK_ADMOB_BANNER_ID")
val adReward=adSetting("MONEYTRACK_ADMOB_REWARDED_ID")
val realAds=System.getenv("MONEYTRACK_ENABLE_REAL_ADS")=="true" && adApp.isNotEmpty() && adBanner.isNotEmpty() && adReward.isNotEmpty() && listOf(adApp,adBanner,adReward).none{it.startsWith("ca-app-pub-3940256099942544")}
if(System.getenv("MONEYTRACK_ENABLE_REAL_ADS")=="true") require(realAds){"Real AdMob requires three valid non-test IDs"}
val permanentStore=System.getenv("MONEYTRACK_KEYSTORE_PATH")?.let{file(it)}
val permanentPassword=System.getenv("MONEYTRACK_KEYSTORE_PASSWORD")
val permanentSigning=permanentStore!=null&&permanentPassword?.isNotBlank()==true
if(permanentSigning)require(permanentStore!!.isFile){"Permanent signing file missing"}
android {
    signingConfigs {
        if(permanentSigning) create("moneytrackPermanent") {
            storeFile=permanentStore!!
            storeType="PKCS12"
            storePassword=permanentPassword!!
            keyAlias="moneytrack"
            keyPassword=permanentPassword
            enableV1Signing=true
            enableV2Signing=true
            enableV3Signing=true
        }
    }
    namespace = "com.moneytrack.expensemanager"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.moneytrack.expensemanager"
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        versionName = "1.6.0"
        resValue("string", "moneytrack_play_public_key", billingKey.ifBlank { "NOT_CONFIGURED" })
    }
    buildTypes {
        debug {
            resValue("bool","moneytrack_billing_enabled",billingTest.toString())
            manifestPlaceholders["admobAppId"]=adTestApp
            resValue("bool","moneytrack_ads_enabled","true")
            resValue("string","moneytrack_banner_id",adTestBanner)
            resValue("string","moneytrack_reward_id",adTestReward)
        }
        release {
            if(permanentSigning)signingConfig=signingConfigs.getByName("moneytrackPermanent")
            resValue("bool","moneytrack_billing_enabled","false")
            manifestPlaceholders["admobAppId"]=if(realAds)adApp else adTestApp
            resValue("bool","moneytrack_ads_enabled",realAds.toString())
            resValue("string","moneytrack_banner_id",if(realAds)adBanner else adTestBanner)
            resValue("string","moneytrack_reward_id",if(realAds)adReward else adTestReward)
        }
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
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    testImplementation("junit:junit:4.13.2")
}
