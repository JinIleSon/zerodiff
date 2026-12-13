package com.zerodiff.reconciliation;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/reconciliations")
@RequiredArgsConstructor
public class ReconciliationController {

    private final ReconciliationService service;
    private final ReconciliationRunRepository runRepository;
    private final ReconciliationItemRepository itemRepository;

    /** 수동 실행. date를 비우면 오늘(KST) 거래를 맞춰본다. */
    @PostMapping
    public ReconciliationRun run(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.run(date == null ? LocalDate.now(ReconciliationService.KST) : date, "MANUAL");
    }

    @GetMapping
    public List<ReconciliationRun> runs() {
        return runRepository.findAllByOrderByIdDesc(PageRequest.of(0, 30));
    }

    @GetMapping("/{runId}/items")
    public List<ReconciliationItem> items(@PathVariable Long runId) {
        return itemRepository.findByRunIdOrderByIdAsc(runId);
    }

    @GetMapping("/items/unresolved")
    public List<ReconciliationItem> unresolved() {
        return itemRepository.findByResolvedFalseOrderByIdDesc();
    }

    @PostMapping("/items/{itemId}/resolve")
    public ReconciliationItem resolve(@PathVariable Long itemId) {
        return service.resolve(itemId);
    }
}
