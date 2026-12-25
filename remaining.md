# Remaining Work: Spring AOP Banking Project

Phases 1-2 (setup and basic banking functionality) are done. This file tracks Phases 3-10.
Work phase by phase. Each phase ends with: it compiles, tests pass, README is updated, and results are shown before the next phase starts.

## Planned folder structure (`[new]` = added by the AOP phases)

```
src/main/java/com/example/banking/
├── annotation/                      [new - Phase 5/6]
│   ├── TrackExecution   (method)    -> PerformanceAspect / LoggingAspect
│   ├── TrackTransaction (method)    -> @annotation() demo
│   ├── RequiresPermission (method)  -> SecurityAspect, annotation binding
│   ├── Auditable        (type)      -> @target() demo
│   ├── Monitored        (type)      -> @within() demo
│   └── SensitiveData    (type)      -> @args() demo
├── aspect/                          [new]
│   ├── pointcut/BankingPointcuts    (reusable @Pointcut library, Phase 8)
│   ├── demo/   FundamentalsAspect (Ph3), AdviceTypesAspect (Ph4),
│   │           PointcutDemoAspect (Ph5: one advice per designator)
│   ├── LoggingAspect, PerformanceAspect, SecurityAspect,
│   │   ExceptionAspect, AuditAspect (Ph7)
│   └── advanced/ OrderingDemoAspects (Ph8)
├── config/                          [new] AopConfig, AopProperties (slow threshold, permissions)
├── security/                        [new] CurrentUserContext, PermissionDeniedException (+ 403 mapping)
├── demo/                            [new, Ph8] SelfInvocationDemoService, FinalClassDemo, JDK-proxy demo bean
└── ...existing packages unchanged

src/test/java/com/example/banking/aop/   [new] one test class per phase/topic
README.md                                updated each phase
AOP_LEARNING_GUIDE.md                    Phase 10
```

## Phases

### Phase 3: AOP fundamentals
- [x] Run `./mvnw verify` to confirm the Phase 1-2 baseline is green
- [x] Explain AOP architecture: aspect, advice, join point, pointcut, weaving, target, proxy, cross-cutting concerns, JDK vs CGLIB
- [x] First aspect: `@Before` on deposit, logging account number and amount
- [x] Proxy demo: show proxy class vs target class, `AopUtils.isCglibProxy`
- [x] Test through Spring beans
- [ ] Manual Postman check of deposit (run app with `AOP_DEMO_ENABLED=true`)
- [x] README update

### Phase 4: Advice types
- [x] `@Before`: log account number and deposit amount
- [x] `@After`: log transaction processing complete (success or failure)
- [x] `@AfterReturning`: log returned transaction ID and status after transfer
- [x] `@AfterThrowing`: log exception details on insufficient-balance withdrawal
- [x] `@Around`: time `transferMoney()`; show `ProceedingJoinPoint`, `proceed()`, args, return value, exception handling
- [x] Explain execution order of the advice types
- [x] One test per advice plus an ordering test; README update

### Phase 5: Pointcut expressions
Each one needs: working code, expression explained symbol by symbol, a matching and a non-matching method, console output, real-world use, limitations.
- [ ] `execution()` (public methods of TransactionService, specific method, return type, parameters, package, `*` and `..`)
- [ ] `within()` (package-level and class-level)
- [ ] `@annotation()` (`@TrackTransaction`)
- [ ] `@within()` (`@Monitored`)
- [ ] `@target()` (`@Auditable`); explain `@target` vs `@within`
- [ ] `args()` (String, BigDecimal, multiple, Object); runtime matching
- [ ] `@args()` (`@SensitiveData`); explain `args` vs `@args`
- [ ] `this()` (proxy type, interface-based proxy)
- [ ] `target()` (actual target type); explain `this` vs `target`
- [ ] One test per designator; README update

### Phase 6: Custom annotations
For each: why needed, how to create, `@Target`, `@Retention`, `ElementType`, how to apply, how to read it in AOP, matching pointcut. Do not create unused annotations.
- [ ] `@TrackExecution`
- [ ] `@TrackTransaction`
- [ ] `@RequiresPermission`
- [ ] `@Auditable`
- [ ] `@Monitored`
- [ ] `@SensitiveData`
- [ ] Apply to banking services, connect to pointcuts, test annotation matching; README update

### Phase 7: Real-world aspects
- [ ] `LoggingAspect`: method, class, args, execution, results; suitable levels; no passwords, personal or confidential data
- [ ] `PerformanceAspect`: `@Around` timing, configurable slow threshold
- [ ] `SecurityAspect`: `@RequiresPermission` on withdraw and transfer; meaningful authorization exception (403); educational only
- [ ] `ExceptionAspect`: `@AfterThrowing`; log exception type and failed operation; no sensitive data; do not swallow exceptions
- [ ] `AuditAspect`: `@AfterReturning` for deposit, withdrawal, transfer; capture transaction IDs and metadata; audit logging is not DB atomicity
- [ ] Update Postman collection for the permission header; tests; README update

### Phase 8: Advanced AOP
Each with a banking scenario.
- [ ] Multiple aspects on one method
- [ ] `@Order` and execution ordering
- [ ] Combining pointcuts with `&&`, `||`, `!`
- [ ] Reusable `@Pointcut` / named pointcut methods
- [ ] Pointcut, advice and annotation parameter binding
- [ ] Proxy limitations; self-invocation problem
- [ ] Final class and final method limitations
- [ ] JDK proxy vs CGLIB
- [ ] Spring AOP vs AspectJ
- [ ] AOP with `@Transactional`
- [ ] Exception propagation through aspects
- [ ] Tests (including the self-invocation limitation); README update

### Phase 9: Final testing
- [ ] Test all APIs, aspects and pointcuts
- [ ] Verify console logs
- [ ] Verify database records
- [ ] Verify transaction rollback
- [ ] Fix any bugs; `./mvnw verify` green

### Phase 10: Documentation
- [ ] Complete README (intro, objectives, stack, architecture, folder structure, DB setup, install/run, API docs, AOP concepts, aspect execution flow, testing, example requests/responses)
- [ ] `AOP_LEARNING_GUIDE.md`: map every AOP concept to Java class, aspect class, pointcut expression, API endpoint, expected console output (copied from real runs)

## Design decisions
- Existing business code stays unchanged except for adding marker annotations in Phase 6.
- Demo aspects are gated behind `aop.demo.enabled` so the real aspects' logs stay readable; tests turn them on.
- Security is an educational header-based permission check (`X-User` / `X-Permissions`), not real authentication.
- Spring Boot defaults to CGLIB, so `this()` vs `target()` and JDK-proxy demos use a small interface-backed demo bean.
- Never log email or other personal data.

## Rules to follow throughout
Work phase by phase; compile before moving on; run tests after each major feature; never claim a feature works without testing it; explain root cause of any error; keep earlier functionality working; no unnecessary technologies; beginner-friendly but professional.
