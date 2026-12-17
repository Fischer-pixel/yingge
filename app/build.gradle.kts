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
        // 截断行尾注释（" #" 之后视为注释）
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

/** 可选签名配置：根目录 keystore.properties（不入库），不存在时 release 产物不签名。 */
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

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

        buildConfigField("String", "LLM_MODEL", envString("LLM_MODEL", "qwen3.8-max"))
        buildConfigField("String", "LLM_THINKING_MODE", envString("LLM_THINKING_MODE", "disabled"))
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // 本地开发便利：debug 构建从 .env 注入 Key
            buildConfigField("String", "DASHSCOPE_API_KEY", envString("DASHSCOPE_API_KEY"))
            buildConfigField("String", "DASHSCOPE_BASE_URL", envString("DASHSCOPE_BASE_URL"))
        }
        release {
            // release 构建不内嵌任何密钥或私有网关地址，Key 只能由用户在应用内填写
            buildConfigField("String", "DASHSCOPE_API_KEY", "\"\"")
            buildConfigField("String", "DASHSCOPE_BASE_URL", "\"\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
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
    implementation("androidx.media3:media3-transformer:1.7.1")
    implementation("androidx.media3:media3-effect:1.7.1")
    implementation("androidx.media3:media3-common:1.7.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
