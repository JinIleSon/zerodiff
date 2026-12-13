package com.zerodiff.payment;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderNumber(String orderNumber);

    Optional<Payment> findByPaymentKey(String paymentKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);

    /** 주문당 결제 행은 하나. 동시에 들어와도 한 행만 생긴다. */
    @Modifying
    @Query(value = """
            INSERT INTO payment (order_id, order_number, amount, balance_amount, status)
            VALUES (:orderId, :orderNumber, :amount, :amount, 'READY')
            ON CONFLICT (order_id) DO NOTHING
            """, nativeQuery = true)
    int insertReadyIfAbsent(@Param("orderId") Long orderId, @Param("orderNumber") String orderNumber,
                            @Param("amount") long amount);

    /**
     * 상태 전이를 조건부 UPDATE 한 번으로 처리한다.
     * "현재 상태가 from일 때만 to로 바꾼다"가 원자적으로 실행되므로, 같은 결제에 승인 요청이
     * 동시에 여러 번 들어와도 PG를 호출할 권한은 영향받은 행이 1인 요청 하나만 얻는다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Payment p
               set p.status = :to, p.paymentKey = :paymentKey, p.updatedAt = :now
             where p.id = :id and p.status = :from
            """)
    int startConfirm(@Param("id") Long id, @Param("paymentKey") String paymentKey,
                     @Param("from") PaymentStatus from, @Param("to") PaymentStatus to, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Payment p
               set p.status = :to, p.nextCheckAt = :nextCheckAt, p.updatedAt = :now
             where p.id = :id and p.status = :from
            """)
    int transition(@Param("id") Long id, @Param("from") PaymentStatus from, @Param("to") PaymentStatus to,
                   @Param("nextCheckAt") Instant nextCheckAt, @Param("now") Instant now);

    /**
     * 복구 대상: 결과 불명(UNKNOWN)이거나, 승인 요청 중(IN_PROGRESS) 상태로 오래 멈춘 결제.
     * 후자는 PG 호출 도중 서버가 재시작된 경우다.
     */
    @Query("""
            select p from Payment p
             where p.manualReview = false
               and (p.nextCheckAt is null or p.nextCheckAt <= :now)
               and (p.status = com.zerodiff.payment.PaymentStatus.UNKNOWN
                    or (p.status = com.zerodiff.payment.PaymentStatus.IN_PROGRESS and p.updatedAt < :staleBefore))
             order by p.id
            """)
    List<Payment> findRecoveryCandidates(@Param("now") Instant now, @Param("staleBefore") Instant staleBefore,
                                         Pageable pageable);

    /**
     * 복구 작업 선점. next_check_at을 잠깐 미래로 밀어 다른 서버 인스턴스가 같은 결제를 동시에 처리하지 않게 한다.
     * 행 잠금을 PG 조회 내내 잡고 있지 않아도 되는 방식(lease)이다.
     */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Payment p
               set p.nextCheckAt = :lease, p.checkCount = p.checkCount + 1
             where p.id = :id
               and p.manualReview = false
               and (p.nextCheckAt is null or p.nextCheckAt <= :now)
               and p.status in (com.zerodiff.payment.PaymentStatus.UNKNOWN, com.zerodiff.payment.PaymentStatus.IN_PROGRESS)
            """)
    int claimForRecovery(@Param("id") Long id, @Param("now") Instant now, @Param("lease") Instant lease);

    /**
     * 취소 금액을 먼저 잔액에서 빼 둔다(예약). 잔액이 모자라면 0행.
     * 부분 취소 요청이 동시에 여러 개 와도 잔액보다 많이 환불되지 않는다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Payment p
               set p.balanceAmount = p.balanceAmount - :amount
             where p.id = :id
               and p.balanceAmount >= :amount
               and p.status in (com.zerodiff.payment.PaymentStatus.DONE, com.zerodiff.payment.PaymentStatus.PARTIAL_CANCELED)
            """)
    int reserveCancel(@Param("id") Long id, @Param("amount") long amount);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Payment p set p.balanceAmount = p.balanceAmount + :amount where p.id = :id")
    int releaseCancel(@Param("id") Long id, @Param("amount") long amount);

    List<Payment> findAllByOrderByIdDesc(Pageable pageable);

    /** 대사 대상: 해당 기간에 만들어졌고 PG 결제키가 있는 결제 */
    @Query("select p from Payment p where p.paymentKey is not null and p.createdAt >= :from and p.createdAt < :to")
    List<Payment> findWithPaymentKeyCreatedBetween(@Param("from") Instant from, @Param("to") Instant to);

    List<Payment> findByStatusOrderByIdDesc(PaymentStatus status, Pageable pageable);

    List<Payment> findByManualReviewTrueOrderByIdDesc(Pageable pageable);

    @Query("select p.status as status, count(p) as count from Payment p group by p.status")
    List<StatusCount> countByStatus();

    long countByManualReviewTrue();

    interface StatusCount {
        PaymentStatus getStatus();

        long getCount();
    }
}
