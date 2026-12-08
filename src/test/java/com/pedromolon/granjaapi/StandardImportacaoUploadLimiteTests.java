package com.pedromolon.granjaapi;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** HTTP real: o MockMvc não aplica o limite do multipart. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StandardImportacaoUploadLimiteTests {

    @LocalServerPort
    private int porta;

    @Test
    void uploadAcimaDoLimiteDevolve413() throws IOException, InterruptedException {
        String limite = "limite-do-teste";
        String corpo = "--" + limite + "\r\n"
                + "Content-Disposition: form-data; name=\"nome\"\r\n\r\n"
                + "Brown-Lite\r\n"
                + "--" + limite + "\r\n"
                + "Content-Disposition: form-data; name=\"arquivo\"; filename=\"grande.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\n"
                + "a".repeat(1_200_000) + "\r\n"
                + "--" + limite + "--\r\n";
        var requisicao = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + porta + "/empresas/1/standards/importacao"))
                .header("Content-Type", "multipart/form-data; boundary=" + limite)
                .header("Authorization", "Basic " + ApiAutenticada.CREDENCIAL)
                .POST(HttpRequest.BodyPublishers.ofString(corpo))
                .build();

        try (var cliente = HttpClient.newHttpClient()) {
            var resposta = cliente.send(requisicao, HttpResponse.BodyHandlers.ofString());

            assertThat(resposta.statusCode()).isEqualTo(413);
            assertThat(resposta.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        }
    }
}
