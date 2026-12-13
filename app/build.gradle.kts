plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Kunci tanda tangan tetap (opsional) diambil dari environment.
val keystorePath: String? = System.getenv("KEYSTORE_FILE")

android {
    namespace = "com.ruangakun.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "muse.kagebunshin"
        minSdk = 29
        targetSdk = 35
        versionCode = 27
        versionName = "1.3"
    }

    signingConfigs {
        if (!keystorePath.isNullOrBlank()) {
            create("fixed") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("fixed")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.wireguard.android:tunnel:1.0.20260102")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}

// TEMP: tangkap log build gagal ke release build-log (dihapus setelah ketemu)
val buildLog = StringBuilder()
try {
    val lm = project.logging
    val listenerClass = Class.forName("org.gradle.internal.logging.events.OutputEventListener")
    val proxy = java.lang.reflect.Proxy.newProxyInstance(
        listenerClass.classLoader, arrayOf(listenerClass)) { _, _, args ->
        try {
            val ev = args?.firstOrNull()
            val msg = ev?.javaClass?.getMethod("getMessage")?.invoke(ev)?.toString()
            if (!msg.isNullOrBlank()) synchronized(buildLog) { buildLog.append(msg).append('\n') }
        } catch (e: Exception) {}
        null
    }
    lm.javaClass.getMethod("addOutputEventListener", listenerClass).invoke(lm, proxy)
} catch (e: Exception) { println("log capture gagal: $e") }
gradle.buildFinished {
    if (failure != null) {
        try {
            val token = System.getenv("GITHUB_TOKEN") ?: return@buildFinished
            val text = synchronized(buildLog) { buildLog.toString() }.takeLast(60000)
            val esc = text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")
            val body = "{\"tag_name\":\"build-log\",\"name\":\"build-log\",\"body\":\"" + esc + "\"}"
            val conn = java.net.URL("https://api.github.com/repos/dentaatk/MusClone/releases")
                .openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toByteArray()) }
            println("build-log upload: " + conn.responseCode)
        } catch (e: Exception) { println("build-log gagal: $e") }
    }
}
