package com.zerodiff.order;

import com.zerodiff.common.BaseTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Getter
@Entity
@Table(name = "orders")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String orderNumber;
    private String customerKey;
    private String orderName;
    private long totalAmount;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    private List<OrderItem> items = new ArrayList<>();

    public static Order create(String orderNumber, String customerKey, List<OrderItem> items) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("주문 항목이 비어 있습니다.");
        }
        Order order = new Order();
        order.orderNumber = orderNumber;
        order.customerKey = customerKey;
        order.status = OrderStatus.CREATED;
        for (OrderItem item : items) {
            item.assignTo(order);
            order.items.add(item);
        }
        // 금액은 클라이언트가 보낸 값이 아니라 서버의 상품 가격으로 계산한다.
        order.totalAmount = items.stream().mapToLong(OrderItem::lineAmount).sum();
        String first = items.get(0).getProductName();
        order.orderName = items.size() == 1 ? first : first + " 외 " + (items.size() - 1) + "건";
        return order;
    }

    public void changeStatus(OrderStatus status) {
        this.status = status;
    }
}
