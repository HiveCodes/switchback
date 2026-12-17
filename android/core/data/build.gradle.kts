plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.switchback.core.data"
    // The bundled dataset lives at the repo root so the iOS app and tools share it.
    sourceSets["main"].assets.directories.add(rootProject.file("../data/bundle").path)
}

dependencies {
    api(project(":core:model"))
    api(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    // Reference implementation, used only to check our S2 cell ids against.
    testImplementation(libs.s2.geometry)
}
