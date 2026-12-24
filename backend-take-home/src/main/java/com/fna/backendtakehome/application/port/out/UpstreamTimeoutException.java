package com.fna.backendtakehome.application.port.out;

public class UpstreamTimeoutException extends UpstreamException {

    public UpstreamTimeoutException(String message) {
        super(message);
    }

    public UpstreamTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
