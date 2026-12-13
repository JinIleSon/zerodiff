package com.zerodiff.pg;

/** PG가 요청을 명확히 거절했다. (카드 한도 초과, 인증 만료, 잘못된 요청 등) */
public class PgRejectedException extends RuntimeException {

    private final String code;

    public PgRejectedException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
