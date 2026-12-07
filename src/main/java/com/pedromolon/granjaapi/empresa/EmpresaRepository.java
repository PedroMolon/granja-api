package com.pedromolon.granjaapi.empresa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {

    boolean existsByNomeIgnoreCase(String nome);

    List<Empresa> findAllByOrderByNomeAsc();
}
