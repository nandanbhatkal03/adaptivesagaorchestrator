# Known technical debt

| # | Item | Why it exists | Plan |
|---|---|---|---|
| ~~TD-1~~ | ~~ArchUnit rules use `allowEmptyShould(true)`~~ | | **Done in M4**: every layer has classes; the flag is removed |
| TD-2 | A single RabbitMQ user (`saga`, administrator) shared by all services | Enough for local M3 | Add one least-privilege user per service (write to its exchange, read its queue) by M6 |
| ~~TD-3~~ | ~~No seed data for products and stock~~ | | **Done in M4**: `demo` profile adds `db/demo/R__demo_stock.sql` (inventory) |
| ~~TD-4~~ | ~~`Jenkinsfile` never run as a pipeline~~ | | **Done 2026-12-21**: local Jenkins 2.580.3 controller + `podman-jdk25` agent (`infrastructure/ci`); build #1 of `m5-failure-aware-policy` green, 183 tests including the end-to-end module |
| TD-5 | JDK warns about a dynamically loaded agent (byte-buddy, via Mockito/Spring test support) | JDK 21+ warns about dynamic agent loading. M4 tests use no Mockito mocks, but the warning still appears | Configure the agent as `-javaagent` in Surefire/Failsafe, or confirm it is harmless, in M5 |
| ~~TD-6~~ | ~~Structured logging with MDC~~ | | **Done in M4**: MDC (`sagaId`, `correlationId`, `stepName`) in every service's log pattern; JSON logs with the `json` profile |
| TD-7 | Spring Security not yet on the classpath | M4 exposes only public order/saga endpoints; no admin or internal endpoints exist yet | Add in M6 together with `/api/admin/**` (manual-intervention resolution) |
| TD-9 | On JDK 25, Spotless prints a `sun.misc.Unsafe::staticFieldBase` deprecation warning (from `com.diffplug.spotless.java.ModuleHelper` in spotless-lib 4.12.0) | Spotless still calls a deprecated JDK API; plugin 3.12.0 is the newest release | Harmless for now; upgrade once a release stops using it |
| TD-10 | `.github/modernize/` (output of the Java upgrade tool) is git-ignored rather than committed | Tool working files and logs, not project artefacts | ADR-0006 records its result |
| TD-11 | If the orchestrator crashes, or its database call fails, after the relay publishes a command but before `onCommandPublished` commits, the step stays `COMMAND_PUBLISHED` and its timeout never starts | M4 restart recovery is `OUTBOX_ONLY` (ADR-0007 §4) | Restart recovery in M7 (`saga.restart-recovery.mode=FULL`) |
| TD-12 | springdoc (`/v3/api-docs`, Swagger UI) is enabled by default | Useful for local development | Disable outside development (`springdoc.api-docs.enabled=false`) or protect it with Spring Security in M6 |
| TD-13 | The T02 transient-fault counter (`FailFirstAttempts`, `fault` profile) is in memory | Enough for deterministic M4 tests | Replaced by the configurable fault hooks in M6; a payment-service restart resets it |
| ~~TD-14~~ | ~~A reply does not say which attempt it answers~~ | | **Done in M5**: envelope schema v2 adds `causationId`; failures answering a superseded attempt are ignored ([ADR-0008](adr/0008-envelope-v2-causation-id.md)) |
| TD-15 | Licences of the 71 pinned Jenkins plugins not checked one by one | Jenkins core is MIT; the plugins are only CI tooling, not shipped with the prototype | Check each plugin licence on plugins.jenkins.io before the thesis submission (M8) |
