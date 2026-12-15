package com.example.pocket_tamer.pokemon.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;

class PokemonResponseMapperTest {

    private final PokemonResponseMapper mapper = new PokemonResponseMapper();

    @Test
    void mapsSavedPokeApiFixtureOntoDto() throws IOException {
        String json = readFixture("/pokemon/pikachu.json");

        PokemonDTO dto = mapper.toDto(json);

        assertThat(dto.id()).isEqualTo(25L);
        assertThat(dto.name()).isEqualTo("pikachu");
        assertThat(dto.types()).containsExactly("electric");
        assertThat(dto.spriteUrl())
                .isEqualTo("https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/25.png");
    }

    @Test
    void ignoresUnknownAndExtraFields() {
        String json = """
                {
                  "id": 1,
                  "name": "bulbasaur",
                  "types": [ {"slot": 1, "type": {"name": "grass", "url": "https://pokeapi.co/api/v2/type/12/"}} ],
                  "sprites": {
                    "front_default": "https://example.com/1.png",
                    "other": { "official-artwork": { "front_default": "https://example.com/artwork-1.png" } }
                  },
                  "weight": 69,
                  "base_experience": 64,
                  "bogus_field": { "nested": [1, 2, 3] }
                }
                """;

        PokemonDTO dto = mapper.toDto(json);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.name()).isEqualTo("bulbasaur");
        assertThat(dto.types()).containsExactly("grass");
        assertThat(dto.spriteUrl()).isEqualTo("https://example.com/artwork-1.png");
    }

    @Test
    void fallsBackToFrontDefaultSpriteWhenArtworkMissing() {
        String json = """
                {
                  "id": 25,
                  "name": "pikachu",
                  "types": [ {"slot": 1, "type": {"name": "electric", "url": "https://pokeapi.co/api/v2/type/13/"}} ],
                  "sprites": {
                    "front_default": "https://example.com/classic-25.png",
                    "other": {}
                  }
                }
                """;

        PokemonDTO dto = mapper.toDto(json);

        assertThat(dto.spriteUrl()).isEqualTo("https://example.com/classic-25.png");
    }

    @Test
    void failsWithNamedExceptionWhenTypesMissing() {
        String json = """
                {"id":1,"name":"x","sprites":{"front_default":"c.png"}}
                """;

        assertThatThrownBy(() -> mapper.toDto(json))
                .isInstanceOf(InvalidPokemonResponseException.class)
                .hasMessageContaining("'types'");
    }

    @Test
    void failsWithNamedExceptionWhenSpritesMissing() {
        String json = """
                {"id":1,"name":"x","types":[{"type":{"name":"grass"}}]}
                """;

        assertThatThrownBy(() -> mapper.toDto(json))
                .isInstanceOf(InvalidPokemonResponseException.class)
                .hasMessageContaining("'sprites'");
    }

    @Test
    void failsWithNamedExceptionWhenNameMissing() {
        String json = """
                {"id":1,"types":[{"type":{"name":"grass"}}],
                 "sprites":{"front_default":"c.png"}}
                """;

        assertThatThrownBy(() -> mapper.toDto(json))
                .isInstanceOf(InvalidPokemonResponseException.class)
                .hasMessageContaining("'name'");
    }

    @Test
    void failsWithSameExceptionWhenJsonMalformed() {
        assertThatThrownBy(() -> mapper.toDto("{not json"))
                .isInstanceOf(InvalidPokemonResponseException.class)
                .hasCauseInstanceOf(JacksonException.class);
    }

    @Test
    void failsWithNamedExceptionWhenIdMissing() {
        String json = """
                {"name":"x","types":[{"type":{"name":"grass"}}],
                 "sprites":{"front_default":"c.png"}}
                """;

        assertThatThrownBy(() -> mapper.toDto(json))
                .isInstanceOf(InvalidPokemonResponseException.class)
                .hasMessageContaining("\"id\"");
    }

    private String readFixture(String resourcePath) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            assertThat(in).as("fixture %s on classpath", resourcePath).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
