package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LoanMathTest {

    private static final LocalDate SATURDAY = LocalDate.of(2026, 1, 3);
    private final LoanService service = new LoanService();

    private Loan loan(String principal, String rate, String frequency, int installments) {
        Loan loan = new Loan(1L, new BigDecimal(principal), new BigDecimal(rate), frequency, installments, SATURDAY);
        loan.setStatus("ACTIVE");
        service.generateAmortizationSchedule(loan);
        return loan;
    }

    @ParameterizedTest
    @CsvSource({"1000,20,DAILY,7", "3333.33,17.5,DAILY,26", "100,0,WEEKLY,3", "100000,100,WEEKLY,365", "999.99,33.33,BIWEEKLY,11"})
    void lasCuotasSumanExactamenteElTotalYNoCaenEnDomingo(String principal, String rate, String frequency, int count) {
        Loan loan = loan(principal, rate, frequency, count);
        assertThat(loan.getSchedule()).hasSize(count)
                .noneMatch(i -> i.getDueDate().getDayOfWeek() == DayOfWeek.SUNDAY);
        assertThat(sum(loan)).isEqualByComparingTo(loan.getTotalPayableAmount());
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo(loan.getTotalPayableAmount());
        assertThat(loan.getSchedule().stream().map(AmortizationSchedule::getInterestAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(loan.getTotalInterest());
    }

    @Test
    void unPagoCubreLasCuotasMasAntiguasYRevertirloDejaTodoIgual() {
        Loan loan = loan("1000", "20", "DAILY", 6); // cuotas de 200
        InstallmentAllocator.apply(loan.getSchedule(), new BigDecimal("300"), SATURDAY);

        assertThat(loan.getSchedule()).extracting(AmortizationSchedule::getStatus)
                .containsExactly("PAID", "PARTIAL", "PENDING", "PENDING", "PENDING", "PENDING");
        assertThat(InstallmentAllocator.nextDueDate(loan.getSchedule())).contains(LocalDate.of(2026, 1, 5));

        InstallmentAllocator.revert(loan.getSchedule(), new BigDecimal("300"));
        assertThat(loan.getSchedule()).allMatch(i -> i.getStatus().equals("PENDING") && i.getPaidAmount().signum() == 0);
    }

    @ParameterizedTest
    @CsvSource({"0,AL_CORRIENTE", "1,ATRASADO", "7,ATRASADO", "8,MUY_ATRASADO", "30,MUY_ATRASADO", "31,PROLONGADO"})
    void semaforoDeMora(int days, String expected) {
        LocalDate today = LocalDate.of(2026, 1, 20);
        assertThat(DelinquencyPolicy.daysOverdue(today.minusDays(days), today)).isEqualTo(days);
        assertThat(DelinquencyPolicy.statusFor(days, DelinquencyPolicy.Ranges.DEFAULT)).isEqualTo(expected);
    }

    @Test
    void distanciaEntreCoordenadas() {
        assertThat(GeoDistance.meters(20.9674, -89.6237, 20.9674, -89.6237)).isZero();
        // Un grado de latitud mide unos 111.2 km
        assertThat(GeoDistance.meters(20, -89, 21, -89)).isCloseTo(111_195, within(10.0));
    }

    private static BigDecimal sum(Loan loan) {
        return loan.getSchedule().stream().map(AmortizationSchedule::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
