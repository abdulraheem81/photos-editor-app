import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "com.example.photoeditor3dlut.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "PhotoEditor3DLut"
            packageVersion = System.getenv("VERSION_NAME") ?: "1.0.0"
            description = "3D LUT Photo Editor with Bulk Batch Mode"
            vendor = "PhotoEditor3DLut"

            windows {
                iconFile.set(project.file("icons/icon.ico"))
                menuGroup = "PhotoEditor3DLut"
                upgradeUuid = "8d3e4f1a-5c2b-4a9e-9f1d-2b3c4d5e6f7a"
            }
            macOS {
                iconFile.set(project.file("icons/icon.icns"))
                bundleID = "com.example.photoeditor3dlut"
            }
            linux {
                iconFile.set(project.file("icons/icon.png"))
                packageName = "photo-editor-3d-lut"
            }
        }
    }
}
