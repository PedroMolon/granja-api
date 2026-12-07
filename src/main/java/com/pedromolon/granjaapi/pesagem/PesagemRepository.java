package com.pedromolon.granjaapi.pesagem;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PesagemRepository extends JpaRepository<Pesagem, Long> {

    List<Pesagem> findByLoteIdOrderByData(Long loteId);

    boolean existsByLoteIdAndDataGreaterThan(Long loteId, LocalDate data);

}
