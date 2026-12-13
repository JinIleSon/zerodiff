package com.zerodiff.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zerodiff.common.ApiException;
import com.zerodiff.common.ErrorCode;
import com.zerodiff.common.ErrorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.function.Supplier;

/**
 * Idempotency-Key 처리.
 * <ul>
 *     <li>처음 온 키: 실행하고 응답을 저장</li>
 *     <li>완료된 키 + 같은 요청 본문: 저장된 응답을 그대로 재전송 (Idempotent-Replayed: true)</li>
 *     <li>완료된 키 + 다른 요청 본문: 422 (키 재사용 오류)</li>
 *     <li>처리 중인 키: 409 (클라이언트가 잠시 후 같은 키로 재시도)</li>
 * </ul>
 * 4xx 비즈니스 오류도 결과로 저장해 같은 키에는 같은 응답이 나가게 한다.
 * 5xx·예상 못 한 오류는 저장하지 않고 키를 풀어 재시도를 허용한다.
 */
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    public static final String REPLAYED_HEADER = "Idempotent-Replayed";
    private static final Duration LOCK_TIMEOUT = Duration.ofSeconds(60);

    private final IdempotencyRepository repository;
    private final ObjectMapper objectMapper;

    public ResponseEntity<?> execute(String scope, String key, Object request, Supplier<ResponseEntity<?>> action) {
        if (key == null || key.isBlank() || key.length() > 100) {
            throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REQUIRED);
        }
        String hash = hash(request);
        Instant now = Instant.now();

        if (!repository.tryInsert(scope, key, hash, now.plus(LOCK_TIMEOUT))) {
            IdempotencyRepository.Row existing = repository.find(scope, key).orElseThrow();
            if (!existing.requestHash().equals(hash)) {
                throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
            }
            if ("COMPLETED".equals(existing.status())) {
                return ResponseEntity.status(existing.responseStatus())
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(REPLAYED_HEADER, "true")
                        .body(existing.responseBody());
            }
            if (!repository.tryTakeOver(scope, key, now, now.plus(LOCK_TIMEOUT))) {
                throw new ApiException(ErrorCode.IDEMPOTENT_REQUEST_IN_PROGRESS);
            }
        }

        try {
            ResponseEntity<?> response = action.get();
            repository.complete(scope, key, response.getStatusCode().value(), toJson(response.getBody()));
            return response;
        } catch (ApiException e) {
            if (e.errorCode().status().is4xxClientError()) {
                ErrorResponse body = new ErrorResponse(e.errorCode().name(), e.getMessage());
                repository.complete(scope, key, e.errorCode().status().value(), toJson(body));
            } else {
                repository.release(scope, key);
            }
            throw e;
        } catch (RuntimeException e) {
            repository.release(scope, key);
            throw e;
        }
    }

    private String hash(Object request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(toJson(request).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
