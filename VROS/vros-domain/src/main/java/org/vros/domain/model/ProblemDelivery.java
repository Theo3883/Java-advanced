package org.vros.domain.model;

import lombok.*;
import org.vros.shared.model.Coordinates;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProblemDelivery {

    private Long id;
    private Long customerId;
    private int quantity;
    private Coordinates coordinates;
}
