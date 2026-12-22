package com.example.pocket_tamer.pokemon;

import static com.example.pocket_tamer.support.TestFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import com.example.pocket_tamer.support.MockedPokeApiConfiguration;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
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
 * #35 are actually wired: {@code @EnableCaching} is on (without it there is no
 * {@link CacheManager} bean to inject at all) and the Caffeine spec in
 * {@code application.properties} is the one applied to the cache. Only the
 * outbound call to PokéAPI is mocked, and it is <em>counted</em> — a cache
 * that does nothing fails this test with a counter of 2, not with a green run.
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
    void resetMockAndClearCache() {
        pokeApiServer.reset();
        cacheManager.getCache(PokemonService.CACHE_NAME).clear();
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

    /**
     * The spec in {@code application.properties} (500 entries, 24h TTL) is the
     * second half of #35's goal — it is what makes the cache bounded instead
     * of growing forever, so it is read back off the cache itself rather than
     * off the property file it came from.
     */
    @Test
    void caffeineSpecFromApplicationPropertiesIsApplied() {
        CaffeineCache cache = (CaffeineCache) cacheManager.getCache(PokemonService.CACHE_NAME);
        var policy = cache.getNativeCache().policy();

        assertThat(policy.eviction()).isPresent();
        assertThat(policy.eviction().orElseThrow().getMaximum()).isEqualTo(500);
        assertThat(policy.expireAfterWrite()).isPresent();
    }
}
