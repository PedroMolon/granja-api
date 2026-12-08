package com.pedromolon.granjaapi.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.Set;

/**
 * Recusa escrita disparada por outra origem. O navegador reenvia o HTTP Basic sozinho, como um cookie;
 * clientes fora do navegador (curl) não mandam Sec-Fetch-Site nem Origin e continuam aceitos.
 */
class FiltroOrigem extends OncePerRequestFilter {

    private static final Set<String> LEITURA = Set.of(HttpMethod.GET.name(), HttpMethod.HEAD.name(),
            HttpMethod.OPTIONS.name(), HttpMethod.TRACE.name());

    private final JsonMapper json;

    FiltroOrigem(JsonMapper json) {
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        if (LEITURA.contains(requisicao.getMethod()) || daPropriaOrigem(requisicao)) {
            cadeia.doFilter(requisicao, resposta);
            return;
        }
        resposta.setStatus(HttpStatus.FORBIDDEN.value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(resposta.getOutputStream(), Map.of(
                "title", "Acesso negado",
                "status", HttpStatus.FORBIDDEN.value(),
                "detail", "Requisição de escrita vinda de outra origem."));
    }

    private static boolean daPropriaOrigem(HttpServletRequest requisicao) {
        String destino = requisicao.getHeader("Sec-Fetch-Site");
        if (destino != null) {
            return destino.equals("same-origin") || destino.equals("none");
        }
        String origem = requisicao.getHeader(HttpHeaders.ORIGIN);
        if (origem == null) {
            return true;
        }
        URI servidor = URI.create(requisicao.getRequestURL().toString());
        return origem.equalsIgnoreCase(servidor.getScheme() + "://" + servidor.getRawAuthority());
    }
}
