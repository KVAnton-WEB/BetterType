// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Shared setup for the vendored LanguageTool modules (lt/*), mirroring LT's Maven build.
subprojects {
    plugins.withId("java-library") {
        // Guava's JRE flavor uses VarHandle in AbstractFutureState, which ART rejects with VerifyError on Android 12.
        // The Android flavor has no VarHandle; LT's few Guava Suppliers uses are patched to java.util.function.Supplier.
        configurations.matching { it.isCanBeResolved }.configureEach {
            attributes {
                attribute(
                    org.gradle.api.attributes.java.TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(org.gradle.api.attributes.java.TargetJvmEnvironment.ANDROID),
                )
            }
        }
        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            // Target Java 17 with whatever JDK runs Gradle (no toolchain lookup/provisioning,
            // which fails on F-Droid's build server).
            options.release = 17
        }
        tasks.withType<Test>().configureEach {
            useJUnit()
            maxHeapSize = "3372m"
            include("**/Test*.class", "**/*Test.class", "**/*Tests.class", "**/*TestCase.class")
            exclude("**/*ConcurrencyTest.class", "**/Abstract*.class")
            // JNA (desktop Hunspell) extracts its native helper; keep that inside the build dir.
            systemProperty("jna.tmpdir", temporaryDir.absolutePath)
        }
    }
}
