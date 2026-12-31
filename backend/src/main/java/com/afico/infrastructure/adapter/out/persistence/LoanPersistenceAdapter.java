package com.afico.infrastructure.adapter.out.persistence;

import com.afico.application.port.out.BusinessCalendar;
import com.afico.application.port.out.SaveAmortizationSchedulePort;
import com.afico.application.port.out.SaveLoanPort;
import com.afico.domain.exception.ResourceNotFoundException;
import com.afico.domain.model.Loan;
import com.afico.domain.service.Amortization;
import com.afico.domain.service.DelinquencyPolicy;
import com.afico.infrastructure.adapter.out.persistence.repository.UserRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.ClientRepository;
import com.afico.infrastructure.adapter.out.persistence.repository.LoanRepository;
import com.afico.infrastructure.service.DelinquencyRanges;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class LoanPersistenceAdapter implements SaveLoanPort {

    private final LoanRepository repository;
    private final ClientRepository clientRepository;
    private final UserRepository userRepository;
    private final SaveAmortizationSchedulePort schedulePort;
    private final BusinessCalendar calendar;
    private final DelinquencyRanges ranges;

    @Override
    public Loan saveLoan(Loan loan) {
        var entity = loan.getId() == null ? newEntity(loan) : repository.findById(loan.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Préstamo no encontrado: " + loan.getId()));

        // Solo lo que cambia durante la vida del préstamo; las condiciones pactadas no se reescriben
        entity.setPaidAmount(loan.getTotalPaid());
        entity.setBalance(loan.getOutstandingBalance());
        entity.setAdvanceAmount(loan.getAdvanceAmount());
        entity.setInterestNotCharged(loan.getInterestNotCharged());
        entity.setStatus(loan.getStatus());
        entity.setLastPaymentDate(loan.getLastPaymentDate());
        entity.setNextPaymentDate(loan.getNextPaymentDate());
        int daysOverdue = DelinquencyPolicy.daysOverdue(loan.getStatus(), loan.getNextPaymentDate(),
                entity.getDueDate(), loan.getOutstandingBalance(), calendar.today());
        entity.setDaysOverdue(daysOverdue);
        entity.setPaymentStatus(DelinquencyPolicy.levelFor(loan.getStatus(), daysOverdue, ranges.current()));
        entity.setCollector(loan.getCollectorId() == null ? null
                : userRepository.getReferenceById(loan.getCollectorId()));

        entity = repository.save(entity);
        loan.setId(entity.getId());
        loan.setLoanCode(entity.getLoanCode());
        return loan;
    }

    @Override
    public Optional<Loan> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Loan> findByIdForUpdate(Long id) {
        return repository.findByIdForUpdate(id).map(entity -> {
            Loan loan = toDomain(entity);
            loan.setSchedule(schedulePort.findByLoanId(id));
            return loan;
        });
    }

    @Override
    public List<Loan> findByClientId(Long clientId) {
        return repository.findByClientIdOrderByCreatedAtDesc(clientId).stream().map(this::toDomain).toList();
    }

    private com.afico.infrastructure.adapter.out.persistence.entity.Loan newEntity(Loan loan) {
        return com.afico.infrastructure.adapter.out.persistence.entity.Loan.builder()
                .loanCode("LOAN" + repository.nextLoanNumber())
                .client(clientRepository.getReferenceById(loan.getClientId()))
                .amount(loan.getPrincipalAmount())
                .interestRate(loan.getInterestRate())
                .totalAmount(loan.getTotalPayableAmount())
                .paymentFrequency(loan.getFrequency())
                .interestMethod(loan.getInterestMethod().name())
                .termMonths(loan.getTermMonths())
                .grantedOn(loan.getGrantedOn())
                .paymentAmount(loan.getInstallmentAmount())
                .numberOfInstallments(loan.getNumberOfInstallments())
                .startDate(loan.getStartDate())
                .dueDate(loan.getEndDate() != null ? loan.getEndDate() : loan.getStartDate())
                .endDate(loan.getEndDate())
                .previousLoanId(loan.getPreviousLoanId())
                .rolloverBalance(loan.getRolloverBalance())
                .rolloverDate(loan.getRolloverDate())
                .build();
    }

    private Loan toDomain(com.afico.infrastructure.adapter.out.persistence.entity.Loan e) {
        Loan loan = new Loan(e.getClient().getId(), e.getAmount(), e.getInterestRate(), e.getPaymentFrequency(),
                e.getNumberOfInstallments() != null ? e.getNumberOfInstallments() : 1, e.getStartDate());
        loan.setInterestMethod(Amortization.Method.valueOf(e.getInterestMethod()));
        loan.setTermMonths(e.getTermMonths());
        loan.setGrantedOn(e.getGrantedOn());
        loan.setDueDate(e.getDueDate());
        loan.setId(e.getId());
        loan.setLoanCode(e.getLoanCode());
        loan.setStatus(e.getStatus());
        loan.setEndDate(e.getEndDate() != null ? e.getEndDate() : e.getDueDate());
        loan.setPreviousLoanId(e.getPreviousLoanId());
        loan.setRolloverBalance(e.getRolloverBalance());
        loan.setRolloverDate(e.getRolloverDate());
        loan.setOutstandingBalance(e.getBalance());
        loan.setTotalPaid(e.getPaidAmount());
        loan.setAdvanceAmount(e.getAdvanceAmount().setScale(2));
        loan.setInterestNotCharged(e.getInterestNotCharged().setScale(2));
        loan.setLastPaymentDate(e.getLastPaymentDate());
        loan.setNextPaymentDate(e.getNextPaymentDate());
        loan.setCollectorId(e.getCollector() != null ? e.getCollector().getId() : null);
        return loan;
    }
}
