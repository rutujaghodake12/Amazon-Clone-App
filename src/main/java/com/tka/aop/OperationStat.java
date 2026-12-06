package com.tka.aop;

/** Execution statistics of one business operation (read by the admin dashboard). */
public class OperationStat {

    private final String operation;
    private long calls;
    private long successCount;
    private long failureCount;
    private long totalTimeMs;
    private long maxTimeMs;
    private long lastTimeMs;
    private String lastStatus = "-";

    public OperationStat(String operation) {
        this.operation = operation;
    }

    synchronized void record(boolean success, long timeMs) {
        calls++;
        if (success) {
            successCount++;
        } else {
            failureCount++;
        }
        totalTimeMs += timeMs;
        lastTimeMs = timeMs;
        maxTimeMs = Math.max(maxTimeMs, timeMs);
        lastStatus = success ? "SUCCESS" : "FAILED";
    }

    /** Copy so the JSP never sees half-updated numbers. */
    synchronized OperationStat copy() {
        OperationStat c = new OperationStat(operation);
        c.calls = calls;
        c.successCount = successCount;
        c.failureCount = failureCount;
        c.totalTimeMs = totalTimeMs;
        c.maxTimeMs = maxTimeMs;
        c.lastTimeMs = lastTimeMs;
        c.lastStatus = lastStatus;
        return c;
    }

    public String getOperation() {
        return operation;
    }

    public long getCalls() {
        return calls;
    }

    public long getSuccessCount() {
        return successCount;
    }

    public long getFailureCount() {
        return failureCount;
    }

    public long getTotalTimeMs() {
        return totalTimeMs;
    }

    public long getMaxTimeMs() {
        return maxTimeMs;
    }

    public long getLastTimeMs() {
        return lastTimeMs;
    }

    public String getLastStatus() {
        return lastStatus;
    }

    public long getAverageTimeMs() {
        return calls == 0 ? 0 : totalTimeMs / calls;
    }
}
