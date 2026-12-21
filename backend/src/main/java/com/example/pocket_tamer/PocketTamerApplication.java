package com.example.pocket_tamer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Application entry point.
 *
 * <p>{@link EnableCaching} is what makes the {@code spring.cache.*} settings
 * in {@code application.properties} mean anything: without it the Caffeine
 * spec there (500 entries, 24h TTL) sits unused and {@code @Cacheable} is a
 * no-op (GLOSSARY.md → Cache, issue #35).
 */
@SpringBootApplication
@EnableCaching
public class PocketTamerApplication {

	public static void main(String[] args) {
		SpringApplication.run(PocketTamerApplication.class, args);
	}

}
