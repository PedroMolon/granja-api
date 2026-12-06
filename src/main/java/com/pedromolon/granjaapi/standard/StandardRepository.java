package com.pedromolon.granjaapi.standard;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StandardRepository extends JpaRepository<Standard, Long> {

    Optional<Standard> findByEmpresaIdAndNomeIgnoreCase(Long empresaId, String nome);
}
