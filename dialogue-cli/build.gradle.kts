plugins {
  alias(libs.plugins.kotlin.jvm)
  application
}

java {
  sourceCompatibility = JavaVersion.VERSION_11
  targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
  }
}

application {
  mainClass.set("com.falaup.dialogue.cli.DialogueCliMainKt")
}

dependencies {
  implementation(project(":dialogue-core"))
  testImplementation(libs.junit)
}

tasks.named<JavaExec>("run") {
  workingDir = rootProject.projectDir
  standardInput = System.`in`
}
