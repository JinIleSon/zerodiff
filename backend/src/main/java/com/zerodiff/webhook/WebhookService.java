package com.zerodiff.webhook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zerodiff.order.OrderNumberGenerator;
import com.zerodiff.payment.Payment;
import com.zerodiff.payment.PaymentEventSource;
import com.zerodiff.payment.PaymentRepository;
import com.zerodiff.payment.PaymentSyncService;
import com.zerodiff.pg.PgClient;
import com.zerodiff.pg.PgPayment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * 토스페이먼츠 웹훅(PAYMENT_STATUS_CHANGED) 처리.
 * <ul>
 *     <li>원문을 먼저 저장하고(중복 본문은 무시) 항상 200을 돌려준다. 처리 실패는 우리 쪽 재시도로 다룬다.</li>
 *     <li>웹훅 본문의 상태를 그대로 믿지 않는다. paymentKey로 PG를 다시 조회해 그 결과로 맞춘다.
 *         순서가 뒤바뀌어 도착하거나 위조된 웹훅이 와도 PG의 현재 상태만 반영된다.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookService {

    static final int MAX_ATTEMPTS = 5;

    private final WebhookEventRepository webhookEventRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentSyncService syncService;
    private final PgClient pgClient;
    private final OrderNumberGenerator orderNumberGenerator;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;

    /** @return 새로 저장한 이벤트 id. 이미 받은 본문이면 empty. */
    public Optional<Long> receive(String payload) {
        String eventType = null;
        String orderId = null;
        String paymentKey = null;
        try {
            JsonNode root = objectMapper.readTree(payload);
            eventType = root.path("eventType").asText(null);
            JsonNode data = root.path("data");
            orderId = data.path("orderId").asText(null);
            paymentKey = data.path("paymentKey").asText(null);
        } catch (Exception e) {
            log.warn("웹훅 본문 파싱 실패: {}", e.getMessage());
        }
        Long id = webhookEventRepository.insertIfAbsent(sha256(payload), eventType, orderId, paymentKey, payload);
        if (id == null) {
            log.info("중복 웹훅 무시 orderId={}", orderId);
        }
        return Optional.ofNullable(id);
    }

    public void process(Long eventId) {
        WebhookEvent event = webhookEventRepository.findById(eventId).orElseThrow();
        try {
            String result = handle(event);
            tx.executeWithoutResult(s -> {
                WebhookEvent e = webhookEventRepository.findById(eventId).orElseThrow();
                if (result == null) {
                    e.processed();
                } else {
                    e.ignored(result);
                }
            });
        } catch (Exception ex) {
            log.warn("웹훅 처리 실패 id={} {}", eventId, ex.getMessage());
            tx.executeWithoutResult(s -> webhookEventRepository.findById(eventId).orElseThrow().failed(ex.getMessage()));
        }
    }

    /** @return 무시한 이유. 처리했으면 null. */
    private String handle(WebhookEvent event) {
        if (!"PAYMENT_STATUS_CHANGED".equals(event.getEventType())) {
            return "처리하지 않는 이벤트 타입: " + event.getEventType();
        }
        if (event.getOrderId() == null || !event.getOrderId().startsWith(orderNumberGenerator.prefix())) {
            return "이 서비스의 주문이 아님";
        }
        Optional<Payment> payment = paymentRepository.findByOrderNumber(event.getOrderId());
        if (payment.isEmpty()) {
            return "결제 기록 없음";
        }
        Optional<PgPayment> pg = event.getPaymentKey() != null
                ? pgClient.findByPaymentKey(event.getPaymentKey())
                : pgClient.findByOrderId(event.getOrderId());
        if (pg.isEmpty()) {
            return "PG에서 결제를 찾을 수 없음";
        }
        syncService.sync(payment.get().getId(), pg.get(), PaymentEventSource.WEBHOOK);
        return null;
    }

    @Scheduled(fixedDelayString = "${zerodiff.recovery.interval:10s}", initialDelayString = "${zerodiff.recovery.initial-delay:15s}")
    public void retryFailed() {
        for (WebhookEvent e : webhookEventRepository.findTop20ByStatusAndAttemptsLessThanOrderByIdAsc(WebhookStatus.FAILED, MAX_ATTEMPTS)) {
            process(e.getId());
        }
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
