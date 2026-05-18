plugins {
    `kotlin-dsl`
    `maven-publish`
}

group = "me.gabryon"
version = "0.1.0-SNAPSHOT"

repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation(kotlin("gradle-plugin", version = "2.4.255-SNAPSHOT"))
}

kotlin {
    compilerOptions {
        freeCompilerArgs.set(listOf("-Xcontext-parameters"))
    }
}
