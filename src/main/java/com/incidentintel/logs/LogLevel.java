package com.incidentintel.logs;

/**
 * Severity of a single log line. Only ERROR events count towards incident detection.
 */
public enum LogLevel {
    INFO,
    WARN,
    ERROR
}
