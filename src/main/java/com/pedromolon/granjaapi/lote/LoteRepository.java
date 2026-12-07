package com.pedromolon.granjaapi.lote;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoteRepository extends JpaRepository<Lote, Long> {

    boolean existsByCodigoIgnoreCase(String codigo);

    @EntityGraph(attributePaths = "standard")
    List<Lote> findAllByOrderByDataAlojamentoDescIdDesc();

    @EntityGraph(attributePaths = "standard")
    List<Lote> findByStatusOrderByDataAlojamentoDescIdDesc(StatusLote status);
}
