package com.example.pocket_tamer.pokemon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import com.example.pocket_tamer.support.MockedPokeApiConfiguration;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;

/**
 * The cache GLOSSARY.md → Cache promises: the first call fills it, the second
 * one is served without a second trip to PokéAPI — whose fair-use policy is
 * the whole reason the cache exists.
 *
 * <p>Runs in the real application context, so it also proves the two halves of
 * #35 are actually wired: {@code @EnableCaching} is on, and the Caffeine spec
 * in {@code application.properties} is what got configured. Only the outbound
 * call to PokéAPI is mocked, and it is <em>counted</em> — a cache that does
 * nothing fails this test with a counter of 2, not with a green run.
 */
@SpringBootTest
@Import(MockedPokeApiConfiguration.class)
class PokemonServiceCachingTest {

    @Autowired
    private PokemonService pokemonService;

    @Autowired
    private MockRestServiceServer pokeApiServer;

    @Autowired
    private CacheManager cacheManager;

    @Value("${pokeapi.base-url}")
    private String baseUrl;

    /**
     * The cache lives in the context, which the framework reuses across test
     * classes — every test here has to start from an empty one.
     */
    @BeforeEach
    void startFromAnEmptyCache() {
        pokeApiServer.reset();
        cacheManager.getCache("pokemon").clear();
    }

    /**
     * The acceptance for #35: asking twice for the same name must produce one
     * upstream request, not two. The counter is a matcher that says yes to
     * every request and records it, so a cache miss shows up as
     * {@code 2 == 1} instead of failing somewhere less obvious.
     */
    @Test
    void secondCallForTheSameNameDoesNotHitPokeApi() throws IOException {
        AtomicInteger upstreamCalls = new AtomicInteger();
        pokeApiServer.expect(ExpectedCount.manyTimes(), request -> upstreamCalls.incrementAndGet())
                .andRespond(withSuccess(readFixture("/pokemon/pikachu.json"), MediaType.APPLICATION_JSON));

        PokemonDTO first = pokemonService.getPokemon("pikachu");
        PokemonDTO second = pokemonService.getPokemon("pikachu");

        assertThat(second).isEqualTo(first);
        assertThat(upstreamCalls.get())
                .as("upstream calls for two lookups of the same name")
                .isEqualTo(1);
    }

    /**
     * GLOSSARY.md → Cache: the key is the name or id <em>exactly as passed</em>
     * — {@code "pikachu"} and {@code "Pikachu"} are different keys and neither
     * is normalized. Both expectations are declared, so a normalization that
     * quietly merged them would leave one unsatisfied and fail the verify.
     */
    @Test
    void keysAreNotNormalizedSoDifferentSpellingsAreCachedApart() throws IOException {
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/pikachu"))
                .andRespond(withSuccess(readFixture("/pokemon/pikachu.json"), MediaType.APPLICATION_JSON));
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/Pikachu"))
                .andRespond(withSuccess(readFixture("/pokemon/pikachu.json"), MediaType.APPLICATION_JSON));

        pokemonService.getPokemon("pikachu");
        pokemonService.getPokemon("Pikachu");

        pokeApiServer.verify();
    }

    /** The saved PokéAPI payload {@code PokemonResponseMapperTest} asserts against. */
    private String readFixture(String resourcePath) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            assertThat(in).as("fixture %s on classpath", resourcePath).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
