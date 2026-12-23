package com.community.lostfound.webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class PickupWebhookListener {
    private static final Logger log = LoggerFactory.getLogger(PickupWebhookListener.class);

    private final String url;
    private final String token;
    private final ObjectMapper mapper;
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    public PickupWebhookListener(@Value("${MAPLE_PICKUP_WEBHOOK_URL:}") String url,
                                 @Value("${MAPLE_PICKUP_WEBHOOK_TOKEN:}") String token,
                                 ObjectMapper mapper) {
        this.token = token.strip();
        this.url = url.strip();
        this.mapper = mapper;
        log.info("Pickup webhook configuration: endpoint {}, authentication {}",
                this.url.isEmpty() ? "missing" : "present",
                this.token.isEmpty() ? "missing" : "present");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(PickupReadyEvent event) {
        log.info("Pickup webhook listener invoked after commit");
        if (url.isEmpty() || token.isEmpty()) {
            return;
        }
        if (event.residentEmail() == null || event.residentEmail().isBlank()) {
            log.info("Pickup webhook skipped: no recipient");
            return;
        }

        try {
            URI endpoint = URI.create(url);
            if (!"https".equalsIgnoreCase(endpoint.getScheme()) || endpoint.getHost() == null
                    || endpoint.getUserInfo() != null || endpoint.getFragment() != null) {
                log.warn("Invalid pickup webhook configuration");
                return;
            }

            var request = HttpRequest.newBuilder(endpoint)
                    .header("Authorization", "Bearer " + token)
                    .timeout(Duration.ofSeconds(3))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(event)))
                    .build();

            // Only the status matters. Do not wait for or log the response body.
            var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    log.info("Pickup webhook delivered (HTTP {})", response.statusCode());
                } else {
                    log.warn("Pickup webhook delivery failed (HTTP {})", response.statusCode());
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Pickup webhook delivery interrupted");
        } catch (IOException | RuntimeException ex) {
            // Exception messages can contain the configured URL.
            log.warn("Pickup webhook delivery failed");
        }
    }
}

