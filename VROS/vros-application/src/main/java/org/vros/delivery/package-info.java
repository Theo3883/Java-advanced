@ApplicationModule(
        displayName = "Delivery",
        allowedDependencies = {"customer :: api", "fleet :: api"})
package org.vros.delivery;

import org.springframework.modulith.ApplicationModule;
