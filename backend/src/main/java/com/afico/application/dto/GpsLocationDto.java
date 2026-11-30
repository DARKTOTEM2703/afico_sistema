package com.afico.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class GpsLocationDto {
    private Double lat;
    private Double lng;
    private String collectorId;
    private LocalDateTime timestamp;
}
