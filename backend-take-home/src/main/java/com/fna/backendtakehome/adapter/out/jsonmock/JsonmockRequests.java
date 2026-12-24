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

    static <T extends JsonmockEnvelope> T get(RestClient restClient, Class<T> responseType,
                                              String uriTemplate, Object... uriVariables) {
        T response = exchange(restClient, responseType, uriTemplate, uriVariables);
        if (response == null) {
            throw new UpstreamException("Empty response body from " + uriTemplate);
        }
        if (response.error() != null) {
            throw new UpstreamException("Error body from " + uriTemplate + ": " + response.error());
        }
        if (response.data() == null) {
            throw new UpstreamException("Missing data field in response from " + uriTemplate);
        }
        return response;
    }

    private static <T> T exchange(RestClient restClient, Class<T> responseType,
                                  String uriTemplate, Object... uriVariables) {
        try {
            return restClient.get()
                    .uri(uriTemplate, uriVariables)
                    .retrieve()
                    .body(responseType);
        } catch (ResourceAccessException e) {
            if (e.getCause() instanceof SocketTimeoutException) {
                throw new UpstreamTimeoutException("Timed out calling " + uriTemplate, e);
            }
            throw new UpstreamException("Could not reach " + uriTemplate, e);
        } catch (RestClientException e) {
            throw new UpstreamException("Request to " + uriTemplate + " failed", e);
        }
    }
}
