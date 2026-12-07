package com.pedromolon.granjaapi.standard;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MetricaRepository extends JpaRepository<Metrica, Long> {

    /**
     * Delete em lote que executa na hora. O Hibernate faz os INSERT antes dos DELETE no flush, o que
     * quebraria UNIQUE (standard_id, semana) ao reimportar as mesmas semanas.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Metrica m where m.standard.id = :standardId")
    void deleteByStandardId(@Param("standardId") Long standardId);

    List<Metrica> findByStandardIdOrderBySemana(Long standardId);
}
