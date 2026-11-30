package com.example.pocket_tamer.dto;

import org.springframework.cache.annotation.Cacheable;

@Cacheable(value = "pokemon", key = "#nameOrId")
public class PokemonDTO {
  // call PokéAPI
}
