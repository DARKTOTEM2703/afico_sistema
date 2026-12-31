package com.afico.infrastructure.adapter.in.web;

import com.afico.domain.exception.ConflictException;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.infrastructure.adapter.in.web.dto.ClientView;
import com.afico.infrastructure.adapter.out.persistence.entity.Client;
import com.afico.infrastructure.adapter.out.persistence.repository.ClientRepository;
import com.afico.infrastructure.service.PortalAccessService;
import com.afico.infrastructure.service.PortalAccessService.PortalLink;
import com.afico.infrastructure.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/** Alta y edición de clientes y de su enlace al portal; las consultas están en {@link ClientApiController}. */
@RestController
@RequestMapping("/api/v1/clients")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'OPERADOR')")
@Tag(name = "Clientes", description = "Alta, edición y enlace al portal")
public class ClientController {

    private final ClientRepository clients;
    private final PortalAccessService portal;
    private final CurrentUser currentUser;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @Operation(summary = "Registrar un cliente")
    public ClientView create(@Valid @RequestBody ClientRequest request, Authentication authentication) {
        requireFreePhone(request.phone());
        Client client = new Client();
        client.setClientCode("CLI" + clients.nextClientNumber());
        client.setCreatedBy(currentUser.from(authentication).getId());
        request.copyTo(client);
        return ClientView.forOffice(clients.saveAndFlush(client));
    }

    @PutMapping("/{id}")
    @Transactional
    @Operation(summary = "Editar un cliente")
    public ClientView update(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        Client client = clients.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));
        if (!localPhone(client.getPhone()).equals(localPhone(request.phone()))) {
            requireFreePhone(request.phone());
        }
        request.copyTo(client);
        return ClientView.forOffice(clients.saveAndFlush(client));
    }

    @PostMapping("/{id}/portal-link")
    @Operation(summary = "Generar enlace al portal", description = "Invalida el enlace anterior")
    public PortalLink issuePortalLink(@PathVariable Long id) {
        return portal.issue(id);
    }

    @DeleteMapping("/{id}/portal-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revocar el enlace al portal")
    public void revokePortalLink(@PathVariable Long id) {
        portal.revoke(id);
    }

    private void requireFreePhone(String phone) {
        String local = localPhone(phone);
        // Un número mexicano puede estar guardado con o sin lada de país (y con el "1" antiguo de celular)
        var written = local.length() == 10
                ? List.of(local, "52" + local, "+52" + local, "521" + local, "+521" + local)
                : List.of(phone);
        if (clients.existsByPhoneIn(written)) {
            throw new ConflictException("Ya existe un cliente con ese teléfono");
        }
    }

    /** Los 10 dígitos nacionales si es un número de México; si no, tal cual. */
    private static String localPhone(String phone) {
        return phone.replaceFirst("^\\+?521?(?=\\d{10}$)", "");
    }

    public record ClientRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 255) String fullName,
            @NotBlank(message = "El teléfono es obligatorio")
            @Pattern(regexp = "\\+?\\d{10,15}", message = "El teléfono debe tener de 10 a 15 dígitos") String phone,
            @Email(message = "El correo no es válido") @Size(max = 255) String email,
            @NotBlank(message = "La dirección es obligatoria") @Size(max = 500) String address,
            @Size(max = 100) String city,
            @Size(max = 100) String state,
            @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            @Size(max = 50) String identificationNumber,
            @Size(max = 1000) String notes,
            @Pattern(regexp = "ACTIVE|INACTIVE|SUSPENDED", message = "El estado no es válido") String status) {

        void copyTo(Client client) {
            client.setFullName(fullName.trim());
            client.setPhone(phone);
            client.setEmail(email == null || email.isBlank() ? null : email.trim());
            client.setAddress(address.trim());
            client.setCity(city);
            client.setState(state);
            client.setLatitude(latitude);
            client.setLongitude(longitude);
            client.setIdentificationNumber(identificationNumber);
            client.setNotes(notes);
            if (status != null) {
                client.setStatus(status);
            }
        }
    }
}
