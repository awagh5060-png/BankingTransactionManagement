package com.example.banking.aspect.demo;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Phase 3 demo: the first aspect.
 *
 * Vocabulary, mapped to this class:
 *  - Aspect:    this class (@Aspect) - a module holding a cross-cutting concern (logging).
 *  - Advice:    logBeforeDeposit() - the code to run, and WHEN (@Before = before the method).
 *  - Pointcut:  the expression inside @Before - WHICH methods the advice applies to.
 *  - Join point: one concrete call of a matched method (Spring AOP only supports method execution).
 *               The JoinPoint parameter gives access to its arguments, signature and target.
 *
 * Pointcut: execution(public * com.example.banking.service.TransactionService.deposit(..))
 *   execution(...)  match method execution
 *   public          modifier
 *   *               any return type
 *   TransactionService.deposit   exactly this class and method
 *   (..)            any number of parameters of any type
 *
 * Only active when aop.demo.enabled=true, so the real aspects' logs stay readable.
 */
@Aspect
@Component
@ConditionalOnProperty(name = "aop.demo.enabled", havingValue = "true")
public class FundamentalsAspect {

    private static final Logger log = LoggerFactory.getLogger(FundamentalsAspect.class);

    @Before("execution(public * com.example.banking.service.TransactionService.deposit(..))")
    public void logBeforeDeposit(JoinPoint joinPoint) {
        // Phase 3 only needs to log what deposit() is about to do; the argument is a DepositRequest record,
        // whose toString() holds account number, amount and description (no personal data).
        log.info("[AOP @Before] {} on proxy-wrapped {} with args {}",
                joinPoint.getSignature().getName(),
                joinPoint.getTarget().getClass().getSimpleName(),
                joinPoint.getArgs());
    }
}
