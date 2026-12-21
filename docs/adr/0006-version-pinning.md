# ADR-0006: Version pinning and toolchain

- Status: Accepted
- Date: 2026-12-17 (versions checked on this date)

## Context

The experiments must be reproducible (G6), and the blueprint requires an open-source toolchain (§10). Spring Boot 4.2.0 and Spring Cloud 2026.0.0 are released, but the build prompt (§7) asks for **Boot 4.1.x with a compatible Spring Cloud 2025.1.x**, and not Boot 4.2 together with Gateway.

## Decision

### Java baseline: Java 25 LTS (amended 2026-12-17)

The first M3 build was Java 21, the build prompt's baseline. On 2026-12-17 the project owner chose **Java 25 LTS**, which blueprint §10.5 allows once dependencies are confirmed compatible. A Java upgrade tool made the `pom.xml` change; its record is under `.github/modernize/java-upgrade/20261217115211/`. The compatibility evidence, checked the same day:

| Component | Java 25 support | Source |
|---|---|---|
| Spring Boot 4.1.3 | "requires at least Java 17 and is compatible with versions up to and including Java 27" | docs.spring.io/spring-boot/4.1/system-requirements.html |
| JaCoCo 0.8.16 | Official Java 25 support since 0.8.14 | jacoco.org change history |
| ArchUnit 1.5.1 | Java 25 class files supported since 1.4.1 | ArchUnit release notes |
| Spotless 3.12.0 + palantir-java-format 2.103.0 | Runs; Spotless (spotless-lib `ModuleHelper`) prints a `sun.misc.Unsafe` deprecation warning on JDK 25 | Observed (tech debt TD-9) |
| Testcontainers, Hibernate, Mockito, Spring AMQP (Boot-managed) | Whole M3 suite green on JDK 25 | `./mvnw clean verify`, 2026-12-17 |

The compiler release, `java.version` and the enforcer range `[25,26)` are set in the parent POM.

### Spring line

| Item | Pinned | Evidence |
|---|---|---|
| Spring Boot | **4.1.3** (parent `spring-boot-starter-parent`) | Latest 4.1.x on Maven Central, 2026-12-17 |
| Spring Cloud | **2025.1.6** (BOM imported in the parent POM; used by `api-gateway` through `spring-cloud-starter-gateway-server-webmvc`). Moved from 2025.1.5 on 2026-12-21 because its Gateway 5.0.6 fixes five CVEs that 5.0.5 has, among them CVE-2026-59461 (Forwarded header injection through the Host header). Its BOM on Maven Central pins Gateway and Commons 5.0.6. Same 2025.1.x train, so the official Boot 4.1.x mapping still applies | The official matrix at spring.io/projects/spring-cloud maps "2025.1.x aka Oakwood → 4.0.x, 4.1.x (Starting with 2025.1.2)". No row exists for 2026.0.x or Boot 4.2.x. Gateway 5.0.6 release page lists the CVEs. Full build green on 2026-12-21 |
| springdoc-openapi | **3.1.1** (used by `saga-orchestrator` since M4) | 3.1.1's parent is `spring-boot-starter-parent` 4.1.0. Versions 3.2.x and 3.3.0 are built on Boot 4.2.0, so they are not used |

Everything the Boot 4.1.3 BOM manages uses **the BOM's version, with no overrides**: Spring Framework 7.0.11, Spring AMQP 4.1.3, Spring Security 7.1.3, Hibernate 7.4.15.Final, Jackson 3.1.8, PostgreSQL JDBC 42.7.14, Flyway 12.4.0, Testcontainers 2.0.5, JUnit Jupiter 6.0.3, Mockito 5.23.0, AssertJ 3.27.7, Awaitility 4.3.0, Micrometer 1.17.3, and the Maven Enforcer, Surefire and Failsafe plugins.

### Schema migrations: Flyway instead of Liquibase (deviation from the blueprint)

Every Boot 4.x release manages Liquibase 5.x, and `liquibase-core` 5.0.4 is licensed **FSL-1.1-ALv2**, as declared in its published POM. That licence is source-available, not OSI open source. Liquibase 4.33.0 is Apache-2.0, but Boot 4 was never released against it, and forcing it would go against the "don't force incompatible versions" rule. **Decision (approved by the project owner 2026-12-17): Flyway 12.4.0** (Apache-2.0, Boot-managed) with plain SQL migrations per service. The parent POM bans `org.liquibase:*`.

### Not in the Boot BOM, pinned explicitly

| Item | Version | Licence |
|---|---|---|
| ArchUnit (`archunit`, used with plain JUnit tests) | 1.5.1 | Apache-2.0 |
| Spotless Maven plugin | 3.12.0 | Apache-2.0 |
| palantir-java-format | 2.103.0 | Apache-2.0 |
| JaCoCo Maven plugin | 0.8.16 | EPL-2.0 |
| Maven Wrapper (only-script) | 3.3.4 | Apache-2.0 |
| slf4j-simple (test scope, `integration-tests` only; version from the Boot BOM) | Boot-managed | MIT |
| Apache Maven (via wrapper) | 3.9.16, `distributionSha256Sum` pinned for the **`-bin.zip`** (first checked against Maven Central's SHA-512). On POSIX the wrapper uses the zip only if `unzip` is installed; otherwise it fetches the `.tar.gz`, which fails the check. So `unzip` is a prerequisite (verified on Linux 2026-12-18) | Apache-2.0 |

Resilience4j (M5/M6) and the OpenTelemetry instrumentation (M7) will be checked against Boot 4.1 when they are introduced, then added here.

### Container images (tag and digest)

| Image | Tag | Digest |
|---|---|---|
| PostgreSQL | `postgres:18.7-trixie` | `sha256:768da55bc59463b98ff61568830df30af8bd092a37cd58b96de65ce3ceb8b2a1` |
| RabbitMQ | `rabbitmq:4.4.2-management` | `sha256:55a4d0c7057da93a9888eaba861745a673c863b6fd161e2bb01f0de4802c1df5` |

Local CI (`infrastructure/ci`, from 2026-12-21; base images of locally built images):

| Image | Tag | Digest |
|---|---|---|
| Jenkins controller | `jenkins/jenkins:2.580.3-lts-jdk25` (newest LTS, 2026-11-25; Java 25 supported from LTS 2.541.1) | `sha256:4d85f6cf5a8939647921564952d12a5a761f32a3bc520c2f4e5c3cafa7ea660f` |
| Jenkins inbound agent | `jenkins/inbound-agent:3398.v6017b_7079644-1-jdk25` (Debian 13, Temurin 25.0.5.1; adds only `unzip`) | `sha256:347facce94e4964de97e31a73bdeb70357c9360ff535a21d93d1e206c8210fff` |

Jenkins plugins are pinned in `infrastructure/ci/controller/plugins.txt`: six chosen ones (`configuration-as-code`, `job-dsl`, `workflow-aggregator`, `git`, `junit`, `timestamper`) and their 65 dependencies at the versions `jenkins-plugin-cli` resolved for 2.580.3 on 2026-12-21. Jenkins core is MIT-licensed. The plugin licences have not been checked one by one yet (TD-15).

Compose uses `tag@digest`. Testcontainers uses the same tags, passed from the parent POM (`test.postgres.image`, `test.rabbitmq.image`).

### Development toolchain (recorded for the experiment report)

| Item | Version |
|---|---|
| JDK | Eclipse Temurin 25.0.5.1+2 (LTS), checksum-verified. Temurin 21.0.13.1+2 was used for the first M3 build |
| OS | Windows 11 Pro 10.0.26300; WSL 3.0.5 (kernel 6.18.58.1-1) |
| Container runtime | Podman client 5.8.10, rootful machine running server 5.8.11 (seen 2026-12-18; 4 vCPU, 6 GB RAM) |
| Compose provider | docker-compose v5.8.1 (Apache-2.0), called by `podman compose` |

## Consequences

- Upgrades happen deliberately, one ADR amendment at a time. A move to Boot 4.2 waits for an official Spring Cloud mapping.
- The experiment environment snapshot (M8) is taken from this table plus `mvnw -v` and `podman info`.
