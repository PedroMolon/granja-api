package com.pedromolon.granjaapi.empresa;

import org.mapstruct.Mapper;

@Mapper
public interface EmpresaMapper {

    EmpresaResponse paraResponse(Empresa empresa);
}
