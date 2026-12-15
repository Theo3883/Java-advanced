package org.vros.identity.api;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CustomerProfileRequest {
    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 30)
    private String phone;

    @Size(max = 255)
    private String address;

    @NotNull
    @DecimalMin("-90.0")
    @DecimalMax("90.0")
    private Double lat;

    @NotNull
    @DecimalMin("-180.0")
    @DecimalMax("180.0")
    private Double lng;
}
