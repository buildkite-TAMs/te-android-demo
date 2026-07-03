// A minimal JVM (Java) library with JUnit 5 tests.
//
// This stands in for the Android/Gradle *unit* test path: on a real Android
// project the `testDebugUnitTest` task (JVM unit tests) writes JUnit XML to
// build/test-results/testDebugUnitTest/. Here the plain `test` task writes it to
// build/test-results/test/. The upload mechanics — curl the XML to Test Engine —
// are identical either way, and don't need an Android SDK or emulator.
plugins {
    `java-library`
}

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // Emit JUnit XML (Gradle does this by default under build/test-results/test/).
    // Don't fail the Gradle build on a failing test, so the flaky-lab run still
    // reaches the upload step. CI surfaces failures via Test Engine + the report.
    ignoreFailures = true
    testLogging {
        events("passed", "skipped", "failed")
    }
}
