package com.fna.backendtakehome.application.port.out;

public class UpstreamException extends RuntimeException {

    public UpstreamException() {
    }

    public UpstreamException(String message) {
        super(message);
    }

    public UpstreamException(String message, Throwable cause) {
        super(message, cause);
    }
}
