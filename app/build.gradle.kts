import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// ---------------------------------------------------------------------------
// Cấu hình đăng nhập Google (v1.4).
// Chỉ cần Web client ID (không phải bí mật). KHÔNG đưa client secret vào app.
// Thứ tự ưu tiên: biến môi trường > -PGOOGLE_WEB_CLIENT_ID > local.properties > .env
// Giá trị trống vẫn build được; nút đăng nhập sẽ báo "chưa cấu hình" khi chạy.
// ---------------------------------------------------------------------------
val googleWebClientId: String = run {
    val localProps = Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    val dotEnv: Map<String, String> = rootProject.file(".env")
        .takeIf { it.exists() }
        ?.readLines()
        ?.mapNotNull { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#") || !t.contains("=")) return@mapNotNull null
            val key = t.substringBefore("=").trim()
            val value = t.substringAfter("=").trim().removeSurrounding("\"").removeSurrounding("'")
            key to value
        }
        ?.toMap()
        .orEmpty()
    listOf(
        System.getenv("GOOGLE_WEB_CLIENT_ID"),
        project.findProperty("GOOGLE_WEB_CLIENT_ID") as String?,
        localProps.getProperty("GOOGLE_WEB_CLIENT_ID"),
        dotEnv["GOOGLE_WEB_CLIENT_ID"]
    ).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
}

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "vn.viettube.browser"
    compileSdk = 34

    defaultConfig {
        applicationId = "vn.viettube.browser"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "1.4"
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", buildConfigString(googleWebClientId))
    }

    signingConfigs {
        create("stable") {
            storeFile = rootProject.file("viettube.p12")
            storePassword = "ductube123"
            keyAlias = "ductube"
            keyPassword = "ductube123"
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stable")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stable")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // v1.3 — thư viện cá nhân (Room) + cài đặt thư viện (DataStore) + thumbnail (Coil)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("io.coil-kt:coil-compose:2.6.0")

    // v1.4 — Đăng nhập bằng Google (Credential Manager + xác minh ID token bằng thư viện chính thức).
    // Credentials 1.5+ / googleid 1.2+ yêu cầu compileSdk 35 (+ AGP 8.6), nên cố định bộ tương thích compileSdk 34.
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.api-client:google-api-client:2.9.4") {
        // Chỉ dùng GoogleIdTokenVerifier + NetHttpTransport + GsonFactory:
        // bỏ các phần không cần (Google Auth, Apache HTTP) để giảm kích thước APK.
        // Lưu ý: Guava là bắt buộc (google-oauth-client dùng cho cache khoá công khai).
        exclude(group = "com.google.auth")
        exclude(group = "com.google.http-client", module = "google-http-client-apache-v2")
        exclude(group = "org.apache.httpcomponents")
        exclude(group = "commons-codec")
    }

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    // Kiểm thử migration Room chạy trên JVM (SQLite + Context của Robolectric).
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core:1.6.1")
}
