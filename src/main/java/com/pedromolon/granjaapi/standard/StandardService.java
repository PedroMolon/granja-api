package com.pedromolon.granjaapi.standard;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StandardService {

    private final StandardRepository standards;
    private final StandardMapper mapper;

    @Transactional(readOnly = true)
    public List<StandardResponse> listar() {
        return standards.findAllByOrderByEmpresaNomeAscNomeAsc().stream().map(mapper::paraResponse).toList();
    }
}
