package com.nova.ai.service;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AiHttpClientFactory {
    private final RestClient.Builder builder;
    private final JdkClientHttpRequestFactory requests;
    private final String internalToken;

    public AiHttpClientFactory(RestClient.Builder builder,
            @Value("${nova.ai.timeout-seconds:40}") int timeoutSeconds,
            @Value("${NOVA_AI_INTERNAL_TOKEN:}") String internalToken) {
        this.internalToken = internalToken;
        Duration timeout = Duration.ofSeconds(Math.max(1, Math.min(60, timeoutSeconds)));
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        this.requests = new JdkClientHttpRequestFactory(http);
        this.requests.setReadTimeout(timeout);
        this.builder = builder;
    }

    private RestClient.Builder authenticated(RestClient.Builder client) {
        if (internalToken != null && internalToken.length() >= 32) {
            client.defaultHeader("Authorization", "Bearer " + internalToken);
        }
        return client;
    }

    public RestClient create(String baseUrl, int timeoutSeconds) {
        Duration timeout = Duration.ofSeconds(Math.max(1, Math.min(30, timeoutSeconds)));
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(timeout);
        return authenticated(builder.clone().requestFactory(factory).baseUrl(baseUrl)).build();
    }

    public RestClient create(String baseUrl) {
        return authenticated(builder.clone().requestFactory(requests).baseUrl(baseUrl)).build();
    }
}
