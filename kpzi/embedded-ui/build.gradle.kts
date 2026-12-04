import org.gradle.api.tasks.bundling.Zip

plugins {
  id("com.android.library")
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

val appProject = evaluationDependsOn(":app")

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }
  defaultConfig {
    minSdk = 28
    buildConfigField("String", "VERSION_NAME", "\"1.0.57\"")
    buildConfigField("int", "VERSION_CODE", "58")
    manifestPlaceholders["applicationId"] = "com.aistudio.kpzimodmanager.svkpmz"
  }
  sourceSets.named("main") {
    kotlin.srcDir(appProject.file("src/main/java"))
    res.srcDir(appProject.file("src/main/res"))
    res.srcDir(appProject.layout.buildDirectory.dir("generated/res/processReleaseGoogleServices").get().asFile)
    assets.srcDir(appProject.file("src/main/assets"))
    manifest.srcFile(appProject.file("src/main/AndroidManifest.xml"))
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    buildConfig = true
    compose = true
  }
}

dependencies {
  for (configuration in listOf("implementation", "ksp")) {
    appProject.configurations.getByName(configuration).dependencies.forEach { dependency ->
      add(configuration, dependency.copy())
    }
  }
}

tasks.named("preBuild") {
  dependsOn(appProject.tasks.named("processReleaseGoogleServices"))
}

tasks.register<Zip>("packageSmapiUi") {
  dependsOn("bundleReleaseAar")
  from(layout.buildDirectory.file("outputs/aar/embedded-ui-release.aar"))
  from(configurations.named("releaseRuntimeClasspath"))
  archiveFileName = "kpzi-ui.zip"
  destinationDirectory = layout.buildDirectory.dir("outputs/smapi")
}
