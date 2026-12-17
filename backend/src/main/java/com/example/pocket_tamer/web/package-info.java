/**
 * The HTTP boundary: cross-cutting concerns that apply in front of every
 * controller — today only {@link com.example.pocket_tamer.web.PokeApiErrorAdvice},
 * which translates failures talking to PokéAPI into RFC 7807 responses
 * (issue #34).
 */
package com.example.pocket_tamer.web;
