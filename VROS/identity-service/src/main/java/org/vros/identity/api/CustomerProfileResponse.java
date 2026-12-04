package org.vros.identity.api;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerProfileResponse {
    private Long id;
    private String name;
    private String email;
    private String phone;
    private String address;
    private Double lat;
    private Double lng;
    private Long userId;
    private String userSubject;
}
