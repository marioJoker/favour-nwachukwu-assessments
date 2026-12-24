package com.fna.backendtakehome.adapter.out.jsonmock;

import com.fna.backendtakehome.application.port.out.UpstreamException;
import com.fna.backendtakehome.application.port.out.UpstreamTimeoutException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.SocketTimeoutException;

final class JsonmockRequests {

    private JsonmockRequests() {
    }

    static <T> T get(RestClient restClient, Class<T> responseType, String uriTemplate, Object... uriVariables) {
        try {
            return restClient.get()
                    .uri(uriTemplate, uriVariables)
                    .retrieve()
                    .body(responseType);
        } catch (ResourceAccessException e) {
            if (e.getCause() instanceof SocketTimeoutException) {
                throw new UpstreamTimeoutException();
            }
            throw new UpstreamException();
        } catch (RestClientException e) {
            throw new UpstreamException();
        }
    }
}
