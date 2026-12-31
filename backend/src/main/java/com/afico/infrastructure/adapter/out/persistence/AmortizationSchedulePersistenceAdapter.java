package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.infrastructure.adapter.out.persistence.entity.PaymentSchedule;
import com.afico.infrastructure.adapter.out.persistence.repository.PaymentScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AmortizationSchedulePersistenceAdapter implements SaveAmortizationSchedulePort {

    private final PaymentScheduleRepository repository;

    @Override
    public void saveSchedules(List<AmortizationSchedule> schedules) {
        List<Long> ids = schedules.stream().map(AmortizationSchedule::getId).filter(java.util.Objects::nonNull).toList();
        Map<Long, PaymentSchedule> existing = repository.findAllById(ids).stream()
                .collect(Collectors.toMap(PaymentSchedule::getId, Function.identity()));

        repository.saveAll(schedules.stream().map(s -> {
            PaymentSchedule e = s.getId() == null ? newEntity(s) : existing.get(s.getId());
            e.setPaidAmount(s.getPaidAmount());
            e.setInterestNotCharged(s.getInterestNotCharged());
            e.setPaymentDate(s.getPaymentDate());
            e.setStatus(s.getStatus());
            return e;
        }).toList());
    }

    @Override
    public List<AmortizationSchedule> findByLoanId(Long loanId) {
        return repository.findByLoanIdOrderByPaymentNumberAsc(loanId).stream().map(AmortizationSchedulePersistenceAdapter::toDomain).toList();
    }

    private static PaymentSchedule newEntity(AmortizationSchedule s) {
        PaymentSchedule e = new PaymentSchedule();
        e.setLoanId(s.getLoanId());
        e.setPaymentNumber(s.getInstallmentNumber());
        e.setDueDate(s.getDueDate());
        e.setPrincipalAmount(s.getPrincipalAmount());
        e.setInterestAmount(s.getInterestAmount());
        e.setExpectedAmount(s.getTotalAmount());
        return e;
    }

    public static AmortizationSchedule toDomain(PaymentSchedule e) {
        BigDecimal interest = e.getInterestAmount() != null ? e.getInterestAmount() : BigDecimal.ZERO;
        AmortizationSchedule s = new AmortizationSchedule(e.getLoanId(), e.getPaymentNumber(), e.getDueDate(),
                e.getExpectedAmount().subtract(interest), interest);
        s.setId(e.getId());
        s.setInterestNotCharged(e.getInterestNotCharged());
        s.setPaidAmount(e.getPaidAmount() != null ? e.getPaidAmount() : BigDecimal.ZERO);
        s.setPaymentDate(e.getPaymentDate());
        s.setStatus(e.getStatus());
        s.setBreakdownMissing(e.getInterestAmount() == null);
        return s;
    }
}
