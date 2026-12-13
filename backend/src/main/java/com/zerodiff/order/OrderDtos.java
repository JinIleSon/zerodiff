package com.zerodiff.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotBlank @Size(max = 64) String customerKey,
            @NotEmpty @Size(max = 20) List<@Valid Line> items
    ) {
    }

    public record Line(@NotNull Long productId, @Min(1) @Max(10) int quantity) {
    }

    public record ItemResponse(Long productId, String productName, long unitPrice, int quantity) {
        static ItemResponse from(OrderItem i) {
            return new ItemResponse(i.getProductId(), i.getProductName(), i.getUnitPrice(), i.getQuantity());
        }
    }

    public record OrderResponse(
            String orderNumber,
            String orderName,
            long totalAmount,
            OrderStatus status,
            Instant createdAt,
            List<ItemResponse> items
    ) {
        public static OrderResponse from(Order o) {
            return new OrderResponse(o.getOrderNumber(), o.getOrderName(), o.getTotalAmount(), o.getStatus(),
                    o.getCreatedAt(), o.getItems().stream().map(ItemResponse::from).toList());
        }
    }
}
