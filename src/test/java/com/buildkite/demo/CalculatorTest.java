package com.buildkite.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A normal JUnit 5 suite — the same shape an Android JVM unit-test suite has. */
class CalculatorTest {

    private final Calculator calc = new Calculator();

    @Test
    void adds() {
        assertEquals(4, calc.add(2, 2));
    }

    @Test
    void subtracts() {
        assertEquals(1, calc.subtract(3, 2));
    }

    @Test
    void multiplies() {
        assertEquals(6, calc.multiply(2, 3));
    }

    @Test
    void addsNegatives() {
        assertEquals(-5, calc.add(-2, -3));
    }
}
