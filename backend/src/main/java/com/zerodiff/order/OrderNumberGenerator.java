package com.zerodiff.order;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * PG에 orderId로 넘어가는 주문번호.
 * 접두사를 두어 같은 PG 상점 키를 여러 서비스가 함께 쓰더라도 대사 시 우리 주문만 골라낼 수 있게 한다.
 */
@Component
public class OrderNumberGenerator {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final String prefix;

    public OrderNumberGenerator(@Value("${zerodiff.order-number-prefix:zd}") String prefix) {
        this.prefix = prefix;
    }

    public String next() {
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return prefix + "-" + LocalDate.now(KST).format(DATE) + "-" + random;
    }

    public String prefix() {
        return prefix + "-";
    }
}
