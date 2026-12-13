package com.zerodiff.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconciliationItemRepository extends JpaRepository<ReconciliationItem, Long> {

    List<ReconciliationItem> findByRunIdOrderByIdAsc(Long runId);

    List<ReconciliationItem> findByResolvedFalseOrderByIdDesc();
}
