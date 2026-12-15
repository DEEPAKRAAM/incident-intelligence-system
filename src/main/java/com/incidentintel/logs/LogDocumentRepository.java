package com.incidentintel.logs;

import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

/**
 * Spring Data generates the implementation at startup: save, findById, delete, count, ...
 * On startup it also creates the index with LogDocument's mapping if the index doesn't exist yet.
 * Search queries (by service, level, time range, ...) come in the next step.
 */
public interface LogDocumentRepository extends ElasticsearchRepository<LogDocument, String> {
}
