extension {
    name = "extensions/commonnotes.mpe"
}

android {
    namespace = "io.github.gggscript.commonnotes"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        buildConfigField("String", "VERSION", "\"${rootProject.version}\"")
    }

    buildFeatures.buildConfig = true
    testOptions.unitTests.isReturnDefaultValues = true
}

dependencies {
    compileOnly(project(":extensions:commonnotes:stub"))
    testImplementation(project(":extensions:commonnotes:stub"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20251224")
}
