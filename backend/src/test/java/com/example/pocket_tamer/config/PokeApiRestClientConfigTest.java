package com.example.pocket_tamer.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@SpringBootTest
class PokeApiRestClientConfigTest {

    @Autowired
    private RestClient.Builder pokeApiRestClientBuilder;

    @Value("${pokeapi.base-url}")
    private String baseUrl;

    @Test
    void restClientRequestsHitConfiguredBaseUrl() {
        MockRestServiceServer server = MockRestServiceServer.bindTo(pokeApiRestClientBuilder).build();
        RestClient client = pokeApiRestClientBuilder.build();

        server.expect(requestTo(baseUrl + "pokemon/pikachu"))
                .andRespond(withSuccess("{\"name\":\"pikachu\"}", MediaType.APPLICATION_JSON));

        String body = client.get()
                .uri("pokemon/pikachu")
                .retrieve()
                .body(String.class);

        server.verify();
        assertThat(body).contains("pikachu");
    }
}
