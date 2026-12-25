package com.example.banking.aspect.demo;

import com.example.banking.dto.response.TransactionResponse;
import com.example.banking.exception.InsufficientBalanceException;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Phase 4 demo: the five advice types.
 *
 * Execution order for ONE method call inside ONE aspect (Spring 5.2.7+), outermost first:
 * <pre>
 *   @Around (before proceed)
 *     @Before
 *       target method
 *     @AfterReturning (success)  or  @AfterThrowing (exception)
 *     @After                     (always, like finally)
 *   @Around (after proceed)
 * </pre>
 * So @After runs AFTER @AfterReturning/@AfterThrowing, and @Around wraps everything.
 * An exception thrown by the target still travels outward after the advice has run (advice only observes it).
 *
 * Which advice is attached where (kept small so each output line is easy to read):
 *   @Before          deposit, transfer
 *   @After           deposit, withdraw, transfer
 *   @AfterReturning  transfer
 *   @AfterThrowing   withdraw, transfer (only InsufficientBalanceException)
 *   @Around          transfer
 *
 * Arguments are request records (account numbers, amount, description); no personal data is logged.
 * Only active when aop.demo.enabled=true.
 */
@Aspect
@Component
@ConditionalOnProperty(name = "aop.demo.enabled", havingValue = "true")
public class AdviceTypesAspect {

    private static final Logger log = LoggerFactory.getLogger(AdviceTypesAspect.class);

    /** Named pointcuts: each is a reusable expression that advice annotations refer to by method name. */
    private static final String DEPOSIT = "execution(public * com.example.banking.service.TransactionService.deposit(..))";
    private static final String WITHDRAW = "execution(public * com.example.banking.service.TransactionService.withdraw(..))";
    private static final String TRANSFER = "execution(public * com.example.banking.service.TransactionService.transfer(..))";

    /** Runs before the method; cannot stop it (except by throwing) and cannot change the result. */
    @Before(DEPOSIT + " || " + TRANSFER)
    public void before(JoinPoint jp) {
        log.info("[Phase4 @Before] {} args={}", jp.getSignature().getName(), Arrays.toString(jp.getArgs()));
    }

    /** Runs after the method no matter what (success or exception), like a finally block. Cannot see the result. */
    @After(DEPOSIT + " || " + WITHDRAW + " || " + TRANSFER)
    public void after(JoinPoint jp) {
        log.info("[Phase4 @After] {} processing complete", jp.getSignature().getName());
    }

    /** Runs only if the method returned normally; "returning" binds the return value to the parameter. */
    @AfterReturning(pointcut = TRANSFER, returning = "result")
    public void afterReturning(JoinPoint jp, TransactionResponse result) {
        log.info("[Phase4 @AfterReturning] {} -> transactionId={} reference={} status={}",
                jp.getSignature().getName(), result.id(), result.transactionReference(), result.transactionStatus());
    }

    /**
     * Runs only if the method threw; "throwing" binds the exception. The declared type also acts as a filter:
     * other exception types do not trigger this advice. The exception is NOT swallowed.
     */
    @AfterThrowing(pointcut = WITHDRAW + " || " + TRANSFER, throwing = "ex")
    public void afterThrowing(JoinPoint jp, InsufficientBalanceException ex) {
        log.warn("[Phase4 @AfterThrowing] {} failed: {} - {}",
                jp.getSignature().getName(), ex.getClass().getSimpleName(), ex.getMessage());
    }

    /**
     * Wraps the call. Must call proceed() to run the target (and any inner advice); can inspect or replace the
     * arguments, the result, and handle the exception. Here it only times the call and rethrows.
     */
    @Around(TRANSFER)
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        String method = pjp.getSignature().getName();
        log.info("[Phase4 @Around] {} start args={}", method, Arrays.toString(pjp.getArgs()));
        long start = System.nanoTime();
        try {
            Object result = pjp.proceed();
            log.info("[Phase4 @Around] {} returned {} in {} ms", method, result, (System.nanoTime() - start) / 1_000_000);
            return result;
        } catch (Throwable t) {
            log.info("[Phase4 @Around] {} threw {} after {} ms", method, t.getClass().getSimpleName(),
                    (System.nanoTime() - start) / 1_000_000);
            throw t; // always rethrow, otherwise the caller (and the @Transactional rollback) would never see it
        }
    }
}
