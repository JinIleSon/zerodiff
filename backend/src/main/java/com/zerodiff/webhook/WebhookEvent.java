package com.zerodiff.webhook;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String dedupKey;
    private String eventType;
    private String orderId;
    private String paymentKey;
    private String payload;

    @Enumerated(EnumType.STRING)
    private WebhookStatus status;

    private int attempts;
    private String lastError;
    private Instant receivedAt;
    private Instant processedAt;

    void processed() {
        this.status = WebhookStatus.PROCESSED;
        this.attempts++;
        this.processedAt = Instant.now();
        this.lastError = null;
    }

    void ignored(String reason) {
        this.status = WebhookStatus.IGNORED;
        this.attempts++;
        this.processedAt = Instant.now();
        this.lastError = reason;
    }

    void failed(String error) {
        this.status = WebhookStatus.FAILED;
        this.attempts++;
        this.lastError = error == null ? null : error.substring(0, Math.min(500, error.length()));
    }
}
