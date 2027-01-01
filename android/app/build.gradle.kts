import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("app.cash.paparazzi")
}

android {
    namespace = "com.odycash.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.odycash.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 20
        versionName = "1.0.19"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["appLabel"] = "@string/app_name"
        // false = التطبيق الحقيقي. true = نسخة المعاينة (داتا تجريبية، مفيش أي اتصال بجوجل).
        buildConfigField("boolean", "DEMO_DATA", "false")
    }

    // توقيع نسخة Odycash: مفتاح الإصدار بس (مفيش مفتاح تجربة في مسار البناء).
    // القيم بتتقرأ من متغيرات البيئة أو من keystore.properties بره المستودع — مش في الكود.
    signingConfigs {
        create("odycash") {
            val ks = System.getenv("ODYCASH_KEYSTORE") ?: rootProject.file("odycash-release.jks").absolutePath
            storeFile = file(ks)
            storePassword = System.getenv("ODYCASH_STORE_PASS")
            keyAlias = System.getenv("ODYCASH_KEY_ALIAS") ?: "odycash"
            keyPassword = System.getenv("ODYCASH_KEY_PASS") ?: System.getenv("ODYCASH_STORE_PASS")
        }
    }

    buildTypes {
        debug {
            // نسخة التجربة بتتوقّع بمفتاح debug الافتراضي بتاع أندرويد (بيتولّد لوحده)،
            // عشان الـAPK يتثبّت على الموبايل. مفتاح الإصدار الحقيقي في release بس.
        }
        // نسخة المعاينة: نفس كود الإصدار بالظبط، بس بمعرّف تطبيق مختلف واسم مختلف،
        // فبتتركب جنب التطبيق اللي على الموبايل ومش بتلمسه.
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            // build معاينة مش للنشر: بنوقّع بمفتاح debug الافتراضي عشان الـAPK يتركب
            // على الموبايل من غير ما نحتاج مفتاح الإصدار في الـCI.
            signingConfig = signingConfigs.getByName("debug")
            manifestPlaceholders["appLabel"] = "اودي كاش معاينة"
            buildConfigField("boolean", "DEMO_DATA", "true")
            matchingFallbacks += listOf("release")
        }
        release {
            // التوقيع يُفعَّل لاحقاً: ضع keystore.properties بجانب هذا الملف بالشكل:
            //   storeFile=release.keystore
            //   storePassword=...
            //   keyAlias=odycash
            //   keyPassword=...
            // أو مرّر القيم من متغيرات البيئة (الوركفلو يقرأ Secrets بنفس الأسماء).
            signingConfig = signingConfigs.getByName("odycash")
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    defaultConfig {
        // ربط كاشيرك: معرّف وسر عميل جوجل الخاص بكاشيرك. بيتقروا من متغيرات البيئة (Secrets في CI)
        // أو من ملف casherk.properties المحلي (مش بيترفع). لو فاضيين، شاشة كاشيرك بتبان «مش متظبط».
        val cp = Properties()
        val cf = rootProject.file("casherk.properties")
        if (cf.isFile) cf.inputStream().use { cp.load(it) }
        fun cv(name: String): String =
            (System.getenv(name)?.takeIf { it.isNotBlank() } ?: cp.getProperty(name) ?: "").trim().replace("\\", "").replace("\"", "")
        buildConfigField("String", "CASHERK_CLIENT_ID", "\"" + cv("CASHERK_CLIENT_ID") + "\"")
        buildConfigField("String", "CASHERK_CLIENT_SECRET", "\"" + cv("CASHERK_CLIENT_SECRET") + "\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    // قارئ الباركود: CameraX + ML Kit (الموديل مدمج في التطبيق، بيشتغل أوفلاين)
    implementation("androidx.camera:camera-core:1.3.4")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
    // لقطات الشاشة من نفس كود الواجهة على ماكينة البناء (بدون جهاز)
    testImplementation("app.cash.paparazzi:paparazzi:1.3.5")
}
