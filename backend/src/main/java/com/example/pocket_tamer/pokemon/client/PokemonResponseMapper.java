package com.example.pocket_tamer.pokemon.client;

import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Maps a raw PokéAPI {@code /pokemon} response JSON onto {@link PokemonDTO}.
 * PokéAPI's payload is huge; everything the DTO doesn't display (abilities,
 * moves, stats, ...) is ignored. Stateless, so it is a bean only so services
 * can inject it.
 */
@Component
public class PokemonResponseMapper {

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /**
     * @throws InvalidPokemonResponseException if {@code json} is malformed JSON, a value
     *                                         has the wrong type, or a required field
     *                                         ({@code id}, {@code name}, {@code types},
     *                                         {@code sprites}) is missing
     */
    public PokemonDTO toDto(String json) {
        PokeApiPokemon pokemon = read(json);
        String name = requireField("name", pokemon.name());
        List<String> typeNames = requireField("types", pokemon.types()).stream()
                .map(TypeSlot::type)
                .map(TypeRef::name)
                .toList();
        String spriteUrl = spriteUrl(requireField("sprites", pokemon.sprites()));
        return new PokemonDTO(pokemon.id(), name, typeNames, spriteUrl);
    }

    private static <T> T requireField(String field, T value) {
        if (value == null) {
            throw new InvalidPokemonResponseException(
                    "PokéAPI response missing required field '" + field + "'");
        }
        return value;
    }

    /**
     * Official artwork (large, clean PNG) is what we display; fall back to the
     * classic {@code front_default} sprite when it isn't in the response.
     */
    private String spriteUrl(Sprites sprites) {
        Other other = sprites.other();
        Artwork artwork = other == null ? null : other.officialArtwork();
        if (artwork != null && artwork.frontDefault() != null) {
            return artwork.frontDefault();
        }
        return sprites.frontDefault();
    }

    private PokeApiPokemon read(String json) {
        try {
            return objectMapper.readValue(json, PokeApiPokemon.class);
        } catch (JacksonException e) {
            throw new InvalidPokemonResponseException(
                    "Not a valid PokéAPI pokemon response: " + e.getMessage(), e);
        }
    }

    /** Wire shape of PokéAPI's {@code /pokemon} payload — only what the DTO needs. */
    private record PokeApiPokemon(long id, String name, List<TypeSlot> types, Sprites sprites) {
    }

    private record TypeSlot(TypeRef type) {
    }

    private record TypeRef(String name) {
    }

    private record Sprites(
            @JsonProperty("front_default") String frontDefault, Other other) {
    }

    private record Other(@JsonProperty("official-artwork") Artwork officialArtwork) {
    }

    private record Artwork(@JsonProperty("front_default") String frontDefault) {
    }
}
