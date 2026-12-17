package com.example.pocket_tamer.config;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configuration for the single PokéAPI {@link RestClient} — the only door
 * through which the app talks to https://pokeapi.co/api/v2/.
 */
@Configuration
public class PokeApiRestClientConfig {

    /**
     * Without these a hung PokéAPI hangs the request forever, and the 503
     * from {@link com.example.pocket_tamer.web.PokeApiErrorAdvice} can never
     * happen (issue #34).
     */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    /**
     * Builder for the one PokéAPI client: base URL plus the timeouts that
     * make a hung PokéAPI fail as an exception (#34) instead of hanging the
     * caller forever.
     */
    @Bean
    public RestClient.Builder pokeApiRestClientBuilder(
            @Value("${pokeapi.base-url}") String baseUrl) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory);
    }

    @Bean
    public RestClient pokeApiRestClient(RestClient.Builder builder) {
        return builder.build();
    }
}
