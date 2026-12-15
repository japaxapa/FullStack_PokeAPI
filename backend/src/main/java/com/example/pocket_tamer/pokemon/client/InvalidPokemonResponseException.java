package com.example.pocket_tamer.pokemon.client;

/**
 * Thrown when a PokéAPI response can't be mapped onto
 * {@link com.example.pocket_tamer.pokemon.dto.PokemonDTO}: malformed JSON,
 * a wrong value type, or a missing required field. One type for "this
 * response is unusable" so callers have a single thing to catch; the
 * offending field is named in the message.
 */
public class InvalidPokemonResponseException extends RuntimeException {

    public InvalidPokemonResponseException(String message) {
        super(message);
    }

    public InvalidPokemonResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}
