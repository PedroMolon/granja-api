package com.pedromolon.granjaapi;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SegurancaApiTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void limparBanco() {
        BancoDeTestes.limpar(jdbc);
    }

    @Test
    void semCredencialVira401EmProblemDetail() throws Exception {
        mvc.perform(get("/lotes"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Basic realm=\"GranjaApi\""))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Não autenticado"))
                .andExpect(jsonPath("$.detail").value("Informe um usuário e uma senha válidos."));
    }

    @Test
    void oAcceptDoClienteNaoMudaO401() throws Exception {
        mvc.perform(get("/lotes").accept(MediaType.TEXT_HTML))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void senhaErradaVira401() throws Exception {
        mvc.perform(get("/lotes").with(httpBasic("admin-teste", "errada")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void usuarioErradoVira401() throws Exception {
        mvc.perform(get("/lotes").with(httpBasic("outro", "senha-de-teste")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void credencialCertaAcessaSemCriarSessao() throws Exception {
        var resultado = mvc.perform(get("/lotes").with(httpBasic("admin-teste", "senha-de-teste")))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(resultado.getRequest().getSession(false)).isNull();
    }

    @Test
    void sessaoDaInterfaceNaoAutenticaAApi() throws Exception {
        var sessao = new MockHttpSession();
        sessao.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated("admin-teste", null, List.of())));

        mvc.perform(get("/lotes").session(sessao)).andExpect(status().isUnauthorized());
    }

    @Test
    void postComCredencialNaoExigeTokenCsrf() throws Exception {
        mvc.perform(post("/empresas").with(httpBasic("admin-teste", "senha-de-teste"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Lohmann\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void postSemCredencialNaoGravaNada() throws Exception {
        mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Lohmann\"}"))
                .andExpect(status().isUnauthorized());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM tb_empresa", Integer.class)).isZero();
    }

    @Test
    void escritaVindaDeOutroSiteERecusadaSemGravar() throws Exception {
        for (String origem : List.of("cross-site", "same-site")) {
            mvc.perform(postDeEmpresa().header("Sec-Fetch-Site", origem))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.title").value("Acesso negado"));
        }
        // navegador sem Sec-Fetch-Site ainda envia o Origin
        mvc.perform(postDeEmpresa().header("Origin", "http://malicioso.example"))
                .andExpect(status().isForbidden());
        mvc.perform(postDeEmpresa().header("Origin", "null"))
                .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM tb_empresa", Integer.class)).isZero();
    }

    @Test
    void escritaDaPropriaOrigemEAceita() throws Exception {
        mvc.perform(postDeEmpresa().header("Sec-Fetch-Site", "same-origin"))
                .andExpect(status().isCreated());
    }

    @Test
    void origemIgualAoServidorEAceita() throws Exception {
        mvc.perform(postDeEmpresa().header("Origin", "http://localhost"))
                .andExpect(status().isCreated());
    }

    @Test
    void leituraVindaDeOutroSiteContinuaPermitida() throws Exception {
        mvc.perform(get("/lotes").with(httpBasic("admin-teste", "senha-de-teste"))
                        .header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder postDeEmpresa() {
        return post("/empresas").with(httpBasic("admin-teste", "senha-de-teste"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Lohmann\"}");
    }
}
