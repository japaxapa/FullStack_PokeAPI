package com.example.pocket_tamer.web;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/**
 * Turns failures while talking to PokéAPI into proper HTTP semantics
 * instead of exceptions escaping to the container (issue #34):
 *
 * <ul>
 *   <li>a name or id PokéAPI doesn't know (its 404) → our 404,</li>
 *   <li>PokéAPI down, timing out or answering 5xx ({@link ResourceAccessException}
 *       / {@link HttpServerErrorException}) → our 503.</li>
 * </ul>
 *
 * Both bodies are RFC 7807 problem details — returning {@link ProblemDetail}
 * is what makes Spring answer with {@code application/problem+json}. Before
 * this advice existed, both exceptions were unhandled and the container
 * answered 500 for each (LEARNING_LOG.md, #33 entry, Q6).
 */
@RestControllerAdvice
public class PokeApiErrorAdvice {

    /** PokéAPI's 404 for a species it has never heard of. */
    @ExceptionHandler(HttpClientErrorException.NotFound.class)
    public ProblemDetail pokemonNotFound() {
        return problem(HttpStatus.NOT_FOUND, "Pokémon not found",
                "No Pokémon matches that name or id.");
    }

    /**
     * No usable answer from PokéAPI, from whatever direction: connection
     * refused, DNS failure or timeout ({@link ResourceAccessException}), or
     * an upstream 5xx — PokéAPI is up but failing
     * ({@link HttpServerErrorException}).
     * The client's connect/read timeouts ({@code PokeApiRestClientConfig})
     * are what turn a hung PokéAPI into this instead of a hung request.
     */
    @ExceptionHandler({ResourceAccessException.class, HttpServerErrorException.class})
    public ProblemDetail pokeApiUnavailable() {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "PokéAPI unavailable",
                "The Pokémon data source is unavailable or timed out. Try again later.");
    }

    /**
     * RFC 7807 requires {@code type}; {@code about:blank} says "the status
     * code and this title are all there is to know about the problem".
     */
    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("about:blank"));
        return problem;
    }
}
