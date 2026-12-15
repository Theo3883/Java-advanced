package org.vros.distance.service;

import org.vros.distance.domain.FaultMode;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "vros.distance.fault")
public class DistanceFaultProperties {

    /** Delay used by the {@link FaultMode#SLOW} mode when no explicit delay is configured. */
    private long slowDelayMs = 1500;
}
