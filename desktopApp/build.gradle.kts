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
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
}

val neuroVersion = "1.0.4"

compose.desktop {
    application {
        mainClass = "com.neuroos.desktop.MainKt"

        // Android Studio's bundled JBR omits jpackage.exe; auto-select a full JDK that includes jpackage.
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
            packageName = "NeuroOS"
            packageVersion = neuroVersion
            description = "NeuroOS - Adaptive Focus Operating System (Offline-First)"
            vendor = "Different Thinking Apps"
            copyright = "© 2026 Charity's 411 World / Different Thinking Apps"

            // Bundles MIT Piper offline neural voice engine + Public Domain Kristin/John voices into app/resources/
            val voiceBundleDir = rootProject.layout.projectDirectory.dir("tools/voice_bundle")
            if (voiceBundleDir.asFile.exists()) {
                appResourcesRootDir.set(voiceBundleDir)
            }

            modules("java.desktop", "java.prefs", "java.logging", "jdk.crypto.ec")

            windows {
                menuGroup = "NeuroOS"
                shortcut = true
                perUserInstall = true
                dirChooser = true
                upgradeUuid = "7c6411c5-7f3a-4b18-9d2e-6a8f4c10e104"
                iconFile.set(project.file("src/main/resources/neuroos.ico"))
            }
        }
    }
}

tasks.register<Zip>("packageWindowsZip") {
    group = "compose desktop"
    description = "Creates a single portable Windows .zip download containing NeuroOS.exe, bundled JRE, and offline neural voices."
    dependsOn("createDistributable")
    from(layout.buildDirectory.dir("compose/binaries/main/app"))
    include("NeuroOS/**")
    archiveFileName.set("NeuroOS-$neuroVersion-Windows-Portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

tasks.register("packageMsix") {
    group = "compose desktop"
    description = "Packages NeuroOS Desktop as a Microsoft Store-ready .msix using Windows SDK makeappx.exe."
    dependsOn("createDistributable")

    val identityName = (project.findProperty("neuroMsixIdentityName") as String?) ?: "Charitys411World.NeuroOS"
    val publisher = (project.findProperty("msixPublisher") as String?) ?: "CN=Charitys411World"
    val publisherDisplay = (project.findProperty("msixPublisherDisplayName") as String?) ?: "Charity's 411 World of Different Thinking Apps"
    val msixVersion = "$neuroVersion.0"

    doLast {
        val kitsRoot = file("C:/Program Files (x86)/Windows Kits/10/bin")
        val makeAppx = kitsRoot.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedByDescending { it.name }
            ?.map { File(it, "x64/makeappx.exe") }
            ?.firstOrNull { it.exists() }
            ?: error("Windows 10/11 SDK makeappx.exe not found under $kitsRoot")

        val appImageDir = layout.buildDirectory.dir("compose/binaries/main/app/NeuroOS").get().asFile
        if (!appImageDir.exists()) error("Missing app image at $appImageDir")

        val stagingDir = layout.buildDirectory.dir("msix-staging").get().asFile
        stagingDir.deleteRecursively()
        stagingDir.mkdirs()

        appImageDir.copyRecursively(File(stagingDir, "app"), overwrite = true)

        val assetsDir = File(stagingDir, "Assets").apply { mkdirs() }
        val srcIcon = rootProject.file("shared/src/commonMain/composeResources/drawable/neuro_logo_n_standalone.png")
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
            val pad = (minOf(w, h) * 0.10).toInt()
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
        writeTile("Wide310x150Logo.png", 310, 150, bgHex = 0x0D1321)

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
                <DisplayName>NeuroOS</DisplayName>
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
                    Id="NeuroOS"
                    Executable="app\NeuroOS.exe"
                    EntryPoint="Windows.FullTrustApplication">
                  <uap:VisualElements
                      DisplayName="NeuroOS"
                      Description="Adaptive Focus Operating System for Neurodivergent Minds — 100% Offline"
                      BackgroundColor="#0D1321"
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
        val msixOut = File(distDir, "NeuroOS-$neuroVersion.msix")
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
