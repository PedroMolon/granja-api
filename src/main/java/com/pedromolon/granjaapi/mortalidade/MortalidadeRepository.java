package com.pedromolon.granjaapi.mortalidade;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface MortalidadeRepository extends JpaRepository<Mortalidade, Long> {

    List<Mortalidade> findByLoteIdOrderByData(Long loteId);

    boolean existsByLoteIdAndDataGreaterThan(Long loteId, LocalDate data);

}
