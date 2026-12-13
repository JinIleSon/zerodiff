package com.zerodiff.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentCancelRepository extends JpaRepository<PaymentCancel, Long> {

    List<PaymentCancel> findByPaymentIdOrderByIdAsc(Long paymentId);

    List<PaymentCancel> findTop20ByStatusOrderByIdAsc(CancelStatus status);

    boolean existsByPaymentIdAndStatusIn(Long paymentId, List<CancelStatus> statuses);
}
