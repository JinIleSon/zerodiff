package com.zerodiff.reconciliation;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReconciliationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate targetDate;
    private String trigger;
    private String status;
    private int pgCount;
    private int internalCount;
    private int matchedCount;
    private int mismatchCount;
    private int skippedCount;
    private String error;
    private Instant startedAt;
    private Instant finishedAt;

    public static ReconciliationRun start(LocalDate targetDate, String trigger) {
        ReconciliationRun run = new ReconciliationRun();
        run.targetDate = targetDate;
        run.trigger = trigger;
        run.status = "RUNNING";
        run.startedAt = Instant.now();
        return run;
    }

    void complete(int pgCount, int internalCount, int matched, int mismatched, int skipped) {
        this.pgCount = pgCount;
        this.internalCount = internalCount;
        this.matchedCount = matched;
        this.mismatchCount = mismatched;
        this.skippedCount = skipped;
        this.status = "COMPLETED";
        this.finishedAt = Instant.now();
    }

    void fail(String error) {
        this.status = "FAILED";
        this.error = error == null ? null : error.substring(0, Math.min(500, error.length()));
        this.finishedAt = Instant.now();
    }
}
