plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)

    detektPlugins(libs.detekt.compose)
}

kotlin {
    jvmToolchain(21)
}