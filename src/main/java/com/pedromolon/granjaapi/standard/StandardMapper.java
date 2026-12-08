package com.pedromolon.granjaapi.standard;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface StandardMapper {

    @Mapping(target = "empresaId", source = "empresa.id")
    @Mapping(target = "empresaNome", source = "empresa.nome")
    StandardResponse paraResponse(Standard standard);
}
