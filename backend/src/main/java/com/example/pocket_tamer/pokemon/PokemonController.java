package com.example.pocket_tamer.pokemon;

import com.example.pocket_tamer.pokemon.dto.PokemonDTO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only HTTP surface for a single Pokémon. No logic here: it turns the
 * path variable into a {@link PokemonService} call and returns the DTO as-is.
 */
@RestController
@RequestMapping("/api/pokemon")
public class PokemonController {

    private final PokemonService pokemonService;

    public PokemonController(PokemonService pokemonService) {
        this.pokemonService = pokemonService;
    }

    /**
     * @param nameOrId species name ({@code pikachu}) or id ({@code 25})
     * @return 200 with the Pokémon's id, name, types and sprite URL for a
     *         Pokémon PokéAPI knows
     */
    @GetMapping("/{nameOrId}")
    public PokemonDTO getPokemon(@PathVariable String nameOrId) {
        return pokemonService.getPokemon(nameOrId);
    }
}
