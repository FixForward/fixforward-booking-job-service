package com.fixforward.bookingjob.booking;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Resolves provider ownership through Provider Service using the caller's signed bearer token. */
@Component
public class ProviderIdentityClient {
    private final RestClient restClient;

    public ProviderIdentityClient(
            RestClient.Builder builder,
            @Value("${PROVIDER_SERVICE_URL:http://localhost:8083}") String providerServiceUrl) {
        this.restClient = builder.baseUrl(providerServiceUrl).build();
    }

    public UUID getProviderId(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new IllegalArgumentException("A bearer access token is required");
        }
        ProviderIdentityResponse response = restClient.get()
                .uri("/api/providers/me")
                .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                .retrieve()
                .body(ProviderIdentityResponse.class);
        if (response == null || response.providerId() == null) {
            throw new IllegalStateException("Provider Service did not return a provider profile ID");
        }
        return response.providerId();
    }

    public record ProviderIdentityResponse(UUID providerId) {}
}
