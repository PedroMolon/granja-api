package com.pedromolon.granjaapi;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** HTTP real: o redirecionamento e o cookie de sessão dependem do contêiner de servlet. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InterfaceLoginTests {

    // Em modo de produção os testes não têm o index.html, então a página em si não é gerada:
    // o que se confere é que a segurança não barra nem redireciona.
    private static final Integer[] BARRADO = {302, 401, 403};

    @LocalServerPort
    private int porta;

    @Test
    void semLoginRedirecionaParaATelaDeLogin() throws Exception {
        try (var cliente = cliente()) {
            var resposta = obter(cliente, "/ui/");

            assertThat(resposta.statusCode()).isEqualTo(302);
            assertThat(destino(resposta)).endsWith("/ui/login");
            assertThat(obter(cliente, "/ui/login").statusCode()).isNotIn(BARRADO);
        }
    }

    @Test
    void loginCertoAbreAInterfacePelaSessao() throws Exception {
        try (var cliente = cliente()) {
            var login = entrar(cliente, "senha-de-teste");

            assertThat(login.statusCode()).isEqualTo(302);
            assertThat(destino(login)).doesNotContain("error").doesNotContain("login");
            assertThat(obter(cliente, "/ui/").statusCode()).isNotIn(BARRADO);
        }
    }

    @Test
    void senhaErradaVoltaParaOLoginComErro() throws Exception {
        try (var cliente = cliente()) {
            var login = entrar(cliente, "errada");

            assertThat(destino(login)).endsWith("/ui/login?error");
            assertThat(obter(cliente, "/ui/").statusCode()).isEqualTo(302);
        }
    }

    @Test
    void estilosDaTelaDeLoginSaoPublicos() throws Exception {
        try (var cliente = cliente()) {
            assertThat(obter(cliente, "/lumo/lumo.css").statusCode()).isEqualTo(200);
        }
    }

    private static HttpClient cliente() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    private URI endereco(String caminho) {
        return URI.create("http://localhost:" + porta + caminho);
    }

    private HttpResponse<String> obter(HttpClient cliente, String caminho) throws IOException, InterruptedException {
        return cliente.send(HttpRequest.newBuilder(endereco(caminho)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> entrar(HttpClient cliente, String senha) throws IOException, InterruptedException {
        var requisicao = HttpRequest.newBuilder(endereco("/ui/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=admin-teste&password=" + senha))
                .build();
        return cliente.send(requisicao, HttpResponse.BodyHandlers.ofString());
    }

    private static String destino(HttpResponse<?> resposta) {
        return resposta.headers().firstValue("Location").orElse("");
    }
}
