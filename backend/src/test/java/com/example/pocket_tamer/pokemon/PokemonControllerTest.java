package com.example.pocket_tamer.pokemon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.pocket_tamer.support.MockedPokeApiConfiguration;
import java.io.IOException;
import java.io.InputStream;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Hits {@code GET /api/pokemon/{nameOrId}} through the whole path — controller,
 * service, PokeAPI client and mapper — with only the outbound HTTP call to
 * PokéAPI mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MockedPokeApiConfiguration.class)
class PokemonControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MockRestServiceServer pokeApiServer;

    @Autowired
    private CacheManager cacheManager;

    @Value("${pokeapi.base-url}")
    private String baseUrl;

    /**
     * The service caches by name or id (#35), so without this a test that runs
     * after another one asking for the same Pokémon would be served from the
     * cache, expect no upstream call, and fail for a reason that has nothing
     * to do with what it is testing.
     */
    @BeforeEach
    void resetSharedState() {
        pokeApiServer.reset();
        cacheManager.getCache("pokemon").clear();
    }

    @Test
    void getPokemonByNameReturnsItsDto() throws Exception {
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/pikachu"))
                .andRespond(withSuccess(readFixture("/pokemon/pikachu.json"), MediaType.APPLICATION_JSON));

        mockMvc.perform(get("/api/pokemon/pikachu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(25))
                .andExpect(jsonPath("$.name").value("pikachu"))
                .andExpect(jsonPath("$.types[0]").value("electric"))
                .andExpect(jsonPath("$.spriteUrl")
                        .value("https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/25.png"));

        pokeApiServer.verify();
    }

    @Test
    void getPokemonByIdReturnsItsDto() throws Exception {
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/25"))
                .andRespond(withSuccess(readFixture("/pokemon/pikachu.json"), MediaType.APPLICATION_JSON));

        mockMvc.perform(get("/api/pokemon/25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(25))
                .andExpect(jsonPath("$.name").value("pikachu"));

        pokeApiServer.verify();
    }

    /**
     * PokéAPI answers 404 for a name or id it doesn't know. That used to
     * escape as an unhandled {@code HttpClientErrorException$NotFound} and
     * come back as a 500; it has to be our 404 now (#34).
     */
    @Test
    void unknownPokemonIsA404Problem() throws Exception {
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/missingno"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/pokemon/missingno"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Pokémon not found"))
                .andExpect(jsonPath("$.detail").value("No Pokémon matches that name or id."));

        pokeApiServer.verify();
    }

    /**
     * A timeout reaches us as {@code ResourceAccessException}: the mock
     * throws the {@link SocketTimeoutException} a real timeout produces, and
     * the client wraps it — exactly what happens when PokéAPI is down. It
     * has to become our 503 with RFC 7807 problem details (#34).
     */
    @Test
    void pokeApiTimeoutIsA503Problem() throws Exception {
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/pikachu"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        mockMvc.perform(get("/api/pokemon/pikachu"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.title").value("PokéAPI unavailable"))
                .andExpect(jsonPath("$.detail")
                        .value("The Pokémon data source is unavailable or timed out. Try again later."));

        pokeApiServer.verify();
    }

    /**
     * PokéAPI up but answering 5xx is "no usable answer" just like a
     * timeout, so it becomes our 503 too instead of falling through to a
     * bare 500 (#34).
     */
    @Test
    void pokeApiServerErrorIsA503Problem() throws Exception {
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/pikachu"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        mockMvc.perform(get("/api/pokemon/pikachu"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.title").value("PokéAPI unavailable"))
                .andExpect(jsonPath("$.detail")
                        .value("The Pokémon data source is unavailable or timed out. Try again later."));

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
