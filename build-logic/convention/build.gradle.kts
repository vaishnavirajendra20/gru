plugins {
    `kotlin-dsl`
}

group = "com.gru.app.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.android.gradlePlugin)
    implementation(libs.kotlin.gradlePlugin)
    implementation(libs.compose.gradlePlugin)
    implementation(libs.ksp.gradlePlugin)
    implementation(libs.hilt.gradlePlugin)
    implementation(libs.detekt.gradlePlugin)
    implementation(libs.ktlint.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "gru.android.application"
            implementationClass = "com.gru.app.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "gru.android.library"
            implementationClass = "com.gru.app.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("jvmLibrary") {
            id = "gru.jvm.library"
            implementationClass = "com.gru.app.buildlogic.JvmLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "gru.android.compose"
            implementationClass = "com.gru.app.buildlogic.AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "gru.android.hilt"
            implementationClass = "com.gru.app.buildlogic.AndroidHiltConventionPlugin"
        }
    }
}
