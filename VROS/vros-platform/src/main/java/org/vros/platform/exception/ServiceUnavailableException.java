package org.vros.platform.exception;

public class ServiceUnavailableException extends RuntimeException {

    private final String serviceName;

    public ServiceUnavailableException(String serviceName, Throwable cause) {
        super("Service " + serviceName + " is unavailable: " + rootMessage(cause), cause);
        this.serviceName = serviceName;
    }

    public ServiceUnavailableException(String message) {
        super(message);
        this.serviceName = null;
    }

    public String getServiceName() {
        return serviceName;
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }
}
