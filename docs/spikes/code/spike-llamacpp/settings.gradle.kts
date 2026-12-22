// THROWAWAY spike code (Part 1.5, T1.5.2). Not part of the product build.
// Assembled by assemble.ps1 into C:\gru-src\llama-poc (outside the repo) because it builds the MIT-licensed
// llama.cpp example library from the separately downloaded llama.cpp source.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "spike-llamacpp"
include(":lib")
