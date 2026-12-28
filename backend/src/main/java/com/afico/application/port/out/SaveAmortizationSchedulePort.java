package com.afico.application.port.out;

import com.afico.domain.model.AmortizationSchedule;

import java.util.List;

/**
 * Output Port: Save Amortization Schedule
 */
public interface SaveAmortizationSchedulePort {

    void saveSchedules(List<AmortizationSchedule> schedules);

    List<AmortizationSchedule> findByLoanId(Long loanId);
}
