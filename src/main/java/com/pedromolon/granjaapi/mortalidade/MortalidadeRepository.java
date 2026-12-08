package com.pedromolon.granjaapi.mortalidade;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MortalidadeRepository extends JpaRepository<Mortalidade, Long> {

    List<Mortalidade> findByLoteIdOrderByData(Long loteId);

    boolean existsByLoteIdAndDataGreaterThan(Long loteId, LocalDate data);

    List<Mortalidade> findByLoteIdOrderByDataAscIdAsc(Long loteId);

    Optional<Mortalidade> findByIdAndLoteId(Long id, Long loteId);

    @Query("select coalesce(sum(m.quantidade), 0) from Mortalidade m where m.lote.id = :loteId")
    long somarQuantidadePorLote(@Param("loteId") Long loteId);

    boolean existsByLoteIdAndDataLessThan(Long loteId, LocalDate data);
}
