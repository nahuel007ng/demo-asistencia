plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.municipal.blelab"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.municipal.blelab"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "dev.municipal.blelab.VerificacionMarcaciones"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    flavorDimensions += "ambiente"
    productFlavors {
        create("laboratorio") {
            dimension = "ambiente"
            buildConfigField("boolean", "INTEGRACION_ASISTENCIA", "false")
            buildConfigField("String", "ORIGEN_ASISTENCIA", "\"\"")
        }
        create("integracion") {
            dimension = "ambiente"
            applicationIdSuffix = ".pruebas"
            resValue("string", "app_name", "Asistencia · Pruebas")
            val origen = providers.gradleProperty("origenAsistenciaPruebas").orElse("").get()
            require(origen.isEmpty() || origen.matches(Regex("https://[A-Za-z0-9.-]+(?::[0-9]+)?/?"))) {
                "Indicá un origen HTTPS sin ruta en origenAsistenciaPruebas."
            }
            buildConfigField("boolean", "INTEGRACION_ASISTENCIA", "true")
            buildConfigField("String", "ORIGEN_ASISTENCIA", "\"$origen\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2025.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("junit:junit:4.13.2")
}
