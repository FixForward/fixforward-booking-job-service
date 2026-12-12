package com.fixforward.bookingjob.messaging;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/** Retrieves and caches Identity-issued client-credentials tokens per least-privilege scope. */
@Component
public class BookingInternalTokenProvider {
    private final RestClient identity;
    private final String clientId;
    private final String clientSecret;
    private final ConcurrentMap<String, CachedToken> cache = new ConcurrentHashMap<>();

    public BookingInternalTokenProvider(
            @Value("${booking.identity.token-uri}") String tokenUri,
            @Value("${booking.oauth2.client-id}") String clientId,
            @Value("${booking.oauth2.client-secret}") String clientSecret) {
        this.identity = RestClient.builder().baseUrl(tokenUri).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public String token(String scope) {
        CachedToken cached = cache.get(scope);
        if (cached != null && Instant.now().isBefore(cached.expiresAt().minusSeconds(30))) return cached.value();
        if (clientId == null || clientId.isBlank() || clientSecret == null || clientSecret.isBlank())
            throw new IllegalStateException("Booking Service internal OAuth2 credentials are not configured");
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("scope", scope);
        @SuppressWarnings("unchecked")
        Map<String, Object> body = identity.post().contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .headers(h -> h.setBasicAuth(clientId, clientSecret)).body(form).retrieve().body(Map.class);
        if (body == null || !(body.get("access_token") instanceof String value) || value.isBlank())
            throw new IllegalStateException("Identity Service returned no access token");
        long expiresIn = body.get("expires_in") instanceof Number n ? n.longValue() : 300;
        cache.put(scope, new CachedToken(value, Instant.now().plusSeconds(Math.max(1, expiresIn))));
        return value;
    }
    private record CachedToken(String value, Instant expiresAt) { }
}
