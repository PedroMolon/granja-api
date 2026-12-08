package com.pedromolon.granjaapi.lote;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LoteRepository extends JpaRepository<Lote, Long> {

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    @EntityGraph(attributePaths = "standard")
    List<Lote> findAllByOrderByDataAlojamentoDescIdDesc();

    @EntityGraph(attributePaths = "standard")
    List<Lote> findByStatusOrderByDataAlojamentoDescIdDesc(StatusLote status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Lote l join fetch l.standard where l.id = :id")
    Optional<Lote> buscarParaAtualizar(@Param("id") Long id);
}
