package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.analysis.AnalysisService;
import com.anywhereworks.reviews.analysis.AnalysisWorker;
import com.anywhereworks.reviews.analysis.OllamaClient;
import com.anywhereworks.reviews.domain.Account;
import com.anywhereworks.reviews.repo.AccountRepository;
import com.anywhereworks.reviews.repo.ReviewRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cross-tenant operations (X-Admin-Key). One-time analysis for one or all customers. */
@RestController
@RequestMapping("/api/admin/analysis")
public class AdminController {

    public record AccountStatus(Long accountId, String businessName, boolean sentimentEnabled,
                                AnalysisService.StatusCounts status) {}

    public record AdminStatus(String model, int queueSize, long inFlight, List<AccountStatus> accounts) {}

    private final AnalysisService analysisService;
    private final AccountRepository accounts;
    private final ReviewRepository reviews;
    private final AnalysisWorker worker;
    private final OllamaClient ollama;

    public AdminController(AnalysisService analysisService, AccountRepository accounts, ReviewRepository reviews,
                           AnalysisWorker worker, OllamaClient ollama) {
        this.analysisService = analysisService;
        this.accounts = accounts;
        this.reviews = reviews;
        this.worker = worker;
        this.ollama = ollama;
    }

    /** accountId omitted = all customers that opted in. Disabled accounts are never analysed. */
    @PostMapping("/run")
    public AnalysisService.RunResult run(@RequestParam(required = false) Long accountId,
                                         @RequestParam(defaultValue = "MISSING") AnalysisService.Mode mode) {
        if (accountId != null) {
            var account = accounts.findById(accountId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown account " + accountId));
            if (!account.isSentimentEnabled()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Account " + accountId + " has not opted in");
            }
        }
        return analysisService.run(accountId, mode);
    }

    @GetMapping("/status")
    public AdminStatus status() {
        List<Account> all = accounts.findAll();
        Map<Long, Long> totals = new LinkedHashMap<>();
        all.forEach(a -> totals.put(a.getId(), reviews.countByAccount(a.getId())));
        var byAccount = analysisService.statusAllAccounts(totals);
        List<AccountStatus> rows = all.stream()
                .map(a -> new AccountStatus(a.getId(), a.getBusinessName(), a.isSentimentEnabled(),
                        byAccount.get(a.getId())))
                .toList();
        return new AdminStatus(ollama.model(), worker.queueSize(), worker.inFlight(), rows);
    }
}
