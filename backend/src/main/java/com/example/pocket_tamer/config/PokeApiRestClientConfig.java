package com.example.pocket_tamer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Configuration for the single PokeAPI {@link RestClient} — the only door
 * through which the app talks to https://pokeapi.co/api/v2/.
 */
@Configuration
public class PokeApiRestClientConfig {

    @Bean
    public RestClient.Builder pokeApiRestClientBuilder(
            @Value("${pokeapi.base-url}") String baseUrl) {
        return RestClient.builder()
                .baseUrl(baseUrl);
    }

    @Bean
    public RestClient pokeApiRestClient(RestClient.Builder builder) {
        return builder.build();
    }
}
