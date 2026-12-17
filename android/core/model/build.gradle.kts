plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android { namespace = "app.switchback.core.model" }

dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
