package com.pedromolon.granjaapi.comum;

/** Recurso inexistente. O TratadorDeErros responde 404. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
