package com.pedromolon.granjaapi;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/** Lê só o application.yaml, sem as variáveis de ambiente da máquina. */
class EnderecoDoServidorTests {

    @Test
    void porPadraoSoEscutaNaPropriaMaquina() throws IOException {
        assertThat(ambiente().getProperty("server.address")).isEqualTo("127.0.0.1");
    }

    @Test
    void serverAddressTrocaOEndereco() throws IOException {
        MockEnvironment ambiente = ambiente().withProperty("SERVER_ADDRESS", "0.0.0.0");

        assertThat(ambiente.getProperty("server.address")).isEqualTo("0.0.0.0");
    }

    private static MockEnvironment ambiente() throws IOException {
        MockEnvironment ambiente = new MockEnvironment();
        new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yaml"))
                .forEach(ambiente.getPropertySources()::addLast);
        return ambiente;
    }
}
