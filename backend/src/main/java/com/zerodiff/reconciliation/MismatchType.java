package com.zerodiff.reconciliation;

public enum MismatchType {
    /** PG에는 결제가 있는데 우리 DB에는 없다. */
    MISSING_INTERNALLY,
    /** 우리는 결제 완료로 아는데 PG에는 없다. */
    MISSING_AT_PG,
    /** 상태가 다르다. 예: PG에서만 취소됨, 우리는 결과 불명으로 남음 */
    STATUS_MISMATCH,
    /** 결제 금액이 다르다. 자동으로 고치지 않고 사람이 확인한다. */
    AMOUNT_MISMATCH,
    /** 상태는 같지만 남은 잔액(취소 후 금액)이 다르다. */
    BALANCE_MISMATCH
}
