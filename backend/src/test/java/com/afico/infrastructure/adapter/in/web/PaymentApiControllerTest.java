package com.afico.infrastructure.adapter.in.web;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.application.dto.CollectorPayment;
import com.afico.application.dto.PaymentReceipt;
import com.afico.application.port.in.ProcessPaymentUseCase;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Payment;
import com.afico.domain.model.User;
import com.afico.domain.model.User.UserRole;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentRepository;
import com.afico.infrastructure.service.PortalAccessService;
import com.afico.infrastructure.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentApiControllerTest {

    @Mock ProcessPaymentUseCase processPayment;
    @Mock PaymentRepository payments;
    @Mock LoanRepository loans;
    @Mock PortalAccessService portal;
    @Mock CurrentUser currentUser;
    @Mock Authentication authentication;
    PaymentApiController controller;

    private final PaymentApiController.PaymentRequest request = new PaymentApiController.PaymentRequest(
            10L, new BigDecimal("100"), "EFECTIVO", null, null, null, UUID.randomUUID(), null);

    @BeforeEach
    void setUp() {
        controller = new PaymentApiController(processPayment, payments, loans, portal, currentUser,
                BusinessCalendar.of(Clock.systemDefaultZone()));
    }

    @ParameterizedTest
    @CsvSource({"COBRADOR,true", "OPERADOR,false", "ADMIN,false"})
    void soloElCobradorQuedaLimitadoASuCartera(UserRole role, boolean limited) {
        signedInAs(role);
        when(processPayment.registerCollectorPayment(any())).thenReturn(receipt(false));

        assertThat(controller.register(request, authentication).getStatusCode().value()).isEqualTo(201);

        ArgumentCaptor<CollectorPayment> sent = ArgumentCaptor.forClass(CollectorPayment.class);
        verify(processPayment).registerCollectorPayment(sent.capture());
        assertThat(sent.getValue().onlyOwnPortfolio()).isEqualTo(limited);
        assertThat(sent.getValue().transactionId()).isEqualTo(request.temporaryId());
    }

    @Test
    void unReenvioResponde200YLoIndica() {
        signedInAs(UserRole.COBRADOR);
        when(processPayment.registerCollectorPayment(any())).thenReturn(receipt(true));

        var response = controller.register(request, authentication);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody().duplicate()).isTrue();
    }

    private void signedInAs(UserRole role) {
        User user = new User("u@prueba.local", "x", "Usuario", role);
        user.setId(UUID.randomUUID());
        when(currentUser.from(authentication)).thenReturn(user);
    }

    private static PaymentReceipt receipt(boolean duplicate) {
        Loan loan = new Loan(1L, new BigDecimal("1000"), BigDecimal.ZERO, "DAILY", 10, LocalDate.of(2026, 1, 5));
        return new PaymentReceipt(new Payment(10L, new BigDecimal("100"), LocalDateTime.now(), "EFECTIVO", null, null),
                loan, duplicate);
    }
}
