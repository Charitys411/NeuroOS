plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    js(IR) {
        outputModuleName.set("neuroos")
        browser {
            commonWebpackConfig {
                outputFileName = "neuroos.js"
                sourceMaps = false
            }
        }
        binaries.executable()
    }

    sourceSets {
        jsMain.dependencies {
            implementation(project(":shared"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
        }
    }
}

tasks.register<Zip>("packageItchIoZip") {
    group = "compose web"
    description = "Packages the static HTML5 Web build into a single itch.io-ready zip with index.html at root."
    dependsOn("jsBrowserDistribution")
    from(layout.buildDirectory.dir("dist/js/productionExecutable"))
    archiveFileName.set("NeuroOS-1.0.4-itchio-Web.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}
