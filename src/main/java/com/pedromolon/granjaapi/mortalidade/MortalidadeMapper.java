package com.pedromolon.granjaapi.mortalidade;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface MortalidadeMapper {

    @Mapping(source = "lote.id", target = "loteId")
    MortalidadeResponse paraResponse(Mortalidade mortalidade);
}
