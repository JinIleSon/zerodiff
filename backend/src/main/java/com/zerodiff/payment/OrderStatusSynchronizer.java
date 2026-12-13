package com.zerodiff.payment;

import com.zerodiff.order.Order;
import com.zerodiff.order.OrderRepository;
import com.zerodiff.order.OrderStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 결제 상태가 바뀌면 같은 트랜잭션 안에서 주문 상태도 맞춘다. */
@Component
@RequiredArgsConstructor
public class OrderStatusSynchronizer {

    private final OrderRepository orderRepository;

    public void sync(Payment payment) {
        OrderStatus target = switch (payment.getStatus()) {
            case DONE -> OrderStatus.PAID;
            case PARTIAL_CANCELED -> OrderStatus.PARTIALLY_REFUNDED;
            case CANCELED -> OrderStatus.REFUNDED;
            case ABORTED -> OrderStatus.PAYMENT_FAILED;
            case READY, IN_PROGRESS, UNKNOWN -> OrderStatus.CREATED;
        };
        Order order = orderRepository.findById(payment.getOrderId()).orElseThrow();
        order.changeStatus(target);
    }
}
