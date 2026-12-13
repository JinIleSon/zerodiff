package com.zerodiff.pg;

/**
 * 요청이 PG에 도달했는지, 처리됐는지 알 수 없다. (읽기 타임아웃, 5xx, 연결 끊김)
 * 이 예외를 "실패"로 처리하면 고객은 돈이 빠졌는데 주문은 실패로 남는다.
 * 반드시 "결과 불명"으로 기록하고 PG 조회로 확정해야 한다.
 */
public class PgUnknownResultException extends RuntimeException {

    public PgUnknownResultException(String message, Throwable cause) {
        super(message, cause);
    }
}
