plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Signature : si les variables ANDROID_KEYSTORE_* sont fournies (secrets GitHub),
// l'APK est signé avec la clé de l'entreprise et chaque mise à jour s'installe
// par-dessus la précédente. Sinon, signature de débogage (installation possible,
// mais une mise à jour demandera de désinstaller l'ancienne version).
val keystoreFile = System.getenv("ANDROID_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "fr.ambulancesanteservice.widget"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.ambulancesanteservice.widget"
        minSdk = 26
        targetSdk = 35
        // Toujours au-dessus des versions 1.0.x (codes 1 à 99) : la mise à jour s'installe par-dessus.
        versionCode = 102 + (System.getenv("WIDGET_VERSION_CODE") ?: "0").toInt()
        versionName = System.getenv("WIDGET_VERSION_NAME") ?: "1.3"
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = keystoreFile
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystoreFile != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
