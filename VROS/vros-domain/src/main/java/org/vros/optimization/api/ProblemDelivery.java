package org.vros.optimization.api;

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
