import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.awt.Color as AwtColor
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation(compose.components.resources)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
}

val pickyVersion = "1.0.0"

compose.desktop {
    application {
        mainClass = "com.charitys411world.picky.desktop.MainKt"

        // Auto-select a full JDK that includes jpackage.exe (Android Studio's bundled JBR omits it).
        val jpackageName = if (System.getProperty("os.name").lowercase().contains("win")) "jpackage.exe" else "jpackage"
        val candidateJdks = buildList {
            System.getenv("JAVA_HOME")?.let { add(file(it)) }
            file("C:/Program Files/Eclipse Adoptium").listFiles()?.sortedByDescending { it.name }?.let { addAll(it) }
            file("C:/Program Files/Java").listFiles()?.sortedByDescending { it.name }?.let { addAll(it) }
        }
        candidateJdks.firstOrNull { File(it, "bin/$jpackageName").exists() }?.let { jdkDir ->
            javaHome = jdkDir.absolutePath
        }

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "PICKY-Planner"
            packageVersion = pickyVersion
            description = "P.I.C.K.Y. Planner — Personalize It. Change It. Keep it You. (All-in-One Offline Planner)"
            vendor = "Charity's 411 World"
            copyright = "© 2026 Charity's 411 World"

            // Bundles MIT Piper offline neural voice engine + Public Domain Kristin/John voices into app/resources/
            val voiceBundleDir = rootProject.layout.projectDirectory.dir("tools/voice_bundle")
            if (voiceBundleDir.asFile.exists()) {
                appResourcesRootDir.set(voiceBundleDir)
            }

            modules("java.desktop", "java.prefs", "java.logging")

            windows {
                menuGroup = "P.I.C.K.Y. Planner"
                shortcut = true
                perUserInstall = true
                dirChooser = true
                upgradeUuid = "9e41b8d2-3c56-4a7f-8b19-2d411c7e1000"
                iconFile.set(project.file("src/main/resources/picky.ico"))
            }
        }
    }
}

tasks.register<Zip>("packageWindowsZip") {
    group = "compose desktop"
    description = "Creates a standalone portable Windows .zip containing PICKY-Planner.exe, bundled JRE, and offline neural voices."
    dependsOn("createDistributable")
    from(layout.buildDirectory.dir("compose/binaries/main/app"))
    include("PICKY-Planner/**")
    archiveFileName.set("PICKY-Planner-$pickyVersion-Windows-Portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

tasks.register("packageMsix") {
    group = "compose desktop"
    description = "Packages P.I.C.K.Y. Planner as a Microsoft Store-ready .msix using Windows SDK makeappx.exe."
    dependsOn("createDistributable")

    val identityName = (project.findProperty("pickyMsixIdentityName") as String?) ?: "Charitys411World.PICKYPlanner"
    val publisher = (project.findProperty("msixPublisher") as String?) ?: "CN=Charitys411World"
    val publisherDisplay = (project.findProperty("msixPublisherDisplayName") as String?) ?: "Charity's 411 World of Different Thinking Apps"
    val msixVersion = "$pickyVersion.0"

    doLast {
        val kitsRoot = file("C:/Program Files (x86)/Windows Kits/10/bin")
        val makeAppx = kitsRoot.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedByDescending { it.name }
            ?.map { File(it, "x64/makeappx.exe") }
            ?.firstOrNull { it.exists() }
            ?: error("Windows 10/11 SDK makeappx.exe not found under $kitsRoot")

        val appImageDir = layout.buildDirectory.dir("compose/binaries/main/app/PICKY-Planner").get().asFile
        if (!appImageDir.exists()) error("Missing app image at $appImageDir")

        val stagingDir = layout.buildDirectory.dir("msix-staging").get().asFile
        stagingDir.deleteRecursively()
        stagingDir.mkdirs()

        // Copy full distributable image into staging/app
        appImageDir.copyRecursively(File(stagingDir, "app"), overwrite = true)

        // Generate required Microsoft Store visual asset PNGs from picky_icon.png
        val assetsDir = File(stagingDir, "Assets").apply { mkdirs() }
        val srcIcon = project.file("src/main/resources/picky_icon.png")
        val baseImg = ImageIO.read(srcIcon)

        fun writeTile(fileName: String, w: Int, h: Int, bgHex: Int? = null) {
            val canvas = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
            val g = canvas.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            if (bgHex != null) {
                g.color = AwtColor(bgHex)
                g.fillRect(0, 0, w, h)
            }
            val pad = (minOf(w, h) * 0.08).toInt()
            val iconSize = minOf(w, h) - pad * 2
            val x = (w - iconSize) / 2
            val y = (h - iconSize) / 2
            g.drawImage(baseImg, x, y, iconSize, iconSize, null)
            g.dispose()
            ImageIO.write(canvas, "png", File(assetsDir, fileName))
        }

        writeTile("StoreLogo.png", 50, 50)
        writeTile("Square44x44Logo.png", 44, 44)
        writeTile("Square150x150Logo.png", 150, 150)
        writeTile("Wide310x150Logo.png", 310, 150, bgHex = 0x7A9E7E)

        val manifestXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <Package
                xmlns="http://schemas.microsoft.com/appx/manifest/foundation/windows10"
                xmlns:uap="http://schemas.microsoft.com/appx/manifest/uap/windows10"
                xmlns:rescap="http://schemas.microsoft.com/appx/manifest/foundation/windows10/restrictedcapabilities"
                IgnorableNamespaces="uap rescap">
              <Identity
                  Name="$identityName"
                  Publisher="$publisher"
                  Version="$msixVersion"
                  ProcessorArchitecture="x64" />
              <Properties>
                <DisplayName>P.I.C.K.Y. Planner</DisplayName>
                <PublisherDisplayName>$publisherDisplay</PublisherDisplayName>
                <Logo>Assets\StoreLogo.png</Logo>
              </Properties>
              <Dependencies>
                <TargetDeviceFamily Name="Windows.Desktop" MinVersion="10.0.19041.0" MaxVersionTested="10.0.26100.0" />
              </Dependencies>
              <Resources>
                <Resource Language="en-us" />
              </Resources>
              <Applications>
                <Application
                    Id="PICKYPlanner"
                    Executable="app\PICKY-Planner.exe"
                    EntryPoint="Windows.FullTrustApplication">
                  <uap:VisualElements
                      DisplayName="P.I.C.K.Y. Planner"
                      Description="Personalize It. Change It. Keep it You. — 100% Offline All-in-One Digital Planner"
                      BackgroundColor="#7A9E7E"
                      Square150x150Logo="Assets\Square150x150Logo.png"
                      Square44x44Logo="Assets\Square44x44Logo.png">
                    <uap:DefaultTile Wide310x150Logo="Assets\Wide310x150Logo.png" />
                  </uap:VisualElements>
                </Application>
              </Applications>
              <Capabilities>
                <rescap:Capability Name="runFullTrust" />
              </Capabilities>
            </Package>
        """.trimIndent()

        File(stagingDir, "AppxManifest.xml").writeText(manifestXml, Charsets.UTF_8)

        val distDir = layout.buildDirectory.dir("distributions").get().asFile.apply { mkdirs() }
        val msixOut = File(distDir, "PICKY-Planner-$pickyVersion.msix")
        if (msixOut.exists()) msixOut.delete()

        val proc = ProcessBuilder(
            makeAppx.absolutePath, "pack", "/o",
            "/d", stagingDir.absolutePath,
            "/p", msixOut.absolutePath
        ).redirectErrorStream(true).start()
        proc.outputStream.close()
        val output = proc.inputStream.bufferedReader().readText()
        val exit = proc.waitFor()
        if (exit != 0) error("makeappx.exe failed with exit code $exit:\n$output")
        println("Created Store-ready MSIX: ${msixOut.absolutePath}")
    }
}
