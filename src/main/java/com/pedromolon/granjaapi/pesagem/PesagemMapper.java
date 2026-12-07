package com.pedromolon.granjaapi.pesagem;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface PesagemMapper {

    @Mapping(source = "lote.id", target = "loteId")
    PesagemResponse paraResponse(Pesagem pesagem);
}
