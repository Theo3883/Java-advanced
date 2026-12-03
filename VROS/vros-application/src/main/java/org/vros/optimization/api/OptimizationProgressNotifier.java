package org.vros.optimization.api;

import org.vros.contracts.optimization.OptimizationProgressEvent;
import org.vros.optimization.api.OptimizationJob;

public interface OptimizationProgressNotifier {

    void notifyProgress(OptimizationProgressEvent event);

    void notifyTerminal(OptimizationJob job);
}
