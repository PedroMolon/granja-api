package com.pedromolon.granjaapi.pesagem;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PesagemRepository extends JpaRepository<Pesagem, Long> {

    List<Pesagem> findByLoteIdOrderByData(Long loteId);

    List<Pesagem> findByLoteIdOrderByDataAscIdAsc(Long loteId);

    Optional<Pesagem> findByIdAndLoteId(Long id, Long loteId);

    boolean existsByLoteIdAndDataGreaterThan(Long loteId, LocalDate data);

    boolean existsByLoteIdAndDataLessThan(Long loteId, LocalDate data);

    boolean existsByLoteIdAndTamanhoAmostraGreaterThan(Long loteId, int tamanho);
}
