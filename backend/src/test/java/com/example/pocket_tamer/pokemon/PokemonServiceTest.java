package com.example.pocket_tamer.pokemon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.pocket_tamer.pokemon.client.InvalidPokemonResponseException;
import com.example.pocket_tamer.pokemon.client.PokemonResponseMapper;
import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Service-layer test for {@link PokemonService}: no Spring context, only the
 * service, a plain {@link RestClient} and a mocked PokéAPI transport. Slower
 * end-to-end coverage lives in {@code PokemonControllerTest}; this one pins
 * the service's own contract — which URL it asks for, and what it hands back.
 */
class PokemonServiceTest {

    private static final String BASE_URL = "https://pokeapi.test/api/v2/";

    private MockRestServiceServer pokeApiServer;
    private PokemonService pokemonService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        pokeApiServer = MockRestServiceServer.bindTo(builder).build();
        pokemonService = new PokemonService(builder.build(), new PokemonResponseMapper());
    }

    @Test
    void returnsTheMappedDtoForTheSpeciesItFetched() throws IOException {
        pokeApiServer.expect(requestTo(BASE_URL + "pokemon/pikachu"))
                .andRespond(withSuccess(readFixture("/pokemon/pikachu.json"), MediaType.APPLICATION_JSON));

        PokemonDTO dto = pokemonService.getPokemon("pikachu");

        assertThat(dto.id()).isEqualTo(25);
        assertThat(dto.name()).isEqualTo("pikachu");
        assertThat(dto.types()).containsExactly("electric");
        assertThat(dto.spriteUrl())
                .isEqualTo("https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/25.png");
        pokeApiServer.verify();
    }

    @Test
    void passesTheNameOrIdThroughToPokeApiUnchanged() throws IOException {
        pokeApiServer.expect(requestTo(BASE_URL + "pokemon/25"))
                .andRespond(withSuccess(readFixture("/pokemon/pikachu.json"), MediaType.APPLICATION_JSON));

        pokemonService.getPokemon("25");

        pokeApiServer.verify();
    }

    @Test
    void refusesAnUnusablePokeApiResponse() {
        pokeApiServer.expect(requestTo(BASE_URL + "pokemon/pikachu"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> pokemonService.getPokemon("pikachu"))
                .isInstanceOf(InvalidPokemonResponseException.class);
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
