package com.pedromolon.granjaapi.lote;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface LoteMapper {

    @Mapping(source = "standard.id", target = "standardId")
    @Mapping(source = "standard.nome", target = "standardNome")
    LoteResponse paraResponse(Lote lote);
}
