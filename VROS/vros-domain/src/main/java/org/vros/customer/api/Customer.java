package org.vros.customer.api;

import lombok.*;
import org.vros.shared.model.Person;
import org.vros.shared.model.Coordinates;
import org.vros.identity.api.User;

@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = "user")
public class Customer extends Person {

    private Long id;
    private String address;
    private Coordinates coordinates;
    /** Keycloak-backed identity linked to this customer profile (may be null until first login). */
    private User user;

    @Builder
    public Customer(String name, String email, String phone, String address, Coordinates coordinates) {
        super(name, email, phone);
        this.address = address;
        this.coordinates = coordinates;
    }
}
