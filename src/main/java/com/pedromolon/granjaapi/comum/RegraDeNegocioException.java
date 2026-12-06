package com.pedromolon.granjaapi.comum;

/** Violação de uma regra de negócio. A tradução para HTTP é feita em outra PR (erros globais). */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
