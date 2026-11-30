package com.afico.infrastructure.adapter.in.web;

import com.afico.application.port.out.LoadClientPort;
import com.afico.domain.model.User;
import com.afico.infrastructure.adapters.out.persistence.entity.Client;
import com.afico.infrastructure.adapters.out.persistence.entity.Loan;
import com.afico.infrastructure.adapters.out.persistence.entity.Payment;
import com.afico.infrastructure.adapters.out.persistence.repository.ClientRepository;
import com.afico.infrastructure.adapters.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.adapters.out.persistence.repository.PaymentRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.UserJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentApiControllerTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private LoanRepository loanRepository;
    @Mock private ClientRepository clientRepository;
    @Mock private UserJpaRepository userRepository;
    @Mock private LoadClientPort loadClientPort;
    @Mock private Authentication authentication;

    @InjectMocks
    private PaymentApiController controller;

    private Loan loan;
    private User collector;

    @BeforeEach
    void setUp() {
        Client client = new Client();
        client.setId(1L);
        client.setFullName("Cliente Prueba");

        loan = new Loan();
        loan.setId(10L);
        loan.setLoanCode("LN-001");
        loan.setClient(client);
        loan.setBalance(new BigDecimal("500.00"));
        loan.setPaidAmount(new BigDecimal("100.00"));
        loan.setStatus("ACTIVE");

        collector = mock(User.class);
    }

    @Test
    void registerPayment_rejectsNonPositiveAmount() {
        PaymentApiController.PaymentRequest req = new PaymentApiController.PaymentRequest();
        req.setLoanId(10L);
        req.setAmount(BigDecimal.ZERO);

        ResponseEntity<Map<String, Object>> res = controller.registerPayment(req, authentication);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        verifyNoInteractions(paymentRepository);
    }

    @Test
    void registerPayment_returnsConflictOnDuplicateTemporaryId() {
        UUID tempId = UUID.randomUUID();
        PaymentApiController.PaymentRequest req = new PaymentApiController.PaymentRequest();
        req.setLoanId(10L);
        req.setAmount(new BigDecimal("100.00"));
        req.setTemporaryId(tempId);

        when(loanRepository.findById(10L)).thenReturn(Optional.of(loan));
        when(paymentRepository.existsByAppTransactionId(tempId)).thenReturn(true);

        ResponseEntity<Map<String, Object>> res = controller.registerPayment(req, authentication);

        assertEquals(HttpStatus.CONFLICT, res.getStatusCode());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void registerPayment_clampsBalanceAtZeroAndMarksLoanPaid() {
        PaymentApiController.PaymentRequest req = new PaymentApiController.PaymentRequest();
        req.setLoanId(10L);
        req.setAmount(new BigDecimal("600.00"));
        req.setTemporaryId(UUID.randomUUID());

        when(loanRepository.findById(10L)).thenReturn(Optional.of(loan));
        when(paymentRepository.existsByAppTransactionId(req.getTemporaryId())).thenReturn(false);
        when(authentication.getName()).thenReturn("cobrador@afico.local");
        when(userRepository.findByEmail("cobrador@afico.local")).thenReturn(Optional.of(collector));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(99L);
            return p;
        });

        ResponseEntity<Map<String, Object>> res = controller.registerPayment(req, authentication);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals(BigDecimal.ZERO, loan.getBalance());
        assertEquals(new BigDecimal("700.00"), loan.getPaidAmount());
        assertEquals("PAID", loan.getStatus());
        assertEquals(BigDecimal.ZERO, res.getBody().get("newBalance"));
    }
}
