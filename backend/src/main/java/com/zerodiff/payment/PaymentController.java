package com.zerodiff.payment;

import com.zerodiff.idempotency.IdempotencyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentConfirmService confirmService;
    private final IdempotencyService idempotencyService;

    public record ConfirmRequest(@NotBlank String paymentKey, @NotBlank String orderId, @Positive long amount) {
    }

    /**
     * 결제 승인. 새로고침·더블클릭·네트워크 재시도로 같은 요청이 여러 번 와도 한 번만 처리된다.
     * 결과 불명(UNKNOWN)이면 202 Accepted. 클라이언트는 주문 상태를 폴링한다.
     */
    @PostMapping("/confirm")
    public ResponseEntity<?> confirm(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                     @Valid @RequestBody ConfirmRequest request) {
        return idempotencyService.execute("payment-confirm", idempotencyKey, request, () -> {
            Payment payment = confirmService.confirm(request.orderId(), request.paymentKey(), request.amount());
            HttpStatus status = payment.getStatus() == PaymentStatus.UNKNOWN ? HttpStatus.ACCEPTED : HttpStatus.OK;
            return ResponseEntity.status(status).body(PaymentResponse.from(payment));
        });
    }
}
