package com.afico.infrastructure.application.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * Response para la ruta diaria del cobrador
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DailyRouteResponse {
    
    private boolean success;
    private String message;
    private RouteData data;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RouteData {
        private LocalDate date;
        private double totalToCollect;
        private int totalClients;
        private int overdueClients;
        private List<ClientStop> clients;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClientStop {
        private String id;
        private String loanId;
        private String clientName;
        private String address;
        private String phone;
        private double amountToCollect;
        private String status; // "AL_CORRIENTE", "ATRASADO", "MUY_ATRASADO"
        private int daysOverdue;
        private GpsCoordinates location;
        private String qrCode; // QR único del cliente para este pago
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GpsCoordinates {
        private double latitude;
        private double longitude;
    }
}
