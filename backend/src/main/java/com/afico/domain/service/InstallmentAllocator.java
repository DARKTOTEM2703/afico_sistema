package com.afico.domain.service;

import com.afico.domain.model.AmortizationSchedule;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Reparte pagos entre las cuotas de un préstamo, de la más antigua a la más reciente. */
public final class InstallmentAllocator {

    public static final String PENDING = "PENDING";
    public static final String PARTIAL = "PARTIAL";
    public static final String PAID = "PAID";

    private static final Comparator<AmortizationSchedule> BY_NUMBER =
            Comparator.comparingInt(AmortizationSchedule::getInstallmentNumber);

    private InstallmentAllocator() {
    }

    public static void apply(List<AmortizationSchedule> installments, BigDecimal amount, LocalDate paidOn) {
        BigDecimal remaining = amount;
        for (AmortizationSchedule installment : installments.stream().sorted(BY_NUMBER).toList()) {
            if (remaining.signum() <= 0) {
                return;
            }
            BigDecimal due = installment.getTotalAmount().subtract(installment.getPaidAmount());
            if (due.signum() <= 0) {
                continue;
            }
            BigDecimal portion = remaining.min(due);
            installment.setPaidAmount(installment.getPaidAmount().add(portion));
            updateStatus(installment, paidOn);
            remaining = remaining.subtract(portion);
        }
    }

    /** Operación inversa de {@link #apply}: libera primero las cuotas más recientes. */
    public static void revert(List<AmortizationSchedule> installments, BigDecimal amount) {
        BigDecimal remaining = amount;
        for (AmortizationSchedule installment : installments.stream().sorted(BY_NUMBER.reversed()).toList()) {
            if (remaining.signum() <= 0) {
                return;
            }
            BigDecimal portion = remaining.min(installment.getPaidAmount());
            if (portion.signum() <= 0) {
                continue;
            }
            installment.setPaidAmount(installment.getPaidAmount().subtract(portion));
            updateStatus(installment, null);
            remaining = remaining.subtract(portion);
        }
    }

    public static Optional<LocalDate> nextDueDate(List<AmortizationSchedule> installments) {
        return installments.stream()
                .filter(i -> !PAID.equals(i.getStatus()))
                .min(BY_NUMBER)
                .map(AmortizationSchedule::getDueDate);
    }

    /** Recalcula el estado cuando cambia lo que hay que cubrir de una cuota. */
    public static void refresh(AmortizationSchedule installment, LocalDate paidOn) {
        updateStatus(installment, paidOn);
    }

    private static void updateStatus(AmortizationSchedule installment, LocalDate paidOn) {
        boolean covered = installment.getPaidAmount().compareTo(installment.getTotalAmount()) >= 0;
        if (covered) {
            installment.setStatus(PAID);
            installment.setPaymentDate(paidOn);
        } else {
            installment.setStatus(installment.getPaidAmount().signum() > 0 ? PARTIAL : PENDING);
            installment.setPaymentDate(null);
        }
    }
}
