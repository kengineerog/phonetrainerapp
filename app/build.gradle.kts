import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
}

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) FileInputStream(f).use { load(it) }
}

android {
    namespace = "com.iqmax.ima"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.iqmax.ima"
        minSdk = 29
        targetSdk = 36
        versionCode = 131
        versionName = "1.49.45"
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    signingConfigs {
        create("release") {
            if (keystoreProps.getProperty("storePassword") != null) {
                storeFile = rootProject.file("keystore/ima-release.jks")
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// v1.35.0: the Rust core (appcore/) is built for the host so the host JVM unit tests
// (SystemChecksTest) run against the same Rust code through JNI. On Android the library is
// loaded from the APK; its two ABI libraries are prebuilt into
// app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so (build steps in README.md).
val buildCoreHost = tasks.register<Exec>("buildCoreHost") {
    group = "build"
    description = "Builds the Rust core library (ima_core) for the host JVM unit tests."
    workingDir = rootProject.file("appcore")
    // --locked keeps Cargo.lock exact; no --offline so a fresh clone can fetch the crates once
    // (with a populated cargo cache the build needs no network).
    commandLine("cargo", "build", "--release", "--locked", "--lib")
}
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    dependsOn(buildCoreHost)
    systemProperty("ima.core.dir", rootProject.file("appcore/target/release").absolutePath)
    // JDK 24+ prints a warning when a library is loaded without native access; older JDKs do
    // not know this option. No Java toolchain is configured, so the test JVM is the Gradle JVM
    // and its version decides.
    val javaMajor = System.getProperty("java.version").substringBefore('.').substringBefore('-').toIntOrNull() ?: 0
    if (javaMajor >= 24) jvmArgs("--enable-native-access=ALL-UNNAMED")
}
