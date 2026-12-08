package com.pedromolon.granjaapi.standard.importacao;

import com.pedromolon.granjaapi.comum.Gravacao;
import com.pedromolon.granjaapi.comum.RecursoNaoEncontradoException;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import com.pedromolon.granjaapi.empresa.EmpresaRepository;
import com.pedromolon.granjaapi.standard.Metrica;
import com.pedromolon.granjaapi.standard.MetricaRepository;
import com.pedromolon.granjaapi.standard.Standard;
import com.pedromolon.granjaapi.standard.StandardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;

/** Grava um standard a partir do CSV, substituindo as métricas de forma atômica (seção 7 do design). */
@Service
@RequiredArgsConstructor
public class StandardImportacaoService {

    private static final int NOME_MAXIMO = 120;
    private static final BigDecimal CEM = new BigDecimal("100");

    private final EmpresaRepository empresas;
    private final StandardRepository standards;
    private final MetricaRepository metricas;

    @Transactional
    public ResultadoImportacao importar(Long empresaId, String nome, BigDecimal toleranciaPercentual, InputStream csv) {
        String nomeLimpo = validarNome(nome);
        validarTolerancia(toleranciaPercentual);
        // o CSV é lido e validado inteiro antes de qualquer acesso ao banco
        List<MetricaCsv> linhas = StandardCsvParser.ler(csv);

        var empresa = empresas.findById(empresaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Empresa não encontrada"));

        var existente = standards.findByEmpresaIdAndNomeIgnoreCase(empresaId, nomeLimpo);
        boolean criado = existente.isEmpty();
        Standard standard = existente.orElseGet(() -> {
            var novo = new Standard();
            novo.setEmpresa(empresa);
            novo.setNome(nomeLimpo);
            return novo;
        });
        standard.setToleranciaPercentual(toleranciaPercentual);
        Gravacao.unica("ux_standard_empresa_nome", "Este standard foi importado ao mesmo tempo; tente de novo",
                () -> standards.save(standard));

        Long standardId = standard.getId();
        String nomeGravado = standard.getNome();
        if (!criado) {
            // executa na hora; ver MetricaRepository.deleteByStandardId
            metricas.deleteByStandardId(standardId);
        }
        // o delete limpa o contexto de persistência, então o standard vira uma referência nova
        Standard referencia = standards.getReferenceById(standardId);
        metricas.saveAll(linhas.stream().map(linha -> paraMetrica(referencia, linha)).toList());

        return new ResultadoImportacao(standardId, nomeGravado, linhas.size(), criado);
    }

    private static String validarNome(String nome) {
        String limpo = nome == null ? "" : nome.strip();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("O nome do standard é obrigatório");
        }
        Gravacao.exigirSemNulo(limpo);
        if (limpo.length() > NOME_MAXIMO) {
            throw new RegraDeNegocioException("O nome do standard deve ter no máximo " + NOME_MAXIMO + " caracteres");
        }
        return limpo;
    }

    private static void validarTolerancia(BigDecimal tolerancia) {
        if (tolerancia == null) {
            return;
        }
        if (tolerancia.signum() < 0 || tolerancia.compareTo(CEM) > 0) {
            throw new RegraDeNegocioException("A tolerância deve estar entre 0 e 100");
        }
        if (tolerancia.stripTrailingZeros().scale() > 2) {
            throw new RegraDeNegocioException("A tolerância deve ter no máximo 2 casas decimais");
        }
    }

    private static Metrica paraMetrica(Standard standard, MetricaCsv linha) {
        var metrica = new Metrica();
        metrica.setStandard(standard);
        metrica.setSemana(linha.semana());
        metrica.setPesoEsperadoG(linha.pesoEsperadoG());
        metrica.setPesoMinG(linha.pesoMinG());
        metrica.setPesoMaxG(linha.pesoMaxG());
        metrica.setEnergiaKjAveDia(linha.energiaKjAveDia());
        metrica.setConsumoGAveDia(linha.consumoGAveDia());
        metrica.setConsumoAcumuladoG(linha.consumoAcumuladoG());
        return metrica;
    }
}
