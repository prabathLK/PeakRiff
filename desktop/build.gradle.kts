import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.stream)

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.animation)
    implementation(compose.foundation)
    implementation(compose.ui)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.lavaplayer)
    implementation(libs.slf4j.simple)

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.prabath.peakriff.desktop.MainKt"

        jvmArgs(
            "-Dorg.slf4j.simpleLogger.defaultLogLevel=warn",
            "-Dskiko.vsync.enabled=true",
            "-Dskiko.fps.enabled=false",
            "-XX:+UseG1GC",
            "-XX:MaxGCPauseMillis=15",
        )

        nativeDistributions {
            targetFormats(
                TargetFormat.Msi,
                TargetFormat.Exe,
                TargetFormat.Dmg,
                TargetFormat.Deb,
                TargetFormat.Rpm,
            )
            packageName = "PeakRiff"
            packageVersion = "1.0.4"
            description = "PeakRiff — Open-Source Music Player"
            vendor = "PeakRiff"
            copyright = "Copyright (c) 2026 PeakRiff Contributors"

            modules(
                "java.desktop",
                "java.instrument",
                "java.logging",
                "java.naming",
                "java.net.http",
                "java.scripting",
                "java.security.jgss",
                "java.sql",
                "java.xml",
                "jdk.crypto.ec",
                "jdk.management",
                "jdk.unsupported",
            )

            windows {
                menuGroup = "PeakRiff"
                dirChooser = true
                shortcut = true
                perUserInstall = true
                upgradeUuid = "9d8a5c32-6a4b-4b77-9a4e-6e1c4a9b2f10"
                iconFile.set(project.file("src/main/resources/peakriff.ico"))
            }

            linux {
                packageName = "peakriff"
                debMaintainer = "Amila Prabath Kumara <support@prabath.top>"
                menuGroup = "AudioVideo;Audio;Player"
                appCategory = "AudioVideo"
                shortcut = true
                iconFile.set(project.file("src/main/resources/peakriff.png"))
            }

            macOS {
                bundleID = "com.prabath.peakriff.desktop"
                dockName = "PeakRiff"
                appCategory = "public.app-category.music"
                iconFile.set(project.file("src/main/resources/peakriff.icns"))
            }
        }
    }
}

// Brand the generated Windows MSI wizard with PeakRiff's exact logo bitmaps (replaces default WiX red CD-ROM art)
val winPkgDir = layout.projectDirectory.dir("packaging/windows")

tasks.withType<AbstractJPackageTask>().configureEach {
    if (name.contains("Msi", ignoreCase = true)) {
        val brandScript = winPkgDir.file("brand-msi.ps1")
        val dialogBmp = winPkgDir.file("wix-dialog.bmp")
        val bannerBmp = winPkgDir.file("wix-banner.bmp")
        val outDirProvider = destinationDir
        inputs.dir(winPkgDir)
        doLast {
            val isWindows = System.getProperty("os.name", "").lowercase().contains("win")
            if (!isWindows) return@doLast
            val msiFiles = outDirProvider.get().asFile.listFiles { f -> f.isFile && f.extension.equals("msi", true) }
                ?: return@doLast
            for (msi in msiFiles) {
                val proc = ProcessBuilder(
                    "powershell",
                    "-NoProfile",
                    "-ExecutionPolicy",
                    "Bypass",
                    "-File",
                    brandScript.asFile.absolutePath,
                    "-MsiPath",
                    msi.absolutePath,
                    "-DialogBmp",
                    dialogBmp.asFile.absolutePath,
                    "-BannerBmp",
                    bannerBmp.asFile.absolutePath,
                ).inheritIO().start()
                val exit = proc.waitFor()
                if (exit != 0) {
                    throw GradleException("Failed to embed PeakRiff branding bitmaps into ${msi.name} (exit $exit)")
                }
            }
        }
    }
}
