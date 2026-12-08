package com.fixforward.bookingjob.quotation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class QuotationSnapshotClient {
    private final RestClient restClient;
    private final String tokenUri;
    private final String quotationServiceBaseUrl;
    private final String clientId;
    private final String clientSecret;

    public QuotationSnapshotClient(RestClient.Builder builder,
            @Value("${booking.identity.token-uri:http://localhost:8080/oauth2/token}") String tokenUri,
            @Value("${booking.quotation-service.base-url:http://localhost:8085}") String quotationServiceBaseUrl,
            @Value("${booking.oauth2.client-id:}") String clientId,
            @Value("${booking.oauth2.client-secret:}") String clientSecret) {
        this.restClient = builder.build();
        this.tokenUri = tokenUri;
        this.quotationServiceBaseUrl = quotationServiceBaseUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public QuotationAcceptedSnapshot getAcceptedSnapshot(java.util.UUID quotationId) {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new IllegalStateException("Booking OAuth2 client credentials are not configured");
        }
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("scope", "quotation.accepted.read");

        Map<?, ?> tokenResponse = restClient.post().uri(tokenUri)
                .headers(headers -> headers.setBasicAuth(clientId, clientSecret))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        Object rawToken = tokenResponse == null ? null : tokenResponse.get("access_token");
        if (!(rawToken instanceof String accessToken) || accessToken.isBlank()) {
            throw new IllegalStateException("Identity Service did not return an OAuth2 access token");
        }

        return restClient.get()
                .uri(quotationServiceBaseUrl + "/api/v1/internal/quotations/" + quotationId + "/accepted-snapshot")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(QuotationAcceptedSnapshot.class);
    }
}
