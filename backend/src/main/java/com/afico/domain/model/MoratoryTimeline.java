package com.afico.domain.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Qué condiciones de mora regían cada día. Un cambio aplica desde su fecha efectiva; los días anteriores se siguen
 * calculando con las condiciones de entonces. Entre varias que ya rigen un día, manda la última registrada.
 */
public record MoratoryTimeline(List<MoratoryTerms> registered) {

    public static final MoratoryTimeline NONE = new MoratoryTimeline(List.of());

    public MoratoryTimeline {
        registered = List.copyOf(registered);
    }

    public static MoratoryTimeline of(MoratoryTerms terms) {
        return new MoratoryTimeline(List.of(terms));
    }

    public MoratoryTerms on(LocalDate day) {
        for (int i = registered.size() - 1; i >= 0; i--) {
            MoratoryTerms terms = registered.get(i);
            if (terms.effectiveFrom() == null || !terms.effectiveFrom().isAfter(day)) {
                return terms;
            }
        }
        return MoratoryTerms.NONE;
    }

    /** Días en que puede cambiar el cálculo. */
    public List<LocalDate> boundaries() {
        return registered.stream()
                .flatMap(t -> java.util.stream.Stream.of(t.effectiveFrom(), t.accrualStart()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    public MoratoryTimeline with(MoratoryTerms terms) {
        List<MoratoryTerms> all = new ArrayList<>(registered);
        all.add(terms);
        return new MoratoryTimeline(all);
    }
}
