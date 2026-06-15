package com.eldib;

import org.springframework.boot.test.context.SpringBootTest;

/**
 * Marker class that tells JUnit to boot the full Spring context
 * for integration-style tests. This ensures SchemaRegistry loads
 * and validates the copybook before any test runs.
 */
@SpringBootTest
class EldibTestApplication {
}