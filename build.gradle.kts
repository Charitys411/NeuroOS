plugins {
    id("com.android.application") version "9.3.2" apply false
    id("com.android.kotlin.multiplatform.library") version "9.3.2" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.3.21" apply false
    id("org.jetbrains.kotlin.jvm") version "2.3.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
    id("org.jetbrains.compose") version "1.12.0" apply false
}

allprojects {
    // Redirect local Windows build outputs outside of OneDrive to avoid file locking issues;
    // on CI (GitHub Actions) or other machines, use each subproject's standard build/ directory.
    val isCi = System.getenv("CI").equals("true", ignoreCase = true)
    val localExternalRoot = file("C:/Users/grice/gradle-builds/NeuroOS")
    if (!isCi && localExternalRoot.parentFile?.exists() == true) {
        layout.buildDirectory.set(file("C:/Users/grice/gradle-builds/NeuroOS/${project.name}"))
    }
}
