package com.eldib;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Application entry point.
 * @SpringBootApplication bootstraps the entire Spring context,
 * which triggers SchemaRegistry.load() before anything else runs.
 */
@SpringBootApplication
public class EldibApplication {
    public static void main(String[] args) {
        SpringApplication.run(EldibApplication.class, args);
    }
}