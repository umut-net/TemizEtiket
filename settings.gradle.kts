pluginManagement {
    // Plugin sürümlerini burada merkezi olarak tanımla. Böylece modül veya
    // kök build dosyalarında sürüm belirtilmese bile Gradle çözümleyebilir.
    plugins {
        id("com.android.application") version "8.8.2"
        id("org.jetbrains.kotlin.android") version "2.4.0"
        id("org.jetbrains.kotlin.plugin.compose") version "2.4.0"
    }

    // Google'ın resmî yöntemi: AGP'nin gömülü D8/R8 sürümünü güncel R8 ile değiştir.
    // LiteRT-LM 0.20.0 içindeki Java 25 bytecode (major 69) için gereklidir.
    buildscript {
        repositories {
            google()
            mavenCentral()
        }
        dependencies {
            classpath("com.android.tools:r8:9.5.25")
        }
    }

    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "TemizEtiket"
include(":app")
