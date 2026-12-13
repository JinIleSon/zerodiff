package com.zerodiff.admin;

import com.zerodiff.payment.PaymentRecoveryService;
import com.zerodiff.payment.PaymentRepository;
import com.zerodiff.payment.PaymentResponse;
import com.zerodiff.payment.PaymentStatus;
import com.zerodiff.reconciliation.ReconciliationItemRepository;
import com.zerodiff.webhook.WebhookEvent;
import com.zerodiff.webhook.WebhookEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 운영 화면용 API. 데모 프로젝트라 인증은 두지 않았다(README에 명시).
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final PaymentRepository paymentRepository;
    private final PaymentRecoveryService recoveryService;
    private final WebhookEventRepository webhookEventRepository;
    private final ReconciliationItemRepository reconciliationItemRepository;

    public record Summary(Map<PaymentStatus, Long> byStatus, long manualReview, long unresolvedMismatches) {
    }

    public record RecoveryResult(int processed) {
    }

    @GetMapping("/summary")
    public Summary summary() {
        Map<PaymentStatus, Long> byStatus = new EnumMap<>(PaymentStatus.class);
        for (PaymentStatus s : PaymentStatus.values()) {
            byStatus.put(s, 0L);
        }
        paymentRepository.countByStatus().forEach(c -> byStatus.put(c.getStatus(), c.getCount()));
        return new Summary(byStatus, paymentRepository.countByManualReviewTrue(),
                reconciliationItemRepository.findByResolvedFalseOrderByIdDesc().size());
    }

    @GetMapping("/payments")
    public List<PaymentResponse> payments(@RequestParam(required = false) PaymentStatus status,
                                          @RequestParam(defaultValue = "false") boolean manualReview) {
        PageRequest page = PageRequest.of(0, 100);
        var list = manualReview ? paymentRepository.findByManualReviewTrueOrderByIdDesc(page)
                : status == null ? paymentRepository.findAllByOrderByIdDesc(page)
                : paymentRepository.findByStatusOrderByIdDesc(status, page);
        return list.stream().map(PaymentResponse::from).toList();
    }

    /** 복구 스케줄러를 기다리지 않고 지금 한 번 돌린다. */
    @PostMapping("/recovery/run")
    public RecoveryResult runRecovery() {
        return new RecoveryResult(recoveryService.recoverDue());
    }

    @GetMapping("/webhooks")
    public List<WebhookEvent> webhooks() {
        return webhookEventRepository.findAllByOrderByIdDesc(PageRequest.of(0, 50));
    }
}
