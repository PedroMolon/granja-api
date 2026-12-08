package com.pedromolon.granjaapi.lote;

import com.pedromolon.granjaapi.lote.calculo.SemanaRelatorio;
import org.mapstruct.Mapper;

@Mapper
public interface RelatorioLoteMapper {

    SemanaRelatorioResponse paraResponse(SemanaRelatorio linha, boolean emAndamento);
}
