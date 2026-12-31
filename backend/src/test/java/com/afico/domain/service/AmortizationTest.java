package com.afico.domain.service;

import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import com.afico.domain.model.Movement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import static com.afico.domain.service.Amortization.Method.AMORTIZED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cuota fija sobre saldos con tasa anual. */
class AmortizationTest {

    private static final LocalDate SATURDAY = LocalDate.of(2026, 1, 3);

    private static Loan loan(String principal, String rate, String frequency, int installments) {
        Loan loan = new Loan(1L, new BigDecimal(principal), new BigDecimal(rate), frequency, installments, SATURDAY,
                AMORTIZED);
        new LoanService().generateAmortizationSchedule(loan);
        return loan;
    }

    private static BigDecimal sum(List<AmortizationSchedule> schedule,
                                  java.util.function.Function<AmortizationSchedule, BigDecimal> part) {
        return schedule.stream().map(part).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void diezMilAl24PorCientoAnualEnDoceMeses() {
        Loan loan = loan("10000", "24", "MONTHLY", 12);

        assertThat(loan.getInstallmentAmount()).isEqualByComparingTo("945.60");
        assertThat(loan.getTotalInterest()).isEqualByComparingTo("1347.15");
        assertThat(loan.getTotalPayableAmount()).isEqualByComparingTo("11347.15");
        AmortizationSchedule first = loan.getSchedule().get(0);
        assertThat(first.getInterestAmount()).isEqualByComparingTo("200.00");
        assertThat(first.getPrincipalAmount()).isEqualByComparingTo("745.60");
        assertThat(loan.getSchedule().get(11).getTotalAmount()).isEqualByComparingTo("945.55");
    }

    @ParameterizedTest
    @CsvSource({"10000,24,DAILY,26", "3333.33,17.5,WEEKLY,52", "100000,100,BIWEEKLY,104", "500,0,MONTHLY,3",
            "999.99,36,DAILY,78"})
    void elCapitalSeLiquidaCompletoYElInteresNuncaCrece(String principal, String rate, String frequency, int count) {
        Loan loan = loan(principal, rate, frequency, count);
        List<AmortizationSchedule> schedule = loan.getSchedule();

        assertThat(schedule).hasSize(count).noneMatch(i -> i.getDueDate().getDayOfWeek() == DayOfWeek.SUNDAY)
                .allMatch(i -> i.getPrincipalAmount().signum() >= 0 && i.getInterestAmount().signum() >= 0);
        assertThat(sum(schedule, AmortizationSchedule::getPrincipalAmount)).isEqualByComparingTo(principal);
        assertThat(sum(schedule, AmortizationSchedule::getTotalAmount))
                .isEqualByComparingTo(loan.getTotalPayableAmount());
        for (int i = 1; i < schedule.size(); i++) {
            assertThat(schedule.get(i).getInterestAmount())
                    .isLessThanOrEqualTo(schedule.get(i - 1).getInterestAmount());
        }
    }

    @ParameterizedTest
    @CsvSource({"DAILY,1,26", "WEEKLY,1,4", "WEEKLY,3,13", "WEEKLY,12,52", "BIWEEKLY,12,26", "BIWEEKLY,1,2",
            "MONTHLY,6,6"})
    void elPlazoEnMesesDaLasCuotas(String frequency, int months, int installments) {
        assertThat(Amortization.installmentsFor(frequency, months)).isEqualTo(installments);
    }

    @Test
    void unaCuotaFijaQueNoCuadraEnCentavosSeRechaza() {
        assertThatThrownBy(() -> loan("100", "0", "DAILY", 360)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> loan("100000", "100", "BIWEEKLY", 365)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void deshacerUnAdelantoAplicadoEnUnaFechaFuturaDevuelveElSaldoAFavor() {
        Loan loan = loan("1000", "24", "MONTHLY", 3);
        loan.setStatus("ACTIVE");
        var ledger = new LoanLedger(loan, List.of(), com.afico.domain.model.MoratoryTerms.NONE, null, SATURDAY);
        BigDecimal first = loan.getSchedule().get(0).getTotalAmount();
        ledger.receive(1L, first.add(new BigDecimal("50.00")), SATURDAY); // paga la primera y deja $50
        BigDecimal balance = loan.getOutstandingBalance();

        ledger.applyDueAdvance(SATURDAY.plusMonths(1).plusDays(5)); // como si la fecha simulada avanzara
        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo("0");
        ledger.undoAdvanceAfter(SATURDAY);

        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo("50");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo(balance);
        assertThat(loan.getSchedule().get(1).getPaidAmount()).isEqualByComparingTo("0");
        assertThat(loan.getSchedule().get(1).getStatus()).isEqualTo(InstallmentAllocator.PENDING);
        assertThat(loan.getSchedule().get(0).getPaidAmount()).isEqualByComparingTo(first); // el pago se conserva
        assertThat(ledger.movements()).anyMatch(m -> m.kind() == Movement.Kind.REVERSAL);
    }

    @Test
    void elSemaforoRespetaLosRangosCapturados() {
        var ranges = new DelinquencyPolicy.Ranges(3, 10);
        assertThat(DelinquencyPolicy.statusFor(3, ranges)).isEqualTo(DelinquencyPolicy.LATE);
        assertThat(DelinquencyPolicy.statusFor(10, ranges)).isEqualTo(DelinquencyPolicy.VERY_LATE);
        assertThat(DelinquencyPolicy.statusFor(11, ranges)).isEqualTo(DelinquencyPolicy.PROLONGED);
        // Marcado como vencido sin fecha: requiere seguimiento, sin inventar días
        assertThat(DelinquencyPolicy.levelFor("OVERDUE", 0, ranges)).isEqualTo(DelinquencyPolicy.VERY_LATE);
        assertThat(DelinquencyPolicy.daysOverdue("OVERDUE", null, SATURDAY, BigDecimal.TEN, SATURDAY.plusDays(4)))
                .isEqualTo(4);
    }
}
