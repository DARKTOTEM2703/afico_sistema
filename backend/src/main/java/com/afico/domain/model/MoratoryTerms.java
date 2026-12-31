package com.afico.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Condiciones del interés moratorio tal como las fija el contrato de UN préstamo.
 * Ningún dato tiene valor por defecto: mientras falte uno, no se calcula ni se cobra mora.
 */
public record MoratoryTerms(Long id, BigDecimal rate, RatePeriod ratePeriod, Integer dayBasis, Rounding rounding,
                            LocalDate accrualStart, String contractReference, LocalDate effectiveFrom) {

    public enum RatePeriod { ANNUAL, MONTHLY, DAILY }

    /** Se redondea una sola vez, sobre el acumulado de cada cuota. */
    public enum Rounding {
        HALF_UP(RoundingMode.HALF_UP), HALF_EVEN(RoundingMode.HALF_EVEN), DOWN(RoundingMode.DOWN);

        private final RoundingMode mode;

        Rounding(RoundingMode mode) {
            this.mode = mode;
        }

        public RoundingMode mode() {
            return mode;
        }
    }

    public static final MoratoryTerms NONE = new MoratoryTerms(null, null, null, null, null, null, null);

    /** Sin fecha efectiva: rigen desde siempre. */
    public MoratoryTerms(Long id, BigDecimal rate, RatePeriod ratePeriod, Integer dayBasis, Rounding rounding,
                         LocalDate accrualStart, String contractReference) {
        this(id, rate, ratePeriod, dayBasis, rounding, accrualStart, contractReference, null);
    }

    public MoratoryTerms {
        if (rate != null && rate.signum() < 0) {
            throw new IllegalArgumentException("La tasa moratoria no puede ser negativa");
        }
        if (dayBasis != null && ratePeriod != null && !validBasis(ratePeriod, dayBasis)) {
            throw new IllegalArgumentException("La base de días no corresponde al tipo de tasa: anual 360 o 365, "
                    + "mensual 30, diaria sin base");
        }
    }

    private static boolean validBasis(RatePeriod period, int basis) {
        return switch (period) {
            case ANNUAL -> basis == 360 || basis == 365;
            case MONTHLY -> basis == 30;
            case DAILY -> false;
        };
    }

    /** Datos que la oficina todavía tiene que sacar del contrato. Con tasa 0 basta la referencia. */
    public List<String> missing() {
        List<String> missing = new ArrayList<>();
        if (contractReference == null || contractReference.isBlank()) {
            missing.add("referencia del contrato");
        }
        if (rate == null) {
            missing.add("tasa moratoria");
        }
        if (rate == null || rate.signum() > 0) {
            if (ratePeriod == null) {
                missing.add("tipo de tasa (anual, mensual o diaria)");
            }
            if (dayBasis == null && ratePeriod != RatePeriod.DAILY) {
                missing.add("base de días");
            }
            if (rounding == null) {
                missing.add("regla de redondeo");
            }
            if (accrualStart == null) {
                missing.add("fecha desde la que se cobra");
            }
        }
        return missing;
    }

    public boolean complete() {
        return missing().isEmpty();
    }

    public boolean charges() {
        return complete() && rate.signum() > 0;
    }
}
