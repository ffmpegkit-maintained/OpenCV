plugins {
    id("com.android.library")
    id("com.vanniktech.maven.publish")
}

// Free tier: repackages the OpenCV 5.0 + SELECTED contrib build output (core +
// face, tracking, aruco, text) into `opencv-contrib-android`, published to Maven
// Central + JitPack. The build script writes:
//   - Java wrappers → library/src/main/java/   (org.opencv.*)
//   - native libs   → library/src/main/jniLibs/arm64-v8a/*.so

android {
    namespace = "org.opencv"
    compileSdk = 35
    ndkVersion = "27.2.12479018" // NDK r27c

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("proguard-rules.pro")
        ndk { abiFilters += "arm64-v8a" }   // Free = arm64-v8a only
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    packaging {
        jniLibs { useLegacyPackaging = false }  // keep .so 16 KB aligned
    }

    // OpenCV's org.opencv.android camera classes reference org.opencv.BuildConfig.
    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

mavenPublishing {
    coordinates("dev.ffmpegkit-maintained", "opencv-contrib-android", providers.gradleProperty("VERSION").get())

    // Sign only when a GPG key is present (Maven Central); JitPack/local skip it.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) {
        signAllPublications()
    }
    publishToMavenCentral(automaticRelease = true)

    pom {
        name = "opencv-contrib-android"
        description = "OpenCV for Android with contrib modules — OpenCV 5.0 + face, tracking, aruco and text-recognition modules prebuilt, the contrib the official AAR doesn't ship. arm64-v8a. Full contrib in the Pro build. jokobee.com"
        inceptionYear = "2026"
        url = "https://github.com/ffmpegkit-maintained/OpenCV"
        licenses {
            license {
                name = "Apache License 2.0"
                url = "https://github.com/ffmpegkit-maintained/OpenCV/blob/main/LICENSE"
                distribution = "repo"
            }
        }
        developers {
            developer {
                id = "jokobee"; name = "Jokobee"; url = "https://www.jokobee.com"
                email = "contact@jokobee.com"; organization = "Jokobee"; organizationUrl = "https://www.jokobee.com"
            }
        }
        scm {
            url = "https://github.com/ffmpegkit-maintained/OpenCV"
            connection = "scm:git:git://github.com/ffmpegkit-maintained/OpenCV.git"
            developerConnection = "scm:git:ssh://git@github.com/ffmpegkit-maintained/OpenCV.git"
            // ⚠️ The tag is not derived from the version: this repository's tag
            // conventions have changed, and a wrong tag looks like an answer. Pass it
            // explicitly when publishing: -Ppublish.tag=<tag>
            project.findProperty("publish.tag")?.let { tag = it.toString() }
        }
    }
}

// --- THIRD-PARTY-NOTICES: bundled automatically into the AAR's assets ---
tasks.register<Copy>("copyThirdPartyNotices") {
    from(rootProject.file("THIRD-PARTY-NOTICES.txt"))
    into(layout.projectDirectory.dir("src/main/assets"))
}
tasks.named("preBuild") { dependsOn("copyThirdPartyNotices") }

// ⚠️ The check CANNOT live inside copyThirdPartyNotices.
//
// Measured 2026-12-01: a doFirst placed in there never runs when the file is missing
// -- a Copy with no source is skipped by Gradle (NO-SOURCE), so the guard stayed green
// in precisely the case it was meant to refuse. That is the defect it was aimed at,
// reproduced inside the guard itself.
//
// A separate task, which the copy depends on: a dependency always runs.
val verifyThirdPartyNotices by tasks.registering {
    description = "Refuses an AAR that has no third-party notices"
    val notices = rootProject.file("THIRD-PARTY-NOTICES.txt")
    outputs.upToDateWhen { false }
    doLast {
        if (!notices.exists() || notices.length() < 200) {
            throw GradleException(
                "THIRD-PARTY-NOTICES.txt missing or too short (" +
                    (if (notices.exists()) notices.length().toString() + " bytes" else "missing") +
                    "): an AAR must not ship without its third-party notices"
            )
        }
    }
}

tasks.named("copyThirdPartyNotices") { dependsOn(verifyThirdPartyNotices) }
