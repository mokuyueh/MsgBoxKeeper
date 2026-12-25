plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.mokuyueh.msgboxkeeper2026"
    compileSdk = 34

    defaultConfig {
        // 1.5.0 起的正式套件名稱：公開發布後不能再改（上面的 namespace 只是程式碼的分類名稱，不影響安裝）
        applicationId = "com.mokuyueh.msgboxkeeper.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 56
        versionName = "1.5.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
        // 測試版（按 ▶ 安裝的）：可以和正式版同時裝在手機上；名稱與圖示都標示 Beta
        debug {
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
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
        // Shizuku 常駐服務用的介面描述檔（AIDL）
        aidl = true
    }
    // APK 檔名：MsgBoxKeeper-版本號.apk（測試版是 MsgBoxKeeper-版本號-beta.apk），每一版不會互相覆蓋
    applicationVariants.all {
        val variant = this
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                "MsgBoxKeeper-${variant.versionName}.apk"
        }
    }
    // 正式版輸出時略過「程式碼品質檢查」（lint）：
    // 它內建的舊版 Kotlin 認不得 Android Studio 新附的 Java 25，會直接報錯中斷
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.core:core-ktx:1.13.1")
    // 讀取照片的拍攝資訊（EXIF：拍照日期、相機、光圈、GPS、照片方向）
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Shizuku（免費、開源）：讀 LINE 聊天室圖片的測試功能
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
}
