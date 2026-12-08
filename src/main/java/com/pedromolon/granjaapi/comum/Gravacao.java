package com.pedromolon.granjaapi.comum;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.function.Supplier;

/** Cuida do que só o banco recusaria, para o usuário não receber um erro interno. */
public final class Gravacao {

    private Gravacao() {
    }

    /**
     * Cobre a corrida entre a consulta "já existe?" e o insert: a violação do índice único vira a mesma
     * mensagem da consulta. A gravação precisa ir ao banco dentro de {@code gravacao}.
     */
    public static <T> T unica(String indice, String mensagem, Supplier<T> gravacao) {
        try {
            return gravacao.get();
        } catch (DataIntegrityViolationException erro) {
            if (erro.getCause() instanceof ConstraintViolationException violacao
                    && indice.equals(violacao.getConstraintName())) {
                throw new RegraDeNegocioException(mensagem);
            }
            throw erro;
        }
    }

    /** O PostgreSQL não armazena o caractere nulo em texto. */
    public static void exigirSemNulo(String texto) {
        if (texto != null && texto.indexOf('\u0000') >= 0) {
            throw new RegraDeNegocioException("O texto não pode conter o caractere nulo");
        }
    }
}
