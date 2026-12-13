package com.zerodiff.demo;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.payment.Payment;
import com.zerodiff.payment.PaymentRepository;
import com.zerodiff.pg.PgClient;
import com.zerodiff.pg.PgPayment;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * 데모: 우리 서버를 거치지 않고 PG에서만 취소한다(가맹점 관리자 화면에서 직접 환불한 상황).
 * 우리 DB는 그대로라 대사를 돌리면 불일치로 잡힌다. 웹훅을 받지 못했다고 가정한 상황을 재현한다.
 */
@RestController
@RequiredArgsConstructor
public class PgSideChangeController {

    private final PaymentRepository paymentRepository;
    private final PgClient pgClient;

    @PostMapping("/api/demo/orders/{orderNumber}/pg-side-cancel")
    public Map<String, Object> cancelOnlyAtPg(@PathVariable String orderNumber,
                                              @RequestParam(required = false) Long amount) {
        Payment payment = paymentRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.PAYMENT_NOT_FOUND));
        if (!payment.getStatus().isPaid()) {
            throw new ApiException(ErrorCode.INVALID_PAYMENT_STATE, "결제 완료된 주문만 가능합니다.");
        }
        long cancelAmount = amount == null ? payment.getBalanceAmount() : amount;
        PgPayment pg = pgClient.cancel(payment.getPaymentKey(), "PG 관리자 화면에서 직접 환불(데모)", cancelAmount,
                "demo-pg-side-" + UUID.randomUUID());
        return Map.of("orderNumber", orderNumber, "pgStatus", pg.status(), "pgBalance", pg.balanceAmount(),
                "note", "우리 DB는 바꾸지 않았습니다. 대사를 실행해 보세요.");
    }
}
