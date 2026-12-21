package com.example.pocket_tamer.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Swaps the application's outbound PokéAPI client for one built on a
 * {@link MockRestServiceServer}-bound builder, so a {@code @SpringBootTest}
 * can answer — and count — every upstream call itself.
 *
 * <p>The application's client bean is built when the context starts, so it
 * can't be mocked after the fact: this builds a second client — the one
 * {@code PokemonService} injects, because it is {@code @Primary} — on top of
 * a builder already bound to the mock server. {@code @DependsOn} orders bean
 * creation: the binding has to happen before the client is built (issue #33,
 * Q4 — deleting the annotation fails <em>away</em> from the mock, against the
 * real PokéAPI).
 */
@TestConfiguration
public class MockedPokeApiConfiguration {

    @Bean
    public MockRestServiceServer pokeApiServer(RestClient.Builder builder) {
        return MockRestServiceServer.bindTo(builder).build();
    }

    @Bean
    @Primary
    @DependsOn("pokeApiServer")
    public RestClient mockedPokeApiRestClient(RestClient.Builder builder) {
        return builder.build();
    }
}
