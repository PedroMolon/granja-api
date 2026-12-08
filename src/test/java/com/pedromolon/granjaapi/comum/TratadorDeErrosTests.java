package com.pedromolon.granjaapi.comum;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pedromolon.granjaapi.standard.importacao.CsvInvalidoException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

class TratadorDeErrosTests {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControllerDeTeste())
            .setControllerAdvice(new TratadorDeErros())
            .build();

    @Test
    void regraDeNegocioVira422() throws Exception {
        mvc.perform(get("/regra"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Regra de negócio violada"))
                .andExpect(jsonPath("$.detail").value("Empresa não encontrada"))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void csvInvalidoVira422ComAMensagem() throws Exception {
        mvc.perform(get("/csv"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Linha 5: semana duplicada (3)"));
    }

    @Test
    void erroInesperadoVira500SemExporAMensagem() throws Exception {
        mvc.perform(get("/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Erro interno"))
                .andExpect(jsonPath("$.detail").value("Erro interno inesperado."))
                .andExpect(content().string(not(containsString("segredo interno"))));
    }

    @Test
    void recursoNaoEncontradoVira404() throws Exception {
        mvc.perform(get("/inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"))
                .andExpect(jsonPath("$.detail").value("Empresa não encontrada"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void parametroAusenteVira400() throws Exception {
        mvc.perform(get("/parametro"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void metodoNaoPermitidoVira405() throws Exception {
        mvc.perform(post("/regra"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void falhaDeAutenticacaoVira401() throws Exception {
        mvc.perform(get("/autenticacao"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Basic")))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Não autenticado"))
                .andExpect(content().string(not(containsString("segredo interno"))));
    }

    @Test
    void acessoNegadoVira403() throws Exception {
        mvc.perform(get("/negado"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Acesso negado"))
                .andExpect(content().string(not(containsString("segredo interno"))));
    }

    @RestController
    static class ControllerDeTeste {

        @GetMapping("/regra")
        void regra() {
            throw new RegraDeNegocioException("Empresa não encontrada");
        }

        @GetMapping("/csv")
        void csv() {
            throw new CsvInvalidoException("Linha 5: semana duplicada (3)");
        }

        @GetMapping("/inesperado")
        void inesperado() {
            throw new RuntimeException("segredo interno");
        }

        @GetMapping("/inexistente")
        void inexistente() {
            throw new RecursoNaoEncontradoException("Empresa não encontrada");
        }

        @GetMapping("/autenticacao")
        void autenticacao() {
            throw new BadCredentialsException("segredo interno");
        }

        @GetMapping("/negado")
        void negado() {
            throw new AccessDeniedException("segredo interno");
        }

        @GetMapping("/parametro")
        void parametro(@RequestParam String nome) {
        }
    }
}
