plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "org.vulcao.protege"
    compileSdk = 34

    defaultConfig {
        applicationId = "org.vulcao.protege"
        minSdk = 26          // Android 8.0+ (aparelhos simples/idosos incluídos)
        targetSdk = 34
        versionCode = 3
        versionName = "0.3.0"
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
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        warningsAsErrors = true
        // Alvo 34 mantido nesta versão de teste, sem publicação na loja.
        // Só subir o alvo após validar permissões e retomada em APIs recentes.
        disable += "OldTargetApi"
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Dependência apenas dos testes JVM, não entra no APK.
    testImplementation("junit:junit:4.13.2")
}
