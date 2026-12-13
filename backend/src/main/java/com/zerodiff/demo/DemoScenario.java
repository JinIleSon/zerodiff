package com.zerodiff.demo;

/** 시연용으로 PG 연동 구간에 일부러 넣는 장애. */
public enum DemoScenario {
    /** 정상 */
    NONE,
    /** PG는 승인했지만 우리 서버가 응답을 못 받음. 가장 위험한 경우: 돈은 빠졌는데 주문은 실패로 보일 수 있다. */
    TIMEOUT_AFTER_APPROVAL,
    /** 승인 요청이 PG에 닿기 전에 끊김. PG에는 인증만 된 결제가 남아 있다. */
    TIMEOUT_BEFORE_PG
}
