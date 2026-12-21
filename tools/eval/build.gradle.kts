plugins {
    id("localtutor.jvm.library")
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}

// ./gradlew :tools:eval:eval -PevalArgs="--dataset seed-retrieval/v1 --component bm25-baseline"
tasks.register<JavaExec>("eval") {
    group = "verification"
    description = "Runs a versioned dataset against a component and compares with the accepted baseline."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.example.localtutor.eval.MainKt")
    workingDir = rootProject.projectDir
    args((project.findProperty("evalArgs") as String? ?: "").split(" ").filter { it.isNotBlank() })
}
