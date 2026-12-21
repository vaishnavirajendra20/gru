// THROWAWAY spike code (Part 0.5, SPIKE-D). Own build, not part of the product build.
// Run from the repository root:  ./gradlew -p docs/spikes/code/spike-d run
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositories { mavenCentral() }
}
rootProject.name = "spike-d"
