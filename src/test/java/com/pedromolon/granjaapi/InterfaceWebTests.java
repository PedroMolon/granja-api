package com.pedromolon.granjaapi;

import com.pedromolon.granjaapi.ui.LotesView;
import com.vaadin.flow.server.VaadinServletContext;
import com.vaadin.flow.server.startup.ApplicationRouteRegistry;
import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

// Porta aleatória: o Vaadin só registra as rotas num contêiner de servlet de verdade.
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InterfaceWebTests {

    @Autowired
    private ServletContext servletContext;

    @Test
    void registraARotaInicialComAViewDeLotes() {
        var rotas = ApplicationRouteRegistry.getInstance(new VaadinServletContext(servletContext));

        assertThat(rotas.getNavigationTarget("")).contains(LotesView.class);
    }
}
