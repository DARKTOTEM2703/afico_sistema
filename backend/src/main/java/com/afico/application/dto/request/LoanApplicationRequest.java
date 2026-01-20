package com.afico.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoanApplicationRequest {
    // Personal
    private String fullName;
    private String firstName;
    private String lastName;
    private String phone;
    private String rfc;

    // Location
    @NotBlank
    private String address;

    @NotNull
    private Double geoLat;

    @NotNull
    private Double geoLng;

    // Documents (URLs after upload)
    private String ineFrontUrl;
    private String ineBackUrl;
    private String shopPhotoUrl;
    private String proofOfAddressUrl;

    // Loan preferences
    private BigDecimal requestedAmount;
    private String paymentPlan; // 26_DAYS, 52_DAYS, 80_DAYS, OTHER
    private String customPlanDescription;
}
