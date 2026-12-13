package com.zerodiff.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentConfirmService confirmService;

    public record ConfirmRequest(@NotBlank String paymentKey, @NotBlank String orderId, @Positive long amount) {
    }

    /** 결과 불명(UNKNOWN)이면 202 Accepted. 클라이언트는 주문 상태를 폴링한다. */
    @PostMapping("/confirm")
    public ResponseEntity<PaymentResponse> confirm(@Valid @RequestBody ConfirmRequest request) {
        Payment payment = confirmService.confirm(request.orderId(), request.paymentKey(), request.amount());
        HttpStatus status = payment.getStatus() == PaymentStatus.UNKNOWN ? HttpStatus.ACCEPTED : HttpStatus.OK;
        return ResponseEntity.status(status).body(PaymentResponse.from(payment));
    }
}
