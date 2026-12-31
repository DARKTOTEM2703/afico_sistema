package com.afico.domain.service;

import com.afico.domain.exception.BusinessRuleException;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.model.Loan;
import com.afico.domain.model.MoratoryTerms;
import com.afico.domain.model.MoratoryTimeline;
import com.afico.domain.model.MoratoryTerms.RatePeriod;
import com.afico.domain.model.MoratoryTerms.Rounding;
import com.afico.domain.model.Movement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static com.afico.domain.model.Movement.Allocation;
import static com.afico.domain.model.Movement.Concept;
import static com.afico.domain.model.Movement.Kind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Política de pagos con fechas fijas. Préstamo de ejemplo: 4 cuotas semanales de $300 ($250 de capital y
 * $50 de interés) que vencen el 2, 9, 16 y 23 de marzo de 2026. Total $1,200.
 */
class LoanLedgerTest {

    private static final LocalDate DUE_1 = LocalDate.of(2026, 3, 2);
    private static final MoratoryTerms NONE = MoratoryTerms.NONE;
    /** 36 % anual sobre 360 días: 0.1 % diario, $0.25 por día sobre $250. */
    private static final MoratoryTerms DAILY_TENTH = terms("36", RatePeriod.ANNUAL, 360, Rounding.HALF_UP);

    private final Loan loan = loan();
    private final List<Movement> history = new ArrayList<>();
    private long nextPayment = 1;

    // ==================== Casos 1 a 5: distribución ====================

    @Test
    void caso01_cuotaCompletaEnSuFecha() {
        pay("300", DUE_1, NONE);

        assertThat(installment(1).getStatus()).isEqualTo("PAID");
        assertThat(applied(1L, Concept.INTEREST)).isEqualByComparingTo("50");
        assertThat(applied(1L, Concept.PRINCIPAL)).isEqualByComparingTo("250");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("900");
        assertThat(loan.getNextPaymentDate()).isEqualTo(DUE_1.plusWeeks(1));
    }

    @Test
    void caso02_pagoParcialVaALaCuotaMasAntiguaPrimeroInteresLuegoCapital() {
        pay("100", DUE_1.plusDays(8), NONE); // ya vencieron las cuotas 1 y 2

        assertThat(installment(1).getPaidAmount()).isEqualByComparingTo("100");
        assertThat(installment(1).getStatus()).isEqualTo("PARTIAL");
        assertThat(installment(2).getPaidAmount()).isEqualByComparingTo("0");
        assertThat(applied(1L, Concept.INTEREST)).isEqualByComparingTo("50");
        assertThat(applied(1L, Concept.PRINCIPAL)).isEqualByComparingTo("50");
        assertThat(loan.getNextPaymentDate()).isEqualTo(DUE_1);
    }

    @Test
    void caso03_unPagoCubreVariasCuotasYElRestoSigueALaSiguiente() {
        pay("700", DUE_1.plusWeeks(2), NONE);

        assertThat(installment(1).getStatus()).isEqualTo("PAID");
        assertThat(installment(2).getStatus()).isEqualTo("PAID");
        assertThat(installment(3).getPaidAmount()).isEqualByComparingTo("100");
        assertThat(installment(3).getStatus()).isEqualTo("PARTIAL");
        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo("0");
    }

    @Test
    void caso04_elExcedenteQuedaComoSaldoAFavorSinPagarCuotasFuturas() {
        pay("400", DUE_1, NONE);

        assertThat(installment(1).getStatus()).isEqualTo("PAID");
        assertThat(installment(2).getPaidAmount()).isEqualByComparingTo("0");
        assertThat(installment(2).getStatus()).isEqualTo("PENDING");
        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo("100");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("800");
        // No hay reducción de capital: el calendario y el interés futuro siguen iguales
        assertThat(installment(4).getPrincipalAmount()).isEqualByComparingTo("250");
        assertThat(installment(4).getInterestAmount()).isEqualByComparingTo("50");
        assertThat(installment(2).getDueDate()).isEqualTo(DUE_1.plusWeeks(1));
    }

    @Test
    void caso05_elSaldoAFavorSeAplicaElDiaQueVenceLaCuotaYNoAntes() {
        pay("400", DUE_1, NONE);

        ledger(DAILY_TENTH, DUE_1.plusDays(6)).applyDueAdvance(DUE_1.plusDays(6));
        assertThat(installment(2).getPaidAmount()).isEqualByComparingTo("0");

        run(DAILY_TENTH, DUE_1.plusDays(20), l -> l.applyDueAdvance(DUE_1.plusDays(20)));
        assertThat(installment(2).getPaidAmount()).isEqualByComparingTo("100");
        Movement used = history.get(history.size() - 1);
        assertThat(used.allocation()).isEqualTo(Allocation.ADVANCE);
        assertThat(used.paymentId()).isEqualTo(1L);
        assertThat(used.date()).isEqualTo(DUE_1.plusWeeks(1)); // con fecha del vencimiento: sin mora por esos $100
        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo("0");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("800"); // ya contaba: no cambia dos veces
        assertThat(history).filteredOn(m -> m.kind() == Kind.RECEIPT).hasSize(1); // el dinero entró una sola vez
    }

    // ==================== Casos 6 a 9: mora ====================

    @Test
    void caso06_cadaContratoTieneSuPropiaMora() {
        LocalDate tenDaysLate = DUE_1.plusDays(10);
        // La cuota 2 lleva 3 días: se suma a la cuota 1, que lleva 10
        assertThat(ledger(DAILY_TENTH, tenDaysLate).moratoryDue(tenDaysLate)).isEqualByComparingTo("3.25");
        assertThat(ledger(terms("4.5", RatePeriod.MONTHLY, 30, Rounding.HALF_UP), tenDaysLate)
                .moratoryDue(tenDaysLate)).isEqualByComparingTo("4.88"); // 3.75 + 1.13
        assertThat(ledger(terms("0.2", RatePeriod.DAILY, null, Rounding.HALF_UP), tenDaysLate)
                .moratoryDue(tenDaysLate)).isEqualByComparingTo("6.50");
    }

    @Test
    void caso06b_laBaseEsSoloElCapitalVencidoNuncaElInteresNiLaMora() {
        LocalDate day = DUE_1.plusDays(4);
        var accrual = MoratoryInterest.accrued(installment(1), history, DAILY_TENTH, day);

        assertThat(accrual.segments()).singleElement().satisfies(s -> {
            assertThat(s.principal()).isEqualByComparingTo("250"); // no 300
            assertThat(s.days()).isEqualTo(4);
            assertThat(s.from()).isEqualTo(DUE_1.plusDays(1));
            assertThat(s.to()).isEqualTo(day);
        });
        assertThat(accrual.total()).isEqualByComparingTo("1.00");
    }

    @Test
    void caso07_alAbonarCapitalVencidoLaMoraSiguienteSeCalculaSobreLoQueQueda() {
        LocalDate fiveLate = DUE_1.plusDays(5);
        pay("151.25", fiveLate, DAILY_TENTH);

        assertThat(applied(1L, Concept.INTEREST)).isEqualByComparingTo("50");
        assertThat(applied(1L, Concept.MORATORY)).isEqualByComparingTo("1.25");
        assertThat(applied(1L, Concept.PRINCIPAL)).isEqualByComparingTo("100");

        LocalDate later = DUE_1.plusDays(6).plusDays(4); // 12 de marzo
        var accrual = MoratoryInterest.accrued(installment(1), history, DAILY_TENTH, later);
        assertThat(accrual.segments()).extracting(MoratoryInterest.Segment::principal)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("250"), new BigDecimal("150"));
        assertThat(accrual.total()).isEqualByComparingTo("2.00"); // 5 días × 0.25 + 5 días × 0.15
        assertThat(MoratoryInterest.due(installment(1), history, DAILY_TENTH, later)).isEqualByComparingTo("0.75");
    }

    @Test
    void caso08_sinCondicionesCompletasNoSeCobraMora() {
        LocalDate late = DUE_1.plusDays(30);
        MoratoryTerms onlyRate = new MoratoryTerms(1L, new BigDecimal("36"), null, null, null, null, null);

        assertThat(ledger(NONE, late).moratoryDue(late)).isEqualByComparingTo("0");
        assertThat(ledger(onlyRate, late).moratoryDue(late)).isEqualByComparingTo("0");
        assertThat(onlyRate.missing()).contains("referencia del contrato", "base de días", "regla de redondeo",
                "fecha desde la que se cobra", "tipo de tasa (anual, mensual o diaria)");

        pay("300", late, onlyRate);
        assertThat(applied(1L, Concept.MORATORY)).isEqualByComparingTo("0");
        assertThat(installment(1).getStatus()).isEqualTo("PAID");
    }

    @Test
    void caso09_redondeoYLimitesDeFecha() {
        // El día del vencimiento no hay mora; el día siguiente es un día
        assertThat(accrued(DAILY_TENTH, DUE_1)).isEqualByComparingTo("0");
        assertThat(accrued(DAILY_TENTH, DUE_1.plusDays(1))).isEqualByComparingTo("0.25");

        // 18 % anual base 360 sobre $250 = $0.125 por día
        LocalDate one = DUE_1.plusDays(1);
        assertThat(accrued(terms("18", RatePeriod.ANNUAL, 360, Rounding.HALF_UP), one)).isEqualByComparingTo("0.13");
        assertThat(accrued(terms("18", RatePeriod.ANNUAL, 360, Rounding.HALF_EVEN), one)).isEqualByComparingTo("0.12");
        assertThat(accrued(terms("18", RatePeriod.ANNUAL, 360, Rounding.DOWN), one)).isEqualByComparingTo("0.12");
        // Se redondea el acumulado (0.375), no cada día (0.13 × 3)
        assertThat(accrued(terms("18", RatePeriod.ANNUAL, 360, Rounding.HALF_UP), DUE_1.plusDays(3)))
                .isEqualByComparingTo("0.38");
        // La base de días cambia el resultado: 36 % en 365 días
        assertThat(accrued(terms("36", RatePeriod.ANNUAL, 365, Rounding.HALF_UP), DUE_1.plusDays(10)))
                .isEqualByComparingTo("2.47");
        // La mora empieza donde diga la oficina: nada antes de esa fecha
        MoratoryTerms fromFifth = new MoratoryTerms(1L, new BigDecimal("36"), RatePeriod.ANNUAL, 360,
                Rounding.HALF_UP, DUE_1.plusDays(5), "Contrato de ejemplo");
        assertThat(accrued(fromFifth, DUE_1.plusDays(5))).isEqualByComparingTo("0.25");
    }

    // ==================== Casos 17 y 20 ====================

    @Test
    void caso17_liquidacionAnticipadaCubreTodoComoPagoAnticipado() {
        pay("300", DUE_1, NONE);
        pay("900", DUE_1.plusDays(1), NONE);

        assertThat(loan.getStatus()).isEqualTo("PAID");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("0");
        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo("0");
        assertThat(loan.getNextPaymentDate()).isNull();
        assertThat(history).filteredOn(m -> Long.valueOf(2).equals(m.paymentId()) && m.concept() != null)
                .isNotEmpty().allMatch(m -> m.allocation() == Allocation.PREPAYMENT);
    }

    @Test
    void caso17b_elSaldoAFavorMasUnPagoNuevoLiquidaYLoQueSobraQuedaPorDevolver() {
        pay("400", DUE_1, NONE);
        LoanLedger last = pay("850", DUE_1.plusDays(1), NONE);

        assertThat(loan.getStatus()).isEqualTo("PAID");
        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo("50");
        assertThat(last.surplus()).isEqualByComparingTo("50");
    }

    @Test
    void caso20_elSaldoSeReconstruyeDesdeElHistorialDespuesDeVariasOperaciones() {
        pay("100", DUE_1.plusDays(3), DAILY_TENTH);
        pay("650", DUE_1.plusDays(8), DAILY_TENTH);
        run(DAILY_TENTH, DUE_1.plusDays(9),
                l -> l.refund(1L, new BigDecimal("60"), BigDecimal.ZERO, 7L, DUE_1.plusDays(9)));
        run(DAILY_TENTH, DUE_1.plusDays(30), l -> l.applyDueAdvance(DUE_1.plusDays(30)));

        BigDecimal pendingTotal = loan.getSchedule().stream()
                .map(i -> i.getTotalAmount().subtract(i.getPaidAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credit = ledger(DAILY_TENTH, DUE_1.plusDays(30)).unusedByPayment().values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal rebuilt = total(Concept.INTEREST).add(total(Concept.PRINCIPAL)).add(credit.min(pendingTotal));

        assertThat(loan.getAdvanceAmount()).isEqualByComparingTo(credit);
        assertThat(loan.getTotalPaid()).isEqualByComparingTo(rebuilt);
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo(new BigDecimal("1200").subtract(rebuilt));
        for (AmortizationSchedule i : loan.getSchedule()) {
            BigDecimal fromHistory = history.stream()
                    .filter(m -> Integer.valueOf(i.getInstallmentNumber()).equals(m.installment())
                            && m.concept() != Concept.MORATORY)
                    .map(Movement::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertThat(fromHistory).isEqualByComparingTo(i.getPaidAmount());
        }
        // Al reabrirse la cuota 1 por la devolución, el saldo a favor la vuelve a cubrir ese mismo día
        assertThat(installment(1).getStatus()).isEqualTo("PAID");
        // Cada peso recibido está en cuotas, mora, saldo a favor o devuelto
        BigDecimal accounted = total(Concept.INTEREST).add(total(Concept.PRINCIPAL)).add(total(Concept.MORATORY))
                .add(credit).add(new BigDecimal("60"));
        assertThat(accounted).isEqualByComparingTo("750");
    }

    @Test
    void devolverUnPagoDeshaceSoloLoQueEsePagoCubrioSinMoraRetroactiva() {
        pay("300", DUE_1, DAILY_TENTH);
        pay("300", DUE_1.plusWeeks(1), DAILY_TENTH);

        run(DAILY_TENTH, DUE_1.plusDays(12),
                l -> l.refund(1L, new BigDecimal("300"), BigDecimal.ZERO, 3L, DUE_1.plusDays(12)));

        assertThat(installment(1).getPaidAmount()).isEqualByComparingTo("0");
        assertThat(installment(2).getStatus()).isEqualTo("PAID");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("900");
        // La mora corre desde la devolución, no desde el vencimiento original
        assertThat(ledger(DAILY_TENTH, DUE_1.plusDays(12)).moratoryDue(DUE_1.plusDays(12)))
                .isEqualByComparingTo("0");
        assertThat(ledger(DAILY_TENTH, DUE_1.plusDays(14)).moratoryDue(DUE_1.plusDays(14)))
                .isEqualByComparingTo("0.50");
    }

    // ==================== Condiciones con fecha efectiva ====================

    @Test
    void cadaDiaSeCalculaConLasCondicionesQueRegianEntonces() {
        MoratoryTerms doubled = new MoratoryTerms(2L, new BigDecimal("72"), RatePeriod.ANNUAL, 360,
                Rounding.HALF_UP, LocalDate.of(2026, 1, 1), "contrato", DUE_1.plusDays(11));
        MoratoryTimeline timeline = new MoratoryTimeline(List.of(DAILY_TENTH, doubled));

        var accrual = MoratoryInterest.accrued(installment(1), history, timeline, DUE_1.plusDays(20));

        // 10 días a $0.25 y 10 días a $0.50
        assertThat(accrual.total()).isEqualByComparingTo("7.50");
        assertThat(accrual.segments()).extracting(MoratoryInterest.Segment::days).containsExactly(10, 10);
    }

    // ==================== Reembolsos de pagos anteriores al historial (V17) ====================

    private static final long OLD_PAYMENT = 99L;

    @Test
    void reembolsarUnPagoAnteriorYLuegoUnoNuevoNoDejaNadaAbonado() {
        openedBefore(1, "50", "250");
        pay("300", DUE_1.plusWeeks(1), NONE); // cubre la cuota 2

        refund(OLD_PAYMENT, "300", "300");

        assertThat(installment(1).getPaidAmount()).isEqualByComparingTo("0");
        assertThat(installment(2).getStatus()).isEqualTo("PAID"); // lo del pago nuevo no se toca
        refund(1L, "300", "0");
        assertNothingPaid();
    }

    @Test
    void enElOrdenContrarioTambienQuedaEnCero() {
        openedBefore(1, "50", "250");
        pay("300", DUE_1.plusWeeks(1), NONE);

        refund(1L, "300", "0");
        refund(OLD_PAYMENT, "300", "300");

        assertNothingPaid();
    }

    @Test
    void unaCuotaCompartidaEntreElPagoAnteriorYElNuevoConservaInteresYCapitalCuadrados() {
        openedBefore(1, "50", "100");
        pay("300", DUE_1.plusWeeks(1), NONE); // $150 a la cuota 1 y $150 a la cuota 2

        refund(OLD_PAYMENT, "150", "150");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("900");
        refund(1L, "300", "0");

        assertNothingPaid();
    }

    @Test
    void siUnaDevolucionAnteriorTomoDineroDeOtroPagoElSegundoReembolsoTambienSeQuita() {
        openedBefore(1, "50", "250");
        pay("300", DUE_1.plusWeeks(1), NONE);
        // Como quedaba antes de la corrección: la devolución del pago anterior liberó la cuota del pago nuevo
        history.add(movement(OLD_PAYMENT, Kind.REVERSAL, Concept.INTEREST, 2, "-50"));
        history.add(movement(OLD_PAYMENT, Kind.REVERSAL, Concept.PRINCIPAL, 2, "-250"));
        InstallmentAllocator.revert(List.of(installment(2)), new BigDecimal("300"));
        loan.credit(new BigDecimal("-300"));

        refund(1L, "300", "0");

        assertNothingPaid();
    }

    @Test
    void siNoSeEncuentraElDineroSeRechazaElReembolso() {
        pay("300", DUE_1, NONE); // todo lo abonado es de este pago

        assertThatThrownBy(() -> refund(OLD_PAYMENT, "300", "300"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("conciliación manual");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("900");
    }

    /** Como la apertura de V17: la cuota ya estaba cubierta por un pago sin movimientos propios. */
    private void openedBefore(int number, String interest, String principal) {
        history.add(movement(null, Kind.OPENING, Concept.INTEREST, number, interest));
        history.add(movement(null, Kind.OPENING, Concept.PRINCIPAL, number, principal));
        BigDecimal total = new BigDecimal(interest).add(new BigDecimal(principal));
        InstallmentAllocator.apply(List.of(installment(number)), total, DUE_1);
        loan.credit(total);
    }

    private Movement movement(Long payment, Kind kind, Concept concept, int number, String amount) {
        return new Movement(null, loan.getId(), payment, null, kind, concept, null, number, new BigDecimal(amount),
                DUE_1, null);
    }

    private void refund(long payment, String amount, String appliedWithoutHistory) {
        LocalDate on = DUE_1.plusWeeks(1);
        run(NONE, on, l -> l.refund(payment, new BigDecimal(amount), new BigDecimal(appliedWithoutHistory), 1L, on));
    }

    private void assertNothingPaid() {
        assertThat(loan.getTotalPaid()).isEqualByComparingTo("0");
        assertThat(loan.getOutstandingBalance()).isEqualByComparingTo("1200");
        for (AmortizationSchedule i : loan.getSchedule()) {
            assertThat(i.getPaidAmount()).isEqualByComparingTo("0");
            for (Concept concept : List.of(Concept.INTEREST, Concept.PRINCIPAL)) {
                assertThat(history.stream()
                        .filter(m -> Integer.valueOf(i.getInstallmentNumber()).equals(m.installment())
                                && m.concept() == concept)
                        .map(Movement::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                        .as(concept + " de la cuota " + i.getInstallmentNumber()).isEqualByComparingTo("0");
            }
        }
    }

    // ==================== Apoyo ====================

    private LoanLedger ledger(MoratoryTerms terms, LocalDate today) {
        return new LoanLedger(loan, history, terms, null, today);
    }

    private LoanLedger run(MoratoryTerms terms, LocalDate today, java.util.function.Consumer<LoanLedger> operation) {
        LoanLedger ledger = ledger(terms, today);
        operation.accept(ledger);
        history.addAll(ledger.added());
        return ledger;
    }

    private LoanLedger pay(String amount, LocalDate on, MoratoryTerms terms) {
        long id = nextPayment++;
        return run(terms, on, l -> l.receive(id, new BigDecimal(amount).setScale(2), on));
    }

    private BigDecimal accrued(MoratoryTerms terms, LocalDate on) {
        return MoratoryInterest.accrued(installment(1), history, terms, on).total();
    }

    private AmortizationSchedule installment(int number) {
        return loan.getSchedule().get(number - 1);
    }

    private BigDecimal applied(Long paymentId, Concept concept) {
        return history.stream().filter(m -> paymentId.equals(m.paymentId()) && m.concept() == concept)
                .map(Movement::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal total(Concept concept) {
        return history.stream().filter(m -> m.concept() == concept)
                .map(Movement::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static MoratoryTerms terms(String rate, RatePeriod period, Integer basis, Rounding rounding) {
        return new MoratoryTerms(1L, new BigDecimal(rate), period, basis, rounding, LocalDate.of(2026, 1, 1),
                "Contrato de ejemplo");
    }

    private static Loan loan() {
        Loan loan = new Loan(1L, new BigDecimal("1000"), new BigDecimal("20"), "WEEKLY", 4, DUE_1.minusWeeks(1));
        loan.setId(1L);
        loan.setStatus("ACTIVE");
        loan.setTotalPaid(new BigDecimal("0.00"));
        loan.setOutstandingBalance(new BigDecimal("1200.00"));
        List<AmortizationSchedule> schedule = new ArrayList<>();
        for (int number = 1; number <= 4; number++) {
            AmortizationSchedule installment = new AmortizationSchedule();
            installment.setLoanId(1L);
            installment.setInstallmentNumber(number);
            installment.setDueDate(DUE_1.plusWeeks(number - 1));
            installment.setPrincipalAmount(new BigDecimal("250.00"));
            installment.setInterestAmount(new BigDecimal("50.00"));
            installment.setTotalAmount(new BigDecimal("300.00"));
            installment.setPaidAmount(new BigDecimal("0.00"));
            installment.setStatus("PENDING");
            schedule.add(installment);
        }
        loan.setSchedule(schedule);
        return loan;
    }
}
