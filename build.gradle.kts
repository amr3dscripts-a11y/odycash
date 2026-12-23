import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.1"
}
repositories { google(); mavenCentral() }
dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    testImplementation(kotlin("test"))
}
// مفاتيح جوجل بتدخل وقت البناء من متغيرات البيئة (GitHub Secrets) ومش بتتكتب في الكود.
val genSecrets by tasks.registering {
    val outDir = layout.buildDirectory.dir("generated/secrets")
    val cid = System.getenv("CASHERK_CLIENT_ID") ?: ""
    val csec = System.getenv("CASHERK_CLIENT_SECRET") ?: ""
    outputs.dir(outDir)
    outputs.upToDateWhen { false }
    doLast {
        val f = outDir.get().file("com/amr3d/odycash/google/BuildSecrets.kt").asFile
        f.parentFile.mkdirs()
        f.writeText("package com.amr3d.odycash.google\n\nobject BuildSecrets {\n    const val CLIENT_ID = \"${cid.trim()}\"\n    const val CLIENT_SECRET = \"${csec.trim()}\"\n}\n")
    }
}
kotlin {
    jvmToolchain(17)
    sourceSets.named("main") { kotlin.srcDir(genSecrets) }
}
tasks.test { useJUnitPlatform() }
compose.desktop {
    application {
        mainClass = "com.amr3d.odycash.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Odycash"
            // وحدات جافا لازمة لربط جوجل: الإنترنت، والسيرفر المحلي لرد تسجيل الدخول، وتشفير HTTPS.
            modules("java.net.http", "jdk.httpserver", "jdk.crypto.ec", "java.naming")
            packageVersion = "0.1.0"
            windows { iconFile.set(project.file("src/main/resources/brand/ody.ico")) }
        }
    }
}
