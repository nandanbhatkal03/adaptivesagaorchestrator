# Known technical debt

| # | Item | Why it exists | Plan |
|---|---|---|---|
| TD-1 | ArchUnit rules use `allowEmptyShould(true)` | The hexagonal packages hold only `package-info` in M3 | Remove in M4, once each layer has classes |
| TD-2 | A single RabbitMQ user (`saga`, administrator) shared by all services | Enough for local M3 | Add one least-privilege user per service (write to its exchange, read its queue) by M6 |
| TD-3 | No seed data for products and stock | Schema only in M3 | Add a seed migration, or a `demo` profile with seed data, in M4 for T01/T10 |
| TD-4 | `Jenkinsfile` not run | No Jenkins instance in this environment | Run it on a Jenkins agent with Podman/Docker when one is available |
| TD-5 | Mockito warns that it self-attaches as a Java agent | JDK 21+ warns about dynamic agent loading; Mockito is not used yet | Configure Mockito as a `-javaagent` in Surefire when the first mocks arrive (M4/M5) |
| TD-6 | Structured (JSON) logging with MDC (`sagaId`, `correlationId`, `stepName`) not configured | No message handling yet | Add in M4 together with the handlers |
| TD-7 | Spring Security not yet on the classpath | No protected endpoints exist in M3 | Add with `/internal/**` and `/api/admin/**` (M4/M6) |
| TD-8 | The page range and DOI of the Garcia-Molina & Salem citation are from memory | No ACM Digital Library access here | Check before the survey article is submitted |
| TD-9 | On JDK 25, Spotless prints a `sun.misc.Unsafe::staticFieldBase` deprecation warning (from `com.diffplug.spotless.java.ModuleHelper` in spotless-lib 4.12.0) | Spotless still calls a deprecated JDK API; plugin 3.12.0 is the newest release | Harmless for now; upgrade once a release stops using it |
| TD-10 | `.github/modernize/` (output of the Java upgrade tool) is git-ignored rather than committed | Tool working files and logs, not project artefacts | ADR-0006 records its result |
