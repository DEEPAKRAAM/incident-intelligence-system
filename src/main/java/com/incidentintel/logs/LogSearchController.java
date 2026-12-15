package com.incidentintel.logs;

import com.incidentintel.common.api.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Read-only log search API.
 *
 * <pre>
 * GET /api/logs?serviceName=payment-service&amp;logLevel=ERROR&amp;from=2026-12-15T00:00:00Z&amp;page=0&amp;size=20
 * GET /api/logs/top-errors?minutes=60&amp;limit=10
 * </pre>
 *
 * If Elasticsearch is switched off (EC2 profile), these return 503 Service Unavailable.
 */
@RestController
@RequestMapping("/api/logs")
public class LogSearchController {

    private final ObjectProvider<LogSearchService> searchService;

    public LogSearchController(ObjectProvider<LogSearchService> searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public PageResponse<LogDocument> search(
            @RequestParam(required = false) String serviceName,
            @RequestParam(required = false) LogLevel logLevel,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) String exceptionType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var criteria = new LogSearchCriteria(serviceName, logLevel, from, to, correlationId, exceptionType);
        return service().search(criteria, page, size);
    }

    @GetMapping("/top-errors")
    public List<RecurringError> topErrors(
            @RequestParam(required = false) String serviceName,
            @RequestParam(defaultValue = "60") @Min(1) @Max(1440) int minutes,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return service().topRecurringErrors(serviceName, Duration.ofMinutes(minutes), limit);
    }

    private LogSearchService service() {
        LogSearchService service = searchService.getIfAvailable();
        if (service == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Log search is disabled (Elasticsearch is not enabled)");
        }
        return service;
    }
}
