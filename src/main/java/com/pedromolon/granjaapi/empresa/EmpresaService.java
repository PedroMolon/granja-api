package com.pedromolon.granjaapi.empresa;

import com.pedromolon.granjaapi.comum.Gravacao;
import com.pedromolon.granjaapi.comum.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EmpresaService {

    private static final int NOME_MAXIMO = 120;
    private static final String NOME_REPETIDO = "Já existe uma empresa com esse nome";

    private final EmpresaRepository empresas;
    private final EmpresaMapper mapper;

    @Transactional
    public EmpresaResponse criar(String nome) {
        String nomeLimpo = nome == null ? "" : nome.strip();
        if (nomeLimpo.isEmpty()) {
            throw new RegraDeNegocioException("O nome da empresa é obrigatório");
        }
        Gravacao.exigirSemNulo(nomeLimpo);
        if (nomeLimpo.length() > NOME_MAXIMO) {
            throw new RegraDeNegocioException("O nome da empresa deve ter no máximo " + NOME_MAXIMO + " caracteres");
        }
        if (empresas.existsByNomeIgnoreCase(nomeLimpo)) {
            throw new RegraDeNegocioException(NOME_REPETIDO);
        }
        var empresa = new Empresa();
        empresa.setNome(nomeLimpo);
        return mapper.paraResponse(
                Gravacao.unica("ux_empresa_nome", NOME_REPETIDO, () -> empresas.save(empresa)));
    }

    @Transactional(readOnly = true)
    public List<EmpresaResponse> listar() {
        return empresas.findAllByOrderByNomeAsc().stream().map(mapper::paraResponse).toList();
    }
}
