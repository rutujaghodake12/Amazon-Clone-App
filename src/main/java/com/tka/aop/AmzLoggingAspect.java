package com.tka.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Spring AOP aspect that
 *  - tracks the execution of the key business operations,
 *  - measures the execution time,
 *  - logs successful and failed operations (SLF4J / Logback, logger "com.tka.aop"),
 *  - feeds {@link OperationMetrics} for the admin "Operation Monitor".
 *
 * Monitored methods: addToCart, removeFromCart, updateQuantity,
 * updateCustomerProfile, changePassword and doPayment.
 *
 * Security note: passwords and payment details are never written to the log.
 */
@Aspect
@Component
public class AmzLoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(AmzLoggingAspect.class);

    private final OperationMetrics metrics;

    public AmzLoggingAspect(OperationMetrics metrics) {
        this.metrics = metrics;
    }

    @Pointcut("execution(* com.tka.service..*.addToCart(..))"
            + " || execution(* com.tka.service..*.removeFromCart(..))"
            + " || execution(* com.tka.service..*.updateQuantity(..))"
            + " || execution(* com.tka.service..*.updateCustomerProfile(..))"
            + " || execution(* com.tka.service..*.changePassword(..))"
            + " || execution(* com.tka.service..*.doPayment(..))")
    public void businessOperations() {
    }

    @Around("businessOperations()")
    public Object trackExecution(ProceedingJoinPoint joinPoint) throws Throwable {

        String method = joinPoint.getSignature().getName();
        String operation = joinPoint.getTarget().getClass().getSimpleName() + "." + method;
        String details = describe(method, joinPoint.getArgs());

        long start = System.nanoTime();
        log.info("[START]   {} ({})", operation, details);

        try {
            Object result = joinPoint.proceed();

            long timeMs = (System.nanoTime() - start) / 1_000_000;
            metrics.record(method, true, timeMs);
            log.info("[SUCCESS] {} ({}) completed in {} ms", operation, details, timeMs);

            return result;

        } catch (Throwable ex) {

            long timeMs = (System.nanoTime() - start) / 1_000_000;
            metrics.record(method, false, timeMs);
            log.warn("[FAILED]  {} ({}) after {} ms -> {}: {}",
                    operation, details, timeMs, ex.getClass().getSimpleName(), ex.getMessage());

            throw ex;
        }
    }

    /** Builds a log-safe description of the arguments (ids only). */
    private String describe(String method, Object[] args) {
        switch (method) {
            case "addToCart":
            case "removeFromCart":
                return "userId=" + arg(args, 0) + ", productId=" + arg(args, 1);
            case "updateQuantity":
                return "userId=" + arg(args, 0) + ", cartId=" + arg(args, 1)
                        + ", quantity=" + arg(args, 2);
            case "doPayment":
                return "userId=" + arg(args, 0) + ", orderId=" + arg(args, 1);
            default: // updateCustomerProfile, changePassword -> user id only
                return "userId=" + arg(args, 0);
        }
    }

    private Object arg(Object[] args, int index) {
        return index < args.length ? args[index] : "?";
    }
}
