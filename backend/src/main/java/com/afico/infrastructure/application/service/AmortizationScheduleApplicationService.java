package com.afico.infrastructure.application.service;

import com.afico.domain.model.Loan;
import com.afico.domain.model.AmortizationSchedule;
import com.afico.domain.service.LoanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * AmortizationScheduleApplicationService - Aplicación de casos de uso
 * Maneja la generación y actualización del calendario de pagos
 * 
 * TODO: Integrar con repositorios JPA cuando se refactorice la capa de persistencia
 * 
 * Características:
 * - Genera automáticamente el schedule al crear un préstamo
 * - Calcula cuotas diarias correctamente (monto / número de cuotas)
 * - Salta domingos automáticamente
 * - Actualiza estado de pagos (PENDING, PAID, OVERDUE)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AmortizationScheduleApplicationService {

    private final LoanService loanService;

    /**
     * Genera el calendario de pagos completo para un préstamo
     * TODO: Guardar en BD cuando se refactorice la capa de persistencia
     * 
     * @param loan El préstamo
     * @return Lista de AmortizationSchedule generados
     */
    public List<AmortizationSchedule> generateSchedule(Loan loan) {
        log.info("Generando calendar de pagos para préstamo: {}", loan.getId());

        // Generar el schedule usando el servicio de dominio
        List<AmortizationSchedule> schedule = loanService.generateAmortizationSchedule(loan);

        // TODO: Guardar cada item del schedule en la BD
        // for (AmortizationSchedule item : schedule) {
        //     item.setId(UUID.randomUUID());
        //     amortizationSchedulePersistencePort.save(item);
        // }

        log.info("✅ Schedule generado con {} cuotas para préstamo {}", schedule.size(), loan.getId());
        return schedule;
    }

    /**
     * Marca un pago como completado en el schedule
     * TODO: Actualizar en BD cuando se refactorice la capa de persistencia
     * 
     * @param schedule El schedule actual
     * @param paymentDate Fecha del pago
     * @param amount Monto pagado
     */
    public void markPaymentAsPaid(List<AmortizationSchedule> schedule, LocalDate paymentDate, BigDecimal amount) {
        log.info("Marcando pago como pagado - Fecha: {}, Monto: ${}", paymentDate, amount);

        if (schedule.isEmpty()) {
            log.warn("No schedule items to update");
            return;
        }

        // Buscar la cuota correspondiente a la fecha de pago
        for (AmortizationSchedule item : schedule) {
            if (item.getDueDate().equals(paymentDate) && "PENDING".equals(item.getStatus())) {
                item.setStatus("PAID");
                item.setPaymentDate(paymentDate);
                item.setPaidAmount(amount);
                log.info("✅ Cuota #{} marcada como pagada", item.getInstallmentNumber());
                return;
            }
        }

        // Si no encuentra exactamente la fecha, marca la siguiente cuota pendiente
        for (AmortizationSchedule item : schedule) {
            if (item.getDueDate().isBefore(paymentDate.plusDays(1)) && 
                "PENDING".equals(item.getStatus())) {
                item.setStatus("PAID");
                item.setPaymentDate(paymentDate);
                item.setPaidAmount(amount);
                log.info("✅ Cuota #{} marcada como pagada (fecha aproximada)", item.getInstallmentNumber());
                return;
            }
        }

        log.warn("No pending installment found near payment date: {}", paymentDate);
    }

    /**
     * Obtiene el estado de pago de todas las cuotas de un préstamo
     * TODO: Obtener de BD cuando se refactorice la capa de persistencia
     * 
     * @param schedule El schedule actual
     * @return Lista del schedule con estados actualizados
     */
    public List<AmortizationSchedule> getScheduleStatus(List<AmortizationSchedule> schedule) {
        log.debug("Obteniendo estado del schedule");

        // Actualizar estados de cuotas vencidas
        LocalDate today = LocalDate.now();
        for (AmortizationSchedule item : schedule) {
            if ("PENDING".equals(item.getStatus()) && item.getDueDate().isBefore(today)) {
                item.setStatus("OVERDUE");
            }
        }

        return schedule;
    }

    /**
     * Calcula el total pagado de un schedule
     * 
     * @param schedule El schedule actual
     * @return Total pagado
     */
    public BigDecimal calculateTotalPaid(List<AmortizationSchedule> schedule) {
        return schedule.stream()
            .filter(s -> "PAID".equals(s.getStatus()))
            .map(AmortizationSchedule::getPaidAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Calcula el saldo pendiente de un schedule
     * 
     * @param loan El préstamo
     * @param schedule El schedule actual
     * @return Saldo pendiente
     */
    public BigDecimal calculateRemainingBalance(Loan loan, List<AmortizationSchedule> schedule) {
        BigDecimal totalPaid = calculateTotalPaid(schedule);
        BigDecimal remaining = loan.getPrincipalAmount().subtract(totalPaid);
        return remaining.max(BigDecimal.ZERO); // No negativos
    }
}
