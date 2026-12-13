package com.zerodiff.payment;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.order.Order;
import com.zerodiff.order.OrderService;
import com.zerodiff.pg.PgClient;
import com.zerodiff.pg.PgPayment;
import com.zerodiff.pg.PgRejectedException;
import com.zerodiff.pg.PgUnknownResultException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 결제 승인.
 * <pre>
 *  금액 검증 → [tx] READY→IN_PROGRESS → PG 승인 호출(트랜잭션 밖) → [tx] DONE | ABORTED | UNKNOWN
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentConfirmService {

    private final OrderService orderService;
    private final ConfirmSteps steps;
    private final PgClient pgClient;

    public Payment confirm(String orderNumber, String paymentKey, long amount) {
        Order order = orderService.get(orderNumber);

        // 결제창 리다이렉트 URL의 amount는 사용자가 바꿀 수 있다. 서버의 주문 금액과 반드시 대조한다.
        if (order.getTotalAmount() != amount) {
            steps.recordTampering(order, amount);
            throw new ApiException(ErrorCode.AMOUNT_MISMATCH);
        }

        Payment payment = steps.begin(order, paymentKey);
        if (payment == null) {
            return steps.rejectDuplicate(orderNumber, paymentKey);
        }

        try {
            // PG 멱등키를 주문번호로 고정한다. 복구 스케줄러가 같은 키로 다시 승인을 요청해도 이중 승인이 되지 않는다.
            PgPayment pg = pgClient.confirm(paymentKey, orderNumber, amount, confirmIdempotencyKey(orderNumber));
            return steps.succeed(payment.getId(), pg);
        } catch (PgRejectedException e) {
            steps.reject(payment.getId(), e.code(), e.getMessage());
            throw new ApiException(ErrorCode.PG_REJECTED, e.getMessage() + " (" + e.code() + ")");
        } catch (PgUnknownResultException e) {
            log.warn("결제 승인 결과 불명 orderNumber={} reason={}", orderNumber, e.getMessage());
            return steps.markUnknown(payment.getId(), e.getMessage());
        }
    }

    public static String confirmIdempotencyKey(String orderNumber) {
        return "confirm-" + orderNumber;
    }
}
