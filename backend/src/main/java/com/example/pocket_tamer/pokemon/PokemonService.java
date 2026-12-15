package com.example.pocket_tamer.pokemon;

import com.example.pocket_tamer.pokemon.client.PokemonResponseMapper;
import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Fetches one Pokémon on demand from PokéAPI and hands the client the fields
 * we display. This is where the outbound call lives — the controller only
 * delegates — and where {@code @Cacheable} will sit (Plan.md section V,
 * week 1). Pokémon are never persisted (GLOSSARY.md → Pokémon).
 */
@Service
public class PokemonService {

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
    public PokemonDTO getPokemon(String nameOrId) {
        String json = pokeApiRestClient.get()
                .uri("pokemon/{nameOrId}", nameOrId)
                .retrieve()
                .body(String.class);
        return mapper.toDto(json);
    }
}
