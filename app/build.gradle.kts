plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ru.uust.vr11.schedule"
    compileSdk = 34

    defaultConfig {
        applicationId = "ru.uust.vr11.schedule"
        minSdk = 26
        targetSdk = 34
        // versionName должен совпадать с тегом GitHub-релиза (vX.Y.Z),
        // versionCode — строго возрастать при каждой публикации: по нему
        // UpdateChecker решает, предлагать ли обновление.
        //
        // 2.0.1 — исправление ложного «подписано другим ключом»: ApkInspector
        // читал архив без флагов подписи, не видел сертификат и блокировал
        // установку APK, подписанного тем же ключом.
        //
        // 2.0.2 — описание релиза показывается без markdown: диалог рисует
        // обычный текст, поэтому **жирный**, ссылки и нумерация снимаются при
        // разборе, а строки одного абзаца склеиваются.
        // 2.0.3 — разделение расписаний по кампусам и поддержка Нефтекамска.
        // 2.0.4 — прямой переход на действующее веб-расписание Уфы.
        // 2.0.5 — одна подложка и палитра для закреплённого виджета и превью.
        // 2.0.6 — отдельное дымчатое стекло рабочего стола.
        versionCode = 12
        versionName = "2.1.0"
    }

    buildTypes {
        release {
            // Чистый release подписывается только локально своим ключом (docs/release-signing.md).
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
    }

    composeOptions {
        // Compose-компилятор нужен для @Composable-функций Jetpack Glance
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")

    // UI на Jetpack Compose + Material 3
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Виджет
    implementation("androidx.glance:glance-appwidget:1.1.0")

    // Настройки (выбранная группа)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Сеть и парсинг
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.17.2")

    // Корутины и фоновые задачи
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.glance:glance-appwidget-testing:1.1.0")
    // ApplicationProvider для получения контекста в тестах виджета
    testImplementation("androidx.test:core-ktx:1.5.0")
    // В unit-тестах android.jar — заглушка, и org.json бросает «not mocked».
    // Настоящая реализация нужна, чтобы проверять парсер релизов GitHub.
    testImplementation("org.json:json:20240303")
}
