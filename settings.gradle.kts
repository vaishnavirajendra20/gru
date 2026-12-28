pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "gru"

// Module graph: see AI_BUILD_PLAN.md section 6. Dependency rules are enforced by :tools:arch-tests.
include(":app")
include(":benchmark")

include(
    ":core:common",
    ":core:model",
    ":core:database",
    ":core:storage",
    ":core:device",
    ":core:ai-api",
    ":core:modelmanager",
    ":core:reliability",
    ":core:ingestion",
    ":core:retrieval",
    ":core:memory",
    ":core:teaching",
    ":core:verification",
    ":core:equations",
    ":core:assessment",
    ":core:handwriting",
    ":core:diagram",
    ":core:voice",
    ":core:learning",
    ":core:safety",
    ":core:backup",
)

include(
    ":ai:litert",
    ":ai:embedding",
    ":ai:ocr",
    ":ai:speech",
    ":ai:ink",
    ":ai:math",
    ":ai:cloud",
)

include(
    ":feature:dashboard",
    ":feature:library",
    ":feature:reader",
    ":feature:notebook",
    ":feature:tutor",
    ":feature:testbook",
    ":feature:diagram",
    ":feature:voice",
    ":feature:progress",
    ":feature:settings",
)

// Screen pieces more than one feature shows; depends on core only.
include(":ui:common")

include(":tools:arch-tests")
include(":tools:eval")
