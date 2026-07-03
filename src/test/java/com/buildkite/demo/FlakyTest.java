package com.buildkite.demo;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Opt-in flaky test for the stretch lab. Only runs when RUN_FLAKY_LAB=true, and
 * passes ~70% of the time so a handful of runs build the mixed pass/fail history
 * Test Engine needs to flag a test as flaky.
 */
@EnabledIfEnvironmentVariable(named = "RUN_FLAKY_LAB", matches = "true")
class FlakyTest {

    @Test
    void sometimesPassesSometimesFails() {
        assertTrue(ThreadLocalRandom.current().nextDouble() > 0.3,
            "flaky: failed this run on purpose");
    }
}
