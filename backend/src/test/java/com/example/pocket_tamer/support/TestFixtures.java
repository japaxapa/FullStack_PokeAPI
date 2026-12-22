package com.example.pocket_tamer.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Reads the saved API payloads the tests assert against — one copy of the
 * classpath read, so every test loads a fixture the same way and a missing
 * one fails with the same message everywhere.
 */
public final class TestFixtures {

    private TestFixtures() {
    }

    /**
     * The payload at {@code resourcePath} on the test classpath, as UTF-8.
     *
     * @throws IOException if the fixture cannot be read
     * @throws AssertionError if the fixture is not on the classpath
     */
    public static String readFixture(String resourcePath) throws IOException {
        try (InputStream in = TestFixtures.class.getResourceAsStream(resourcePath)) {
            assertThat(in).as("fixture %s on classpath", resourcePath).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
