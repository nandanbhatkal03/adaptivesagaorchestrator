# Known technical debt

| # | Item | Why it exists | Plan |
|---|---|---|---|
| ~~TD-1~~ | ~~ArchUnit rules use `allowEmptyShould(true)`~~ | | **Done in M4**: every layer has classes; the flag is removed |
| TD-2 | A single RabbitMQ user (`saga`, administrator) shared by all services | Enough for local M3 | Add one least-privilege user per service (write to its exchange, read its queue) by M6 |
| ~~TD-3~~ | ~~No seed data for products and stock~~ | | **Done in M4**: `demo` profile adds `db/demo/R__demo_stock.sql` (inventory) |
| TD-4 | `Jenkinsfile` passed the declarative linter (Jenkins 2.580.3, 2026-12-18) but has never been run as a pipeline | No Jenkins agent with JDK 25 + container runtime in this environment | Run it on such an agent when one is available |
| TD-5 | JDK warns about a dynamically loaded agent (byte-buddy, via Mockito/Spring test support) | JDK 21+ warns about dynamic agent loading. M4 tests use no Mockito mocks, but the warning still appears | Configure the agent as `-javaagent` in Surefire/Failsafe, or confirm it is harmless, in M5 |
| ~~TD-6~~ | ~~Structured logging with MDC~~ | | **Done in M4**: MDC (`sagaId`, `correlationId`, `stepName`) in every service's log pattern; JSON logs with the `json` profile |
| TD-7 | Spring Security not yet on the classpath | M4 exposes only public order/saga endpoints; no admin or internal endpoints exist yet | Add in M6 together with `/api/admin/**` (manual-intervention resolution) |
| TD-9 | On JDK 25, Spotless prints a `sun.misc.Unsafe::staticFieldBase` deprecation warning (from `com.diffplug.spotless.java.ModuleHelper` in spotless-lib 4.12.0) | Spotless still calls a deprecated JDK API; plugin 3.12.0 is the newest release | Harmless for now; upgrade once a release stops using it |
| TD-10 | `.github/modernize/` (output of the Java upgrade tool) is git-ignored rather than committed | Tool working files and logs, not project artefacts | ADR-0006 records its result |
| TD-11 | If the orchestrator crashes, or its database call fails, after the relay publishes a command but before `onCommandPublished` commits, the step stays `COMMAND_PUBLISHED` and its timeout never starts | M4 restart recovery is `OUTBOX_ONLY` (ADR-0007 §4) | Restart recovery in M7 (`saga.restart-recovery.mode=FULL`) |
| TD-12 | springdoc (`/v3/api-docs`, Swagger UI) is enabled by default | Useful for local development | Disable outside development (`springdoc.api-docs.enabled=false`) or protect it with Spring Security in M6 |
| TD-13 | The T02 transient-fault counter (`FailFirstAttempts`, `fault` profile) is in memory | Enough for deterministic M4 tests | Replaced by the configurable fault hooks in M6; a payment-service restart resets it |
| TD-14 | A reply does not say which attempt it answers. After a timeout, a late `OperationFailed` from attempt 1 is counted against attempt 2. On the last attempt this can start compensation while that attempt still succeeds, leaving its effect in place | The envelope has no causation ID; every attempt shares one idempotency key | Add `causationId` (the command's `messageId`) to the envelope and ignore failure replies to superseded attempts. This changes the message contract, so it needs the owner's decision (proposed for M5) |
