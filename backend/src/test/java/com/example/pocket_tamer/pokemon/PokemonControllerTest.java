package com.example.pocket_tamer.pokemon;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;

/**
 * Hits {@code GET /api/pokemon/{nameOrId}} through the whole path — controller,
 * service, PokeAPI client and mapper — with only the outbound HTTP call to
 * PokéAPI mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PokemonControllerTest {

    private static final String PIKACHU_JSON = """
            {
              "id": 25,
              "name": "pikachu",
              "types": [
                {"slot": 1, "type": {"name": "electric", "url": "https://pokeapi.co/api/v2/type/13/"}}
              ],
              "sprites": {
                "front_default": "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/25.png",
                "other": {
                  "official-artwork": {
                    "front_default": "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/25.png"
                  }
                }
              }
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MockRestServiceServer pokeApiServer;

    @Value("${pokeapi.base-url}")
    private String baseUrl;

    @BeforeEach
    void resetPokeApiServer() {
        pokeApiServer.reset();
    }

    @Test
    void getPokemonByNameReturnsItsDto() throws Exception {
        pokeApiServer.expect(requestTo(baseUrl + "pokemon/pikachu"))
                .andRespond(withSuccess(PIKACHU_JSON, MediaType.APPLICATION_JSON));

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
                .andRespond(withSuccess(PIKACHU_JSON, MediaType.APPLICATION_JSON));

        mockMvc.perform(get("/api/pokemon/25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(25))
                .andExpect(jsonPath("$.name").value("pikachu"));

        pokeApiServer.verify();
    }

    /**
     * The application's {@code RestClient} bean is built when the context starts,
     * so it can't be mocked after the fact. This configuration builds a second
     * client — the one {@code PokemonService} injects, because it is {@code @Primary}
     * — on top of a builder already bound to a {@link MockRestServiceServer}.
     * {@code @DependsOn} orders bean creation: the binding has to happen before
     * the client is built.
     */
    @TestConfiguration
    static class MockedPokeApi {

        @Bean
        MockRestServiceServer pokeApiServer(RestClient.Builder builder) {
            return MockRestServiceServer.bindTo(builder).build();
        }

        @Bean
        @Primary
        @DependsOn("pokeApiServer")
        RestClient mockedPokeApiRestClient(RestClient.Builder builder) {
            return builder.build();
        }
    }
}
