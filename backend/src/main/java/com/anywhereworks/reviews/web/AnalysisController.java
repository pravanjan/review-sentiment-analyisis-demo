package com.anywhereworks.reviews.web;

import com.anywhereworks.reviews.analysis.AnalysisService;
import com.anywhereworks.reviews.auth.AuthInterceptor;
import com.anywhereworks.reviews.web.Dtos.AnalysisProgress;
import org.springframework.web.bind.annotation.*;

/** One-time analysis for the logged-in account. */
@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final AnalysisService analysisService;
    private final ReviewQueryService queries;

    public AnalysisController(AnalysisService analysisService, ReviewQueryService queries) {
        this.analysisService = analysisService;
        this.queries = queries;
    }

    /** Opt in. First time: analyses every existing review; afterwards new reviews are analysed in realtime. */
    @PostMapping("/enable")
    public AnalysisService.RunResult enable(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        return analysisService.enable(accountId);
    }

    /** Opt out. Sentiment is hidden and no longer computed; stored results are kept. */
    @PostMapping("/disable")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void disable(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        analysisService.disable(accountId);
    }

    @PostMapping("/run")
    public AnalysisService.RunResult run(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId,
                                         @RequestParam(defaultValue = "MISSING") AnalysisService.Mode mode) {
        queries.requireSentimentEnabled(accountId);
        return analysisService.run(accountId, mode);
    }

    @GetMapping("/status")
    public AnalysisProgress status(@RequestAttribute(AuthInterceptor.ACCOUNT_ID_ATTR) Long accountId) {
        queries.requireSentimentEnabled(accountId);
        return queries.progress(accountId);
    }
}
