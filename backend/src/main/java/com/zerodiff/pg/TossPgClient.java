package com.zerodiff.pg;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** 토스페이먼츠 코어 API 구현. */
@Slf4j
public class TossPgClient implements PgClient {

    /**
     * 4xx로 오지만 "이미 처리됨"처럼 실제 상태를 조회해봐야 아는 코드들.
     * 거절로 처리하면 이미 승인된 결제를 실패로 기록하게 된다.
     */
    private static final Set<String> AMBIGUOUS_CODES = Set.of(
            "ALREADY_PROCESSED_PAYMENT",
            "PROVIDER_ERROR",
            "FAILED_PAYMENT_INTERNAL_SYSTEM_PROCESSING",
            "FAILED_INTERNAL_SYSTEM_PROCESSING",
            "UNKNOWN_PAYMENT_ERROR"
    );

    private static final DateTimeFormatter TX_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public TossPgClient(PgProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(props.connectTimeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.readTimeout());
        String basic = Base64.getEncoder()
                .encodeToString((props.secretKey() + ":").getBytes(StandardCharsets.UTF_8));
        this.restClient = RestClient.builder()
                .baseUrl(props.baseUrl())
                .requestFactory(factory)
                .defaultHeader("Authorization", "Basic " + basic)
                .build();
    }

    @Override
    public PgPayment confirm(String paymentKey, String orderId, long amount, String idempotencyKey) {
        return post("/v1/payments/confirm", idempotencyKey,
                Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount));
    }

    @Override
    public PgPayment cancel(String paymentKey, String reason, long cancelAmount, String idempotencyKey) {
        return post("/v1/payments/" + paymentKey + "/cancel", idempotencyKey,
                Map.of("cancelReason", reason, "cancelAmount", cancelAmount));
    }

    @Override
    public Optional<PgPayment> findByOrderId(String orderId) {
        return get("/v1/payments/orders/" + orderId);
    }

    @Override
    public Optional<PgPayment> findByPaymentKey(String paymentKey) {
        return get("/v1/payments/" + paymentKey);
    }

    @Override
    public List<PgTransaction> transactions(OffsetDateTime from, OffsetDateTime to, String startingAfter, int limit) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath("/v1/transactions")
                .queryParam("startDate", from.format(TX_DATE))
                .queryParam("endDate", to.format(TX_DATE))
                .queryParam("limit", limit);
        if (startingAfter != null) {
            uri.queryParam("startingAfter", startingAfter);
        }
        try {
            TossTransaction[] body = restClient.get()
                    .uri(uri.build().toUriString())
                    .retrieve()
                    .body(TossTransaction[].class);
            return body == null ? List.of() : Arrays.stream(body).map(TossTransaction::toDomain).toList();
        } catch (RestClientResponseException e) {
            throw translate(e);
        } catch (ResourceAccessException e) {
            throw new PgUnknownResultException("PG 거래 조회 중 통신 오류", e);
        }
    }

    private PgPayment post(String path, String idempotencyKey, Map<String, Object> body) {
        try {
            TossPayment response = restClient.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    // 같은 키로 다시 보내면 토스는 첫 응답을 그대로 돌려준다(15일간 유효). 이중 승인·이중 취소 방지.
                    .header("Idempotency-Key", idempotencyKey)
                    .body(body)
                    .retrieve()
                    .body(TossPayment.class);
            return response.toDomain();
        } catch (RestClientResponseException e) {
            throw translate(e);
        } catch (ResourceAccessException e) {
            // 연결 실패인지 읽기 타임아웃인지 구분하지 않는다. 둘 다 "PG가 처리했을 수도 있다".
            throw new PgUnknownResultException("PG 통신 중 응답을 받지 못함: " + e.getMessage(), e);
        }
    }

    private Optional<PgPayment> get(String path) {
        try {
            TossPayment response = restClient.get().uri(URI.create(path).toString()).retrieve().body(TossPayment.class);
            return Optional.ofNullable(response).map(TossPayment::toDomain);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw translate(e);
        } catch (ResourceAccessException e) {
            throw new PgUnknownResultException("PG 조회 중 통신 오류", e);
        }
    }

    private RuntimeException translate(RestClientResponseException e) {
        HttpStatusCode status = e.getStatusCode();
        TossError error = parseError(e.getResponseBodyAsString(StandardCharsets.UTF_8));
        if (status.is5xxServerError() || AMBIGUOUS_CODES.contains(error.code())) {
            log.warn("PG 결과 불명 status={} code={} message={}", status.value(), error.code(), error.message());
            return new PgUnknownResultException(error.code() + ": " + error.message(), e);
        }
        return new PgRejectedException(error.code(), error.message());
    }

    private TossError parseError(String body) {
        try {
            TossError error = objectMapper.readValue(body, TossError.class);
            return error.code() == null ? new TossError("UNKNOWN", body) : error;
        } catch (Exception ignored) {
            return new TossError("UNKNOWN", body);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TossError(String code, String message) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TossPayment(String paymentKey, String orderId, String status, long totalAmount, long balanceAmount,
                       String method, OffsetDateTime approvedAt) {
        PgPayment toDomain() {
            return new PgPayment(paymentKey, orderId, status, totalAmount, balanceAmount, method, approvedAt);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TossTransaction(String transactionKey, String paymentKey, String orderId, String status, long amount,
                           OffsetDateTime transactionAt) {
        PgTransaction toDomain() {
            return new PgTransaction(transactionKey, paymentKey, orderId, status, amount, transactionAt);
        }
    }
}
