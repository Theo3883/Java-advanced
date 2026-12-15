package org.vros.fleet.api;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class DriverRequest {
    @NotBlank
    @Size(max = 100)
    private String name;

    @NotBlank
    @Email
    @Size(max = 150)
    private String email;

    @Size(max = 30)
    private String phone;

    private String userSubject;
}
