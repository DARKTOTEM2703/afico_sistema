package com.afico.infrastructure.adapter.in.web;

import com.afico.infrastructure.adapter.in.web.dto.response.CollectorResponse;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Cobradores a los que la oficina puede asignar préstamos. Las cuentas se administran en UserController. */
@RestController
@RequestMapping("/api/v1/collectors")
@RequiredArgsConstructor
public class CollectorController {

    private final UserRepository users;

    @GetMapping("/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
    public List<CollectorResponse> active() {
        return users.findActiveCollectors().stream().map(CollectorResponse::fromUser).toList();
    }
}
