plugins {
    `kotlin-dsl`
}

group = "com.example.localtutor.buildlogic"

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
            id = "localtutor.android.application"
            implementationClass = "com.example.localtutor.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "localtutor.android.library"
            implementationClass = "com.example.localtutor.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("jvmLibrary") {
            id = "localtutor.jvm.library"
            implementationClass = "com.example.localtutor.buildlogic.JvmLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "localtutor.android.compose"
            implementationClass = "com.example.localtutor.buildlogic.AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "localtutor.android.hilt"
            implementationClass = "com.example.localtutor.buildlogic.AndroidHiltConventionPlugin"
        }
    }
}
