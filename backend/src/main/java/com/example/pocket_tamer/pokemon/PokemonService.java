package com.example.pocket_tamer.pokemon;

import com.example.pocket_tamer.pokemon.client.PokemonResponseMapper;
import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Fetches one Pokémon on demand from PokéAPI and hands the client the fields
 * we display. This is where the outbound call lives — the controller only
 * delegates — and where the cache sits, because PokéAPI's fair-use policy
 * requires local caching (GLOSSARY.md → Cache). Pokémon are never persisted
 * (GLOSSARY.md → Pokémon).
 */
@Service
public class PokemonService {

    /**
     * Name of the cache {@link #getPokemon} reads and fills — the single
     * spelling of it, so the annotation and anything reaching for the cache
     * by name cannot drift apart.
     */
    public static final String CACHE_NAME = "pokemon";

    private final RestClient pokeApiRestClient;
    private final PokemonResponseMapper mapper;

    public PokemonService(RestClient pokeApiRestClient, PokemonResponseMapper mapper) {
        this.pokeApiRestClient = pokeApiRestClient;
        this.mapper = mapper;
    }

    /**
     * Reads one species from PokéAPI's {@code /pokemon} endpoint and maps it
     * onto {@link PokemonDTO}.
     *
     * <p>Cached under the raw {@code nameOrId}: a second call with the same
     * value is answered from memory and PokéAPI is never asked again
     * (GLOSSARY.md → Cache).
     *
     * @param nameOrId species name ({@code "pikachu"}) or id ({@code "25"}),
     *                 passed to PokéAPI exactly as the client sent it — no
     *                 normalization (GLOSSARY.md → Cache)
     * @return the fields we display for that Pokémon
     * @throws com.example.pocket_tamer.pokemon.client.InvalidPokemonResponseException
     *                                  if PokéAPI answered with a payload we
     *                                  can't map
     * @throws org.springframework.web.client.RestClientException if PokéAPI is
     *                                  unreachable or answers with an error
     */
    @Cacheable(cacheNames = CACHE_NAME, key = "#nameOrId")
    public PokemonDTO getPokemon(String nameOrId) {
        String json = pokeApiRestClient.get()
                .uri("pokemon/{nameOrId}", nameOrId)
                .retrieve()
                .body(String.class);
        return mapper.toDto(json);
    }
}
