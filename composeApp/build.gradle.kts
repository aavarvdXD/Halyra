import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeHotReload)
}

kotlin {
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            @Suppress("DEPRECATION")
            implementation(compose.materialIconsExtended)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutinesSwing)
            implementation("com.github.weisj:jsvg:2.2.0")
        }
    }
}


compose.desktop {
    application {
        mainClass = "com.aavarvd.halyra.MainKt"

        buildTypes.release.proguard {
            configurationFiles.from(project.file("compose-desktop.pro"))
        }

        nativeDistributions {
            val osName = System.getProperty("os.name").lowercase()
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Halyra"
            packageVersion = "2.4.0"
            macOS {
                packageVersion = "2.4.0"
                dmgPackageVersion = "2.4.0"
                pkgPackageVersion = "2.4.0"
            }
            windows {
                menu = true
                shortcut = true
                upgradeUuid = "0272e65c-a022-4e71-8b7d-54e31efd3949"
            }
            linux {
                shortcut = true
            }
            modules("java.instrument", "jdk.unsupported")
        }
    }
}
