package com.afico.domain.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CollectionPriorityTest {

    @Test
    void loQueVenceHoyNoTieneUrgencia() {
        var priority = CollectionPriority.of(0, 1, null);

        assertThat(priority.score()).isZero();
        assertThat(priority.reasons()).containsExactly("Vence hoy");
    }

    @Test
    void cadaFactorSubeLaPrioridad() {
        int base = CollectionPriority.of(5, 1, 5).score();

        assertThat(CollectionPriority.of(10, 1, 5).score()).isGreaterThan(base);
        assertThat(CollectionPriority.of(5, 3, 5).score()).isGreaterThan(base);
        assertThat(CollectionPriority.of(5, 1, 20).score()).isGreaterThan(base);
        assertThat(CollectionPriority.of(5, 1, null).score()).isGreaterThan(base);
    }

    @Test
    void elPuntajeSeQuedaEntreCeroYCien() {
        assertThat(CollectionPriority.of(400, 90, null).score()).isEqualTo(100);
        assertThat(CollectionPriority.of(1, 0, 0).score()).isBetween(1, 5);
    }

    @Test
    void explicaElMotivo() {
        assertThat(CollectionPriority.of(1, 1, 2).reasons()).containsExactly("1 día de atraso");
        assertThat(CollectionPriority.of(6, 4, null).reasons()).containsExactly(
                "6 días de atraso", "En 2 días pasa a requerir seguimiento", "4 cuotas por cobrar", "No ha hecho ningún pago");
        assertThat(CollectionPriority.of(7, 1, 8).reasons()).containsExactly(
                "7 días de atraso", "Mañana pasa a requerir seguimiento", "8 días sin pagar");
        assertThat(CollectionPriority.of(8, 1, 3).reasons()).containsExactly("8 días de atraso");
    }
}
