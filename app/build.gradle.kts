plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

android {
    namespace = "com.example.gestor_deudores"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.gestor_deudores"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    val room_version = "2.6.1" // Siempre verifica la última versión estable

    // 1. El motor principal de Room
    implementation("androidx.room:room-runtime:$room_version")

    // 2. Soporte para Corrutinas y Flow (Vital para que no se congele la app)
    implementation("androidx.room:room-ktx:$room_version")

    // 3. El compilador (KSP) que genera el código por detrás cuando compilas
    ksp("androidx.room:room-compiler:$room_version")
    
    // (Quitamos room-testing para evitar el error de offline mode, ya que probaremos por lógica Kotlin)
    
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    // Librería de navegación para Jetpack Compose
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Retrofit y Convertidor Gson para consultar la API de Tasas (Dólar BCV)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")

    // WorkManager para notificaciones automáticas de cierre de mes
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}