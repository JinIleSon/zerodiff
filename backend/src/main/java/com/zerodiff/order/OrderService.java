package com.zerodiff.order;

import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.order.OrderDtos.CreateOrderRequest;
import com.zerodiff.order.OrderDtos.Line;
import com.zerodiff.product.Product;
import com.zerodiff.product.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final OrderNumberGenerator orderNumberGenerator;

    @Transactional
    public Order create(CreateOrderRequest request) {
        List<Long> ids = request.items().stream().map(Line::productId).distinct().toList();
        Map<Long, Product> products = productRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        List<OrderItem> items = request.items().stream()
                .map(line -> {
                    Product product = products.get(line.productId());
                    if (product == null) {
                        throw new ApiException(ErrorCode.PRODUCT_NOT_FOUND);
                    }
                    return OrderItem.snapshotOf(product, line.quantity());
                })
                .toList();

        Order order = Order.create(orderNumberGenerator.next(), request.customerKey(), items);
        return orderRepository.save(order);
    }

    @Transactional(readOnly = true)
    public Order get(String orderNumber) {
        return orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.ORDER_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<Order> findByCustomer(String customerKey) {
        return orderRepository.findTop50ByCustomerKeyOrderByCreatedAtDesc(customerKey);
    }
}
