import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/** 从项目根目录 .env 读取密钥；文件不存在时回退为空值，应用内可再覆盖。 */
fun readEnv(): Map<String, String> {
    val file = rootProject.file(".env")
    if (!file.exists()) return emptyMap()
    val map = mutableMapOf<String, String>()
    file.readLines().forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#")) return@forEach
        val idx = line.indexOf('=')
        if (idx <= 0) return@forEach
        val key = line.substring(0, idx).trim()
        var value = line.substring(idx + 1).trim()
        // 截断行尾注释（前作的 .env 使用 " #" 分隔注释）
        val comment = value.indexOf(" #")
        if (comment >= 0) value = value.substring(0, comment).trim()
        if (value.length >= 2 && (value.startsWith("\"") && value.endsWith("\""))) {
            value = value.substring(1, value.length - 1)
        }
        map[key] = value
    }
    return map
}

val env = readEnv()

fun envString(key: String, fallback: String = ""): String =
    "\"${(env[key] ?: fallback).replace("\\", "\\\\").replace("\"", "\\\"")}\""

android {
    namespace = "com.yingge.frame"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.yingge.frame"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "DASHSCOPE_API_KEY", envString("DASHSCOPE_API_KEY"))
        buildConfigField("String", "DASHSCOPE_BASE_URL", envString("DASHSCOPE_BASE_URL"))
        buildConfigField("String", "LLM_MODEL", envString("LLM_MODEL", "qwen3.8-max"))
        buildConfigField("String", "LLM_THINKING_MODE", envString("LLM_THINKING_MODE", "disabled"))
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
