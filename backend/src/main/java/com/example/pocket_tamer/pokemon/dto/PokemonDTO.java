package com.example.pocket_tamer.pokemon.dto;

import java.util.List;

/**
 * What we show the client for one Pokémon: exactly the fields we display,
 * nothing else (GLOSSARY.md → Pokémon). Mapped from PokéAPI's response by
 * {@code PokemonResponseMapper}; never persisted — Pokémon are not stored
 * in our database.
 */
public record PokemonDTO(long id, String name, List<String> types, String spriteUrl) {
}
