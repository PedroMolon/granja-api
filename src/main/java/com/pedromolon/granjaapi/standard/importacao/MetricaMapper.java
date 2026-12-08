package com.pedromolon.granjaapi.standard.importacao;

import com.pedromolon.granjaapi.standard.Metrica;
import com.pedromolon.granjaapi.standard.Standard;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface MetricaMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "standard", source = "standard")
    Metrica paraMetrica(Standard standard, MetricaCsv linha);
}
