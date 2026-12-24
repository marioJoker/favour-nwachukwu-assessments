package com.fna.backendtakehome.adapter.in.web;

import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import com.fna.backendtakehome.domain.BlankAuthorException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(BlankAuthorException.class)
    public ProblemDetail handleBlankAuthor(BlankAuthorException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Author name must not be blank.");
    }

    @ExceptionHandler(UpstreamTimeoutException.class)
    public ProblemDetail handleUpstreamTimeout(UpstreamTimeoutException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.GATEWAY_TIMEOUT, "The upstream service did not respond in time.");
    }

    @ExceptionHandler(UpstreamException.class)
    public ProblemDetail handleUpstreamFailure(UpstreamException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "The upstream service failed.");
    }
}
