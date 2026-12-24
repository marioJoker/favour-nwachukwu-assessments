package com.fna.backendtakehome.application.port.out;

public class UpstreamTimeoutException extends UpstreamException {

    public UpstreamTimeoutException() {
    }

    public UpstreamTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
