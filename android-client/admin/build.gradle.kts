plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose") }

// The Administrateur's unit tests verify its issued codes with the Client's
// own verification logic: the Client's LicensePolicy.kt (pure Kotlin +
// java.security, no Android) is copied into a generated unit-test source
// dir at build time, so the tests always run against the CURRENT Client
// source — never a stale hand copy. The production code of this module
// never depends on the Client module.
abstract class CopyClientPolicyTask : DefaultTask() {
    @get:org.gradle.api.tasks.InputFile
    abstract val input: org.gradle.api.file.RegularFileProperty

    @get:org.gradle.api.tasks.OutputDirectory
    abstract val outputDir: org.gradle.api.file.DirectoryProperty

    @org.gradle.api.tasks.TaskAction
    fun copy() {
        val out = outputDir.get().asFile.resolve("cm/multicommerce/client/LicensePolicy.kt")
        out.parentFile.mkdirs()
        input.get().asFile.copyTo(out, overwrite = true)
    }
}

val copyClientPolicyForTest = tasks.register<CopyClientPolicyTask>("copyClientPolicyForTest") {
    input.set(layout.projectDirectory.file("../app/src/main/java/cm/multicommerce/client/LicensePolicy.kt"))
    outputDir.set(layout.buildDirectory.dir("generated/clientPolicyTest"))
}

android {
    namespace = "cm.multicommerce.admin"
    compileSdk = 36
    defaultConfig {
        applicationId = "cm.multicommerce.admin"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0-T10"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildTypes { release { isMinifyEnabled = false } }
}

androidComponents {
    onVariants { variant ->
        (variant as? com.android.build.api.variant.HasUnitTest)?.unitTest?.sources?.java
            ?.addGeneratedSourceDirectory(copyClientPolicyForTest) { task -> task.outputDir }
    }
}

dependencies {
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.2")
    implementation(platform("androidx.compose:compose-bom:2025.08.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.08.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
