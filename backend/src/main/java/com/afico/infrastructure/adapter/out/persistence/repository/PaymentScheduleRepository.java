package com.afico.infrastructure.adapter.out.persistence.repository;

import com.afico.infrastructure.adapter.out.persistence.entity.PaymentSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface PaymentScheduleRepository extends JpaRepository<PaymentSchedule, Long> {
    List<PaymentSchedule> findByLoanIdOrderByPaymentNumberAsc(Long loanId);

    List<PaymentSchedule> findByLoanIdInOrderByPaymentNumberAsc(Collection<Long> loanIds);

    /** Lo exigible a la fecha (cuotas vencidas más la del día) por préstamo. */
    @Query("SELECT s.loanId AS loanId, SUM(s.expectedAmount - s.interestNotCharged - COALESCE(s.paidAmount, 0)) AS amount, COUNT(s) AS installments " +
           "FROM PaymentSchedule s WHERE s.loanId IN :loanIds AND s.dueDate <= :until AND s.status <> 'PAID' " +
           "GROUP BY s.loanId")
    List<AmountDue> amountsDue(@Param("loanIds") Collection<Long> loanIds, @Param("until") LocalDate until);

    interface AmountDue {
        Long getLoanId();
        BigDecimal getAmount();
        long getInstallments();
    }
}
