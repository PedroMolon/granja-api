package com.pedromolon.granjaapi.standard.importacao;

import com.pedromolon.granjaapi.comum.RegraDeNegocioException;

public class CsvInvalidoException extends RegraDeNegocioException {

    public CsvInvalidoException(String mensagem) {
        super(mensagem);
    }
}
