package com.zerodiff.webhook;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, Long> {

    Optional<WebhookEvent> findByDedupKey(String dedupKey);

    /** 같은 본문이 이미 있으면 아무것도 넣지 않고 null을 돌려준다(예외 없이 중복 제거). */
    @Query(value = """
            insert into webhook_event (dedup_key, event_type, order_id, payment_key, payload, status)
            values (:dedupKey, :eventType, :orderId, :paymentKey, :payload, 'RECEIVED')
            on conflict (dedup_key) do nothing
            returning id
            """, nativeQuery = true)
    Long insertIfAbsent(@Param("dedupKey") String dedupKey, @Param("eventType") String eventType,
                        @Param("orderId") String orderId, @Param("paymentKey") String paymentKey,
                        @Param("payload") String payload);

    List<WebhookEvent> findTop20ByStatusAndAttemptsLessThanOrderByIdAsc(WebhookStatus status, int maxAttempts);

    List<WebhookEvent> findAllByOrderByIdDesc(Pageable pageable);
}
