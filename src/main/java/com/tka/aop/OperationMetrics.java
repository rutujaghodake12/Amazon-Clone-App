package com.tka.aop;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * In-memory store of the execution count / time / outcome of the monitored
 * business operations. Filled by {@link AmzLoggingAspect}.
 */
@Component
public class OperationMetrics {

    private final Map<String, OperationStat> stats = new ConcurrentHashMap<>();

    public void record(String operation, boolean success, long timeMs) {
        stats.computeIfAbsent(operation, OperationStat::new).record(success, timeMs);
    }

    public List<OperationStat> snapshot() {
        List<OperationStat> list = new ArrayList<>();
        for (OperationStat stat : stats.values()) {
            list.add(stat.copy());
        }
        list.sort(Comparator.comparing(OperationStat::getOperation));
        return list;
    }
}
