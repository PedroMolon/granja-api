package com.pedromolon.granjaapi.standard.importacao;

public class CsvInvalidoException extends RuntimeException {

    public CsvInvalidoException(String mensagem) {
        super(mensagem);
    }
}
