# Failure-Aware Adaptive Saga Orchestration for Reliable Distributed Transactions in Event-Driven Microservices

> **Project repository:** `adaptivesagaorchestrator`  
> **Repository naming rule:** lowercase letters only (`a-z`); no spaces, digits, uppercase letters, or punctuation.  
> **Domain:** Enterprise Backend Engineering, Microservices, Event-Driven Architecture, Distributed Systems  
> **Primary language/framework:** Java with Spring Boot  
> **Project courses:** Project Work-I Phase (MCSP34) and Project Work-II Phase (MCSP41)  
> **Document status:** Initial project blueprint; refine with the project guide after the complete literature survey.  
> **Research references checked:** 17 December 2026

---

## 1. Project Overview

### 1.1 Project Title

**Failure-Aware Adaptive Saga Orchestration for Reliable Distributed Transactions in Event-Driven Microservices**

### 1.2 Repository Name

```text
adaptivesagaorchestrator
```

### 1.3 Domain and Subdomains

- Enterprise Backend Engineering
- Microservices Architecture
- Event-Driven Architecture (EDA)
- Distributed Transaction Management
- Fault Tolerance and Recovery
- Data Consistency and Reliability Engineering

### 1.4 Abstract

Modern enterprise applications increasingly use microservices, in which business capabilities are split across independently deployable services with separately managed data stores. A business operation such as placing an order may involve inventory reservation, payment authorization, shipment creation, and notification. Since these operations span independent databases and services, a traditional single-database ACID transaction cannot normally coordinate the entire workflow. The Saga pattern addresses this problem by decomposing a distributed business transaction into local transactions and defining compensating operations for failures. However, Saga workflows still need careful handling of transient faults, permanent business failures, message redelivery, ambiguous operation outcomes, compensation failures, and orchestrator restarts.

This project proposes a **failure-aware adaptive Saga orchestration system** implemented with Java and Spring Boot. A custom orchestrator will persist Saga execution state, classify observed failure outcomes, and select a recovery action using explicit policies. Depending on the failure class and transaction state, the system will retry with bounded exponential backoff and jitter, defer execution, verify an ambiguous operation outcome, initiate compensating transactions, or escalate the Saga for manual intervention. Durable state management, transactional outbox/inbox records, idempotency keys, and message deduplication will be used to improve recovery safety. An event-driven e-commerce workflow involving Order, Inventory, Payment, and Shipping services will serve as the experimental use case.

The proposed approach will be evaluated against a conventional fixed-policy Saga baseline under controlled fault-injection scenarios. Evaluation will measure transaction completion and consistency, recovery time, compensation success, duplicate side effects, unresolved transactions, throughput, latency, and resource consumption. The intended contribution is a transparent, testable recovery-policy design and its experimental evaluation—not a claim that the Saga pattern, adaptive orchestration, outbox, or idempotency is individually new.

### 1.5 Purpose

The purpose of this project is to design, implement, and experimentally evaluate a reliable distributed transaction management system for event-driven microservices. The system will demonstrate how an orchestrator can make recovery decisions based on the type and state of a failure instead of applying the same retry or compensation action to every failure.

### 1.6 Problem Statement

In an event-driven microservices architecture, a single business transaction may involve multiple services, each maintaining its own database. When a service, network connection, message broker, or application operation fails, the distributed transaction may remain partially completed. Fixed retry policies can waste resources or repeat unsafe operations, while premature compensation can reverse work that may actually have succeeded. Duplicate message delivery and orchestrator restarts can also cause repeated side effects or leave transactions in an unresolved state. Therefore, a failure-aware orchestration mechanism is required to classify failures, select safe recovery actions, durably track transaction progress, and restore the business workflow to a valid terminal state.

### 1.7 Aim

To develop and evaluate a Spring Boot-based adaptive Saga orchestration platform that improves the reliability and recoverability of distributed business transactions in event-driven microservices.

### 1.8 Proposed Research Contribution

The project will investigate a **policy-driven recovery model** with the following focus:

1. A documented failure taxonomy that distinguishes transient infrastructure failures, permanent business failures, ambiguous outcomes, duplicate deliveries, and compensation failures.
2. A deterministic policy engine that selects retry, defer, outcome verification, compensation, or manual escalation based on failure classification, attempt history, and persisted Saga state.
3. Durable recovery across message redelivery and orchestrator restart, with idempotent command processing and explicit compensation tracking.
4. A controlled experimental comparison between a fixed-policy baseline and the proposed policy-driven recovery mechanism.

**Research novelty caution:** Adaptive Saga designs, compensation optimization, outbox-based delivery, and idempotency are already discussed in prior work. A 2026 IEEE paper is particularly close to the broad problem area. The final novelty claim must therefore be based on a deeper review of that paper and related work. The defensible project contribution should be framed around the specific failure-classification policy, safe handling of ambiguous outcomes, restart recovery, experimental design, and measured results implemented in this project.

---

## 2. Background and Motivation

### 2.1 Why Distributed Transactions Are Difficult

A microservice owns its business logic and data. An operation such as order placement may therefore update several independent databases. A local database transaction can protect changes within one service, but it does not automatically provide one atomic transaction across all participating services.

For example, an order workflow may involve:

1. Creating an order.
2. Reserving inventory.
3. Authorizing payment.
4. Creating a shipment.
5. Marking the order as completed.

If payment authorization succeeds but shipment creation fails, the system must decide whether to retry shipment creation or compensate earlier work. If a payment request times out, the outcome may be ambiguous: payment might have been accepted even though the response was lost. Blindly repeating the operation could create a duplicate charge unless the operation is idempotent or its outcome is checked first.

### 2.2 Saga Pattern

A Saga is a sequence of local transactions coordinated to achieve a business workflow across multiple services. Each local transaction commits within its own service. If a later step cannot be completed, compensating transactions are executed to semantically reverse completed business actions where possible.

Two common coordination styles are:

- **Choreography:** Services react to events and coordinate without a central controller.
- **Orchestration:** A central Saga orchestrator directs the workflow, records its state, and decides which participant should execute next.

This project uses orchestration because the selected workflow requires centralized visibility of step status, retry decisions, compensation order, and recovery progress.

### 2.3 Important Consistency Clarification

Saga does **not** provide global ACID atomicity or isolation across all service databases. It normally provides eventual business consistency through forward recovery and compensating actions. A compensation is a new business operation, not a database rollback. Some operations (for example, an email already delivered) may not be reversible. The project will therefore define explicit business invariants and terminal states rather than claim global ACID transactions.

---

## 3. Objectives

The project is divided into two phases, following the MCSP34 and MCSP41 course requirements. Each phase contains exactly three primary objectives.

### 3.1 Project Work-I Phase — MCSP34

**Objective 1 — Literature Survey and Research Problem Identification**  
Conduct a structured literature survey on microservices, distributed transactions, Saga orchestration and choreography, compensation mechanisms, event delivery, idempotency, and fault recovery. Compare existing approaches using functional and performance parameters, identify limitations, and formulate a researchable problem statement and candidate research gap.

**Objective 2 — Requirements Analysis and System Design**  
Define the proposed system's functional and non-functional requirements and prepare the Software Requirements Specification (SRS). Design the high-level and low-level architecture, service responsibilities, event contracts, Saga state model, failure taxonomy, recovery-policy rules, database design, and interaction diagrams.

**Objective 3 — Baseline Prototype and Preliminary Feasibility Study**  
Develop an initial Spring Boot microservices prototype with a conventional fixed-policy Saga workflow. Demonstrate normal transaction execution, basic failure handling, and compensating operations. Record preliminary observations and prepare the literature-survey research paper draft and Phase-I report.

**Expected MCSP34 deliverables:**

- Literature search strategy and paper collection.
- Literature comparison matrix and review of literature.
- Validated research gap and finalized problem statement.
- Three Project Work-I objectives and methodology.
- SRS document.
- Initial HLD and LLD documents.
- Architecture, sequence, activity, and state diagrams.
- Working baseline prototype.
- Preliminary test results and Phase-I demonstration.
- Literature-survey research article draft.
- Project Work-I report and weekly progress records.

### 3.2 Project Work-II Phase — MCSP41

**Objective 1 — Design and Implementation of the Adaptive Recovery Mechanism**  
Extend the baseline orchestrator with failure classification, policy-driven retry and deferral, ambiguous-outcome verification, compensation tracking, idempotency, duplicate-message handling, and durable recovery after orchestrator restart.

**Objective 2 — Integration, Testing, and Validation**  
Integrate the orchestrator with the participating Spring Boot microservices and RabbitMQ. Perform unit, integration, concurrency, fault-injection, and restart-recovery testing. Verify that the system reaches valid terminal states and preserves the defined business invariants.

**Objective 3 — Performance Evaluation and Original Research Article**  
Compare the proposed policy-driven approach against the fixed-policy baseline using controlled workloads and repeatable experiments. Analyze transaction completion, recovery time, compensation success, duplicate side effects, unresolved Sagas, throughput, latency, and resource consumption. Prepare the original-work research article and final Phase-II report.

**Expected MCSP41 deliverables:**

- Complete adaptive Saga orchestration platform.
- Independently deployable microservices and durable transaction state.
- Automated unit and integration tests.
- Fault-injection and load-testing scripts.
- Comparative tables, graphs, and result analysis.
- Original-work research article draft/submission, subject to guide approval.
- Final source code, technical documentation, and demonstration.
- Project Work-II report and weekly progress records.

---

## 4. Research Questions

The following questions will guide the implementation and evaluation:

- **RQ1:** Does failure classification and policy-driven recovery select more appropriate recovery actions than a fixed retry/compensation policy under the defined fault scenarios?
- **RQ2:** Does durable Saga state combined with idempotent message processing reduce duplicate business side effects and unresolved transactions after message redelivery or orchestrator restart?
- **RQ3:** What is the effect of the proposed recovery mechanism on recovery time, throughput, tail latency, and resource consumption?

These questions are intended to be answered from experimental results. Do not assume the proposed system will outperform the baseline before testing it.

---

## 5. Previous Literature — IEEE Publications

The following publications are relevant to the project. IEEE Xplore/DOI links are supplied wherever available. Some full texts may require institutional access. Review the complete paper—not only its abstract—before using it as evidence in the final literature-survey paper.

### 5.1 Core IEEE Papers

| Ref. | Paper and publication details | Relevance to this project | Important observation for the review |
|---|---|---|---|
| **[IEEE-1]** | K. M. Koyya and B. Muthukumar, **“A Survey of Saga Frameworks for Distributed Transactions in Event-driven Microservices,”** 2022 International Conference on Smart Technologies and Computing Electrical Systems (ICSTCEE), 2022. [DOI: 10.1109/ICSTCEE56972.2022.10099533](https://doi.org/10.1109/ICSTCEE56972.2022.10099533) | Directly covers Saga frameworks for event-driven microservices and compares framework options across Java, Python, and Node.js. | Useful for identifying implementation-framework capabilities and the need to separate transaction coordination from business logic. |
| **[IEEE-2]** | S. Speth, S. Stieß, and S. Becker, **“A Saga Pattern Microservice Reference Architecture for an Elastic SLO Violation Analysis,”** 2022 IEEE 19th International Conference on Software Architecture Companion (ICSA-C), pp. 116–119, 2022. [DOI: 10.1109/ICSA-C54293.2022.00029](https://doi.org/10.1109/ICSA-C54293.2022.00029) | Particularly relevant to the selected Java/Spring Boot implementation. Presents a Saga microservice reference architecture using Spring Boot and Eventuate Tram, with metrics and distributed tracing. | Provides a useful reference architecture and observability baseline. The project must differentiate its custom recovery-policy contribution from existing adaptive/SLO-oriented architecture work. |
| **[IEEE-3]** | A. Megargel, C. M. Poskitt, and V. Shankararaman, **“Microservices Orchestration vs. Choreography: A Decision Framework,”** 2021 IEEE 25th International Enterprise Distributed Object Computing Conference (EDOC), pp. 134–141, 2021. [DOI: 10.1109/EDOC52215.2021.00024](https://doi.org/10.1109/EDOC52215.2021.00024) | Compares choreography and orchestration using factors such as coupling, communication, visibility, and design trade-offs. | Supports the justification for selecting orchestration for workflows requiring centralized state and recovery visibility. |
| **[IEEE-4]** | G. Zhang, K. Ren, J.-S. Ahn, and S. Ben-Romdhane, **“GRIT: Consistent Distributed Transactions Across Polyglot Microservices with Multiple Databases,”** 2019 IEEE 35th International Conference on Data Engineering (ICDE), 2019. [DOI: 10.1109/ICDE.2019.00230](https://doi.org/10.1109/ICDE.2019.00230) | Presents an alternative distributed-transaction approach using deterministic database technologies and optimistic concurrency control. | Useful as a contrasting transaction model. It helps explain why this project investigates Saga-based eventual consistency rather than implementing a global serializable transaction system. |
| **[IEEE-5]** | A. Nadeem and M. Z. Malik, **“A Case for Microservices Orchestration Using Workflow Engines,”** 2022 IEEE/ACM 44th International Conference on Software Engineering: New Ideas and Emerging Results (ICSE-NIER), 2022. [DOI: 10.1109/ICSE-NIER55298.2022.9793520](https://doi.org/10.1109/ICSE-NIER55298.2022.9793520) | Studies orchestration using workflow engines and compares the debugging experience with a choreographed microservices benchmark. | Motivates centralized workflow visibility and testability. The proposed project differs by implementing and evaluating a custom, bounded recovery-policy engine rather than simply adopting a workflow engine. |
| **[IEEE-6]** | G. Babin, Y. Aït-Ameur, and M. Pantel, **“Formal Verification of Runtime Compensation of Web Service Compositions: A Refinement and Proof Based Proposal with Event-B,”** 2015 IEEE International Conference on Services Computing (SCC), 2015. [DOI: 10.1109/SCC.2015.23](https://doi.org/10.1109/SCC.2015.23) | Examines correctness of runtime compensation and preservation of invariants in service compositions. | Useful for motivating explicit business invariants and verifying compensation outcomes. It is an earlier web-service composition study, not a direct Spring Boot microservices implementation. |
| **[IEEE-7]** | P. Jamshidi, C. Pahl, N. C. Mendonça, J. Lewis, and S. Tilkov, **“Microservices: The Journey So Far and Challenges Ahead,”** *IEEE Software*, vol. 35, no. 3, pp. 24–35, May/June 2018. [DOI: 10.1109/MS.2018.2141039](https://doi.org/10.1109/MS.2018.2141039) | Provides broader background on microservices evolution, autonomy, scalability, and architectural challenges. | Useful as foundational background, but should be supplemented with more recent distributed transaction and Saga research. |
| **[IEEE-8]** | J. Chen, **“Distributed Transaction Processing and Consistency Guarantee of E-Commerce Transaction Systems under Cloud-Native Architecture,”** 2026 5th International Conference on Distributed Computing and Electrical Circuits and Electronics (ICDCECE), 3–4 July 2026. [DOI: 10.1109/ICDCECE68961.2026.11645832](https://doi.org/10.1109/ICDCECE68961.2026.11645832) | Highly relevant and recent. The indexed abstract describes Saga orchestration, outbox-based event delivery, idempotent tokens, transaction intent logs, consistency scoring, dynamic compensation, and fault-injection evaluation. | **Critical overlap to study.** Do not claim that combining Saga, outbox, idempotency, dynamic compensation, and fault injection is itself a novel contribution. Refine the project around its exact recovery-classification policy, ambiguous-outcome handling, restart safety, and measurable evaluation, after reading the full paper. |
| **[IEEE-9]** | Y. Li and J. Li, **“Distributed Business Systems: A Five-Layer Review of Correctness, Deployment, and Cost,”** 2026 23rd International Computer Conference on Wavelet Active Media Technology and Information Processing (ICCWAMTIP), 19–21 September 2026. [DOI: 10.1109/ICCWAMTIP72078.2026.11769259](https://doi.org/10.1109/ICCWAMTIP72078.2026.11769259) | A recent review connecting business correctness, Saga, transactional outbox, idempotency, deployment, observability, and operational cost. | Useful to build a broader comparison framework and avoid overclaiming exactly-once delivery or global consistency. |

### 5.2 Additional Non-IEEE Research Papers (Use as Supporting Literature)

These papers are relevant, but they must **not** be described as IEEE publications.

| Ref. | Paper and publication details | Relevance and review notes |
|---|---|---|
| **[SUP-1]** | E. Daraghmi, C.-P. Zhang, and S.-M. Yuan, **“Enhancing Saga Pattern for Distributed Transactions within a Microservices Architecture,”** *Applied Sciences*, vol. 12, no. 12, 6242, 19 June 2022. [DOI: 10.3390/app12126242](https://doi.org/10.3390/app12126242) · [Open full text](https://www.mdpi.com/2076-3417/12/12/6242) | Studies the lack of isolation in Saga and proposes quota-cache and commit-sync mechanisms. It is useful for discussing concurrent access and visibility of incomplete transactions. It does not establish global ACID semantics for ordinary Saga implementations. |
| **[SUP-2]** | A. Mishra, **“ASO-Saga: Adaptive Saga Orchestration with Parallel Execution and Batched Compensation for Distributed Transactions in Enterprise Microservices,”** *Journal of Information Systems Engineering and Management*, vol. 9, no. 4s, 30 December 2024. [DOI: 10.52710/jisem.v9i4s.15322](https://doi.org/10.52710/jisem.v9i4s.15322) · [Article page](https://jisem-journal.com/index.php/journal/article/view/15322) | Directly investigates adaptive orchestration, parallel execution, and batched idempotent compensation. It reports comparison with sequential orchestration and choreography. This is a close non-IEEE related work that must be discussed when defining the proposed contribution. |

### 5.3 Literature Search Notes

For the formal literature-survey paper, expand this initial set using IEEE Xplore, ACM Digital Library, SpringerLink, ScienceDirect, and Google Scholar. Suggested search strings:

```text
("Saga pattern" OR "Saga orchestration") AND microservices AND failure recovery
("distributed transactions" AND microservices) AND compensation
("event-driven microservices" AND idempotency AND outbox)
("Saga" AND "ambiguous outcome" OR "unknown outcome")
("microservices" AND "orchestrator restart" AND recovery)
("fault injection" AND Saga AND microservices)
("Spring Boot" AND Saga AND event-driven architecture)
```

Record the databases searched, search date, search strings, inclusion/exclusion criteria, publication year, and number of papers screened. Do not invent a systematic-review count unless the search has actually been performed and documented.

---

## 6. Review of Literature

### 6.1 Review and Synthesis

**[IEEE-1] Saga framework survey:** Koyya and Muthukumar survey Saga frameworks for event-driven microservices across several language ecosystems. The paper is directly relevant to choosing the implementation approach and highlights the complexity of handling asynchronous interactions and error management. It also points to the value of separating transaction coordination from business logic. This project follows that separation by implementing a dedicated orchestrator and keeping business operations inside the participant services.

**[IEEE-2] Saga reference architecture:** Speth, Stieß, and Becker present a Saga-based microservices reference architecture implemented using Java Spring Boot and Eventuate Tram. Its use of metrics, tracing, and SLO-oriented analysis makes it a strong implementation reference for this project. However, using Spring Boot and adding observability is not, by itself, a research contribution. The proposed system therefore concentrates on a separately testable recovery-policy engine and restart-safe recovery behavior.

**[IEEE-3] Orchestration versus choreography:** Megargel, Poskitt, and Shankararaman provide a decision framework for choosing between orchestration and choreography. Their work discusses trade-offs including coupling, communication, and visibility. The present project selects orchestration because a central component is useful for maintaining the Saga state machine, tracking participant results, and deciding recovery actions across a multi-step business workflow.

**[IEEE-4] GRIT distributed transaction system:** Zhang et al. describe GRIT, which uses deterministic database technologies and optimistic concurrency control to support consistent transactions across polyglot microservices and multiple databases. This represents a different approach from a conventional Saga. It is useful for understanding the design space and comparing the objectives of globally coordinated consistency with Saga-based eventual consistency. GRIT is not proposed as an implementation dependency for this project.

**[IEEE-5] Workflow-engine orchestration:** Nadeem and Malik make a case for orchestration using workflow engines and report on porting a choreographed microservices benchmark to an orchestrated workflow framework. Their work motivates centralized workflow visibility and testability. This project will implement a limited custom state machine rather than build a general-purpose workflow engine.

**[IEEE-6] Runtime compensation verification:** Babin, Aït-Ameur, and Pantel address formal correctness of runtime compensation using Event-B refinement and proof. This work motivates the need to define business invariants and verify that compensation returns the application to an acceptable business state. The proposed project will use executable assertions and integration tests rather than formal Event-B proofs, unless the guide expands the scope.

**[IEEE-7] Microservices challenges:** Jamshidi et al. provide broader architectural background on microservices and their challenges. This source is helpful for framing autonomy, service boundaries, and operational complexity, but it is not sufficient alone for the distributed transaction literature review.

**[IEEE-8] Recent cloud-native e-commerce transaction paper:** Chen's 2026 IEEE paper is especially important because its indexed description combines several mechanisms also considered in this project, including Saga orchestration, outbox, idempotency, transaction intent logs, dynamic compensation, and fault-injection evaluation. It materially narrows the available novelty claim. The complete paper should be obtained and compared feature-by-feature before the project's final problem statement is approved.

**[IEEE-9] Recent distributed business systems review:** Li and Li's 2026 IEEE paper organizes consistency and operational concerns across business semantics, coordination, event delivery, deployment, and operations. This broader framing supports the project's decision to evaluate not only completion time, but also consistency invariants, recovery evidence, and operational overhead.

**[SUP-1] Enhanced Saga isolation:** Daraghmi et al. focus on read-isolation limitations in Saga and propose quota-cache and commit-sync mechanisms. This indicates that compensation alone does not necessarily prevent other transactions from observing intermediate state. The proposed prototype will explicitly state its isolation limitations and enforce only the business invariants that it can test.

**[SUP-2] ASO-Saga:** Mishra's ASO-Saga paper is another direct related work, investigating parallel execution and batched compensation. It demonstrates that adaptive Saga and compensation optimization are already explored. The proposed project's evaluation must therefore focus on its specific failure-classification and recovery-policy behavior, not on the generic claim of introducing adaptive Saga orchestration.

### 6.2 Comparative Literature Matrix

| Work | Main approach | Main strength | Limitation / consideration for this project |
|---|---|---|---|
| Koyya & Muthukumar (2022), IEEE | Survey of Saga frameworks | Framework comparison for event-driven microservices | A survey does not itself provide a recovery policy implementation or a controlled benchmark for this project's fault taxonomy. |
| Speth et al. (2022), IEEE | Spring Boot Saga reference architecture | Practical architecture with metrics and tracing | The proposed project must go beyond reproducing the reference architecture and define a distinct experimental question. |
| Megargel et al. (2021), IEEE | Orchestration/choreography decision framework | Structured architectural trade-off analysis | It does not directly implement the recovery policy targeted here. |
| Zhang et al. (2019), IEEE | GRIT with OCC and deterministic execution | Alternative approach to cross-service consistency | Different system assumptions and architecture; not a drop-in Saga recovery solution. |
| Nadeem & Malik (2022), IEEE/ACM | Workflow-engine orchestration | Workflow visibility and debugging motivation | Focus is orchestration and debugging rather than the specific adaptive recovery policy proposed here. |
| Babin et al. (2015), IEEE | Formal runtime compensation | Invariant-oriented compensation correctness | Earlier web-service composition context; proposed project uses practical integration tests, not Event-B proof. |
| Chen (2026), IEEE | Saga + outbox + idempotency + intent logs + dynamic compensation | Very close contemporary work with experimental evaluation | Must be deeply reviewed; generic combination of these mechanisms cannot be claimed as novel. |
| Li & Li (2026), IEEE | Multi-layer review of correctness and operations | Broad view of consistency, deployment, and cost | Review-level synthesis; project needs a concrete implementation and reproducible measurements. |
| Daraghmi et al. (2022), supporting | Quota-cache and commit-sync enhancement | Addresses Saga read-isolation limitations | Adds architectural mechanisms; isolation trade-offs remain important. |
| Mishra (2024), supporting | Parallel execution and batched compensation | Investigates adaptive orchestration performance | Close related work; project should avoid copying its claimed contribution. |

---

## 7. Research Gaps Identified and Project Response

The gaps below are **candidate, scoped research gaps inferred from the initial literature set**. They must be confirmed by reading the full text of the closest papers, especially [IEEE-2], [IEEE-8], [IEEE-9], and [SUP-2]. They should not be presented as universal gaps in all existing research.

| ID | Candidate gap / limitation to investigate | How the proposed system will address it | How it will be evaluated |
|---|---|---|---|
| **G1** | A fixed retry policy may not distinguish a temporary infrastructure failure from a permanent business rejection or an ambiguous outcome. | Add a deterministic failure classifier and policy table that selects retry, defer, verify outcome, compensate, or escalate based on failure category and Saga state. | Inject transient timeout, service-unavailable, business rejection, and unknown-outcome faults; compare selected actions with expected policy decisions. |
| **G2** | A timed-out request may have completed in the participant service even though the orchestrator did not receive the response. Blind retries or compensation can create incorrect business effects. | Assign a stable idempotency key to each Saga step and expose a participant operation-status lookup. An ambiguous result enters `VERIFYING_OUTCOME` before another attempt or compensation is selected. | Simulate lost acknowledgements after participant commit; verify no duplicate reservation/payment effect is produced. |
| **G3** | Message redelivery and process restarts can interrupt transaction progression or duplicate command handling. | Persist Saga and step state in PostgreSQL; use transactional outbox/inbox tables, unique event IDs, and idempotent participant operations. Resume non-terminal Sagas on orchestrator restart. | Kill/restart orchestrator and participants at controlled points; redeliver messages and check final state, duplicate side effects, and unresolved Saga count. |
| **G4** | Compensation failures can leave a Saga partially reversed and may be difficult to distinguish from the original failure. | Track forward and compensation steps separately; use bounded compensation retries, a durable `COMPENSATION_FAILED` state, and a manual-intervention queue. | Inject compensation service failure and verify that the Saga is not falsely marked as fully rolled back or completed. |
| **G5** | A recovery mechanism may improve correctness but add measurable throughput, latency, and resource overhead. | Benchmark the fixed-policy baseline and proposed policy under identical workloads and fault profiles. | Compare throughput, p95/p99 latency, recovery time, CPU, memory, and correctness metrics. |
| **G6** | Some related work evaluates performance, but results are difficult to compare unless the fault scenarios, workload, and terminal-state criteria are explicit. | Define a repeatable fault matrix, workload profile, seed/configuration records, and business invariants. | Publish test scripts, configuration, raw results, and repeatable analysis instructions in the repository. |

### 7.1 How the Proposed System Bridges the Gaps

The proposed system connects the identified gaps through one end-to-end recovery flow:

1. A participant service receives a command carrying `sagaId`, `stepId`, and an idempotency key.
2. The participant processes the command inside a local database transaction and records the operation result and outgoing event in an outbox.
3. RabbitMQ delivers the result event to the orchestrator. Duplicate deliveries are recognized through unique event IDs/inbox records.
4. The orchestrator loads the durable Saga state and classifies the result or failure.
5. The policy engine chooses an action according to failure class, attempt count, step semantics, and current Saga state.
6. If the outcome is ambiguous, the orchestrator checks the participant's persisted operation status before deciding whether to retry or compensate.
7. If compensation is needed, the orchestrator executes compensating commands in the defined reverse dependency order and records each result.
8. If compensation cannot complete within the configured policy, the Saga enters a durable manual-intervention state and raises an observable alert.
9. On restart, the orchestrator resumes non-terminal Sagas from persisted state instead of assuming that all prior messages were processed successfully.

The project does not promise exactly-once message delivery. It aims for **at-least-once message delivery with idempotent processing and durable state**, which is a more defensible and implementable guarantee for the prototype.

---

## 8. Proposed System

### 8.1 Proposed Application Scenario

An e-commerce order workflow will be used as a representative enterprise transaction. The payment service will simulate authorization and refund operations; no real payment gateway or financial transaction will be used.

### 8.2 Microservices and Responsibilities

| Component | Responsibility | Own data |
|---|---|---|
| API Gateway | Public API entry point, request routing, and basic request validation | No business database required |
| Saga Orchestrator | Starts Sagas, tracks steps, applies recovery policy, schedules retries, and coordinates compensation | Saga instances, step executions, policy decisions, orchestration outbox/inbox |
| Order Service | Creates, updates, and cancels orders | Order database |
| Inventory Service | Checks stock, reserves items, and releases reservations | Inventory database |
| Payment Service | Simulates payment authorization, status verification, and refunds | Payment database |
| Shipping Service | Creates and cancels shipment requests | Shipping database |
| Notification Service | Records/sends simulated order-status notifications | Notification database or event log |
| RabbitMQ | Transports commands and result/domain events | Durable queues and broker metadata |
| Observability stack | Collects metrics, traces, and operational dashboards | Metrics and trace storage |

For a student prototype, the databases can be separate databases or schemas on one local PostgreSQL server. The logical ownership boundary must still be maintained: a service should not directly read or update another service's tables.

### 8.3 Normal Transaction Workflow

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Gateway as API Gateway
    participant Orch as Saga Orchestrator
    participant Order as Order Service
    participant Inv as Inventory Service
    participant Pay as Payment Service
    participant Ship as Shipping Service
    participant MQ as RabbitMQ

    Client->>Gateway: POST /api/orders
    Gateway->>Orch: Start order Saga
    Orch->>Orch: Persist Saga instance
    Orch->>MQ: CreateOrder command
    MQ->>Order: Deliver command
    Order->>MQ: OrderCreated event
    MQ->>Orch: OrderCreated
    Orch->>MQ: ReserveInventory command
    MQ->>Inv: Deliver command
    Inv->>MQ: InventoryReserved event
    MQ->>Orch: InventoryReserved
    Orch->>MQ: AuthorizePayment command
    MQ->>Pay: Deliver command
    Pay->>MQ: PaymentAuthorized event
    MQ->>Orch: PaymentAuthorized
    Orch->>MQ: CreateShipment command
    MQ->>Ship: Deliver command
    Ship->>MQ: ShipmentCreated event
    MQ->>Orch: ShipmentCreated
    Orch->>Orch: Persist COMPLETED
    Orch-->>Client: Order accepted / status URL
```

### 8.4 Failure and Compensation Workflow

Example: shipment creation permanently fails after inventory has been reserved and payment has been authorized.

```mermaid
sequenceDiagram
    autonumber
    participant Orch as Saga Orchestrator
    participant MQ as RabbitMQ
    participant Ship as Shipping Service
    participant Pay as Payment Service
    participant Inv as Inventory Service
    participant Order as Order Service

    Orch->>MQ: CreateShipment command
    MQ->>Ship: Deliver command
    Ship-->>MQ: ShipmentRejected event
    MQ-->>Orch: ShipmentRejected
    Orch->>Orch: Classify permanent business failure
    Orch->>Orch: Persist COMPENSATING state
    Orch->>MQ: RefundPayment command
    MQ->>Pay: Execute refund
    Pay-->>MQ: PaymentRefunded event
    MQ-->>Orch: PaymentRefunded
    Orch->>MQ: ReleaseInventory command
    MQ->>Inv: Release reservation
    Inv-->>MQ: InventoryReleased event
    MQ-->>Orch: InventoryReleased
    Orch->>MQ: CancelOrder command
    MQ->>Order: Cancel order
    Order-->>MQ: OrderCancelled event
    MQ-->>Orch: OrderCancelled
    Orch->>Orch: Persist FAILED_COMPENSATED state
```

The compensation sequence must follow the actual dependency graph and business rules. The example above is illustrative; a real implementation must define exactly which steps are compensable and which are retryable or irreversible.

### 8.5 Saga State Model

Suggested Saga states:

- `STARTED`
- `RUNNING`
- `WAITING_FOR_RETRY`
- `VERIFYING_OUTCOME`
- `COMPENSATING`
- `COMPLETED`
- `FAILED_COMPENSATED`
- `MANUAL_INTERVENTION_REQUIRED`
- `FAILED_UNRECOVERABLE`

Suggested step states:

- `PENDING`
- `COMMAND_PUBLISHED`
- `IN_PROGRESS`
- `SUCCEEDED`
- `RETRY_SCHEDULED`
- `COMPENSATION_PENDING`
- `COMPENSATED`
- `FAILED`
- `UNKNOWN_OUTCOME`

Terminal states must be clearly defined. `MANUAL_INTERVENTION_REQUIRED` is not the same as successfully compensated. The system must never mark a Saga `COMPLETED` while required steps remain unresolved.

### 8.6 Failure Classification and Recovery Policy

| Failure category | Example | Proposed recovery decision |
|---|---|---|
| Transient infrastructure failure | Temporary connection failure, selected 5xx response, broker interruption | Retry with bounded exponential backoff and jitter when operation semantics permit it. |
| Downstream service unavailable | Participant health or dependency unavailable | Defer/retry after cooldown; use circuit-breaker protection where applicable. |
| Permanent business rejection | Insufficient stock, invalid order, simulated payment declined | Stop forward execution and initiate required compensation. |
| Ambiguous outcome | Request timed out after participant may have committed | Enter `VERIFYING_OUTCOME`; query status using operation ID/idempotency key before retry or compensation. |
| Duplicate message | Same event ID delivered more than once | Ignore duplicate business effect and return/retain the recorded result. |
| Compensation transient failure | Refund or stock release temporarily unavailable | Retry compensation using bounded policy and persist progress. |
| Compensation exhausted/permanent failure | Refund cannot be completed | Mark `MANUAL_INTERVENTION_REQUIRED`, preserve audit details, and alert. |
| Unknown/unclassified failure | Unexpected exception or malformed response | Fail safely, record evidence, and escalate rather than repeat an unsafe operation indefinitely. |

A possible bounded retry formula is:

```text
retryDelay = min(maxDelay, baseDelay * 2^attempt) + randomJitter
```

Use a finite maximum-attempt count and maximum elapsed time. The actual values must be selected from experiments and documented in the configuration. The formula is a design starting point, not a claim of an optimal policy.

### 8.7 Business Invariants

Define and test invariants such as:

1. An order marked `COMPLETED` must have the required inventory, payment, and shipping steps recorded as successful.
2. A cancelled order must not retain an active inventory reservation.
3. A payment authorization that is not retained for a completed order must have a corresponding successful void/refund or a clearly marked manual-intervention state.
4. A given participant operation ID must not produce more than one business side effect.
5. A Saga must not be marked `FAILED_COMPENSATED` until every required compensation has completed successfully.
6. A Saga with an unknown participant outcome must not be blindly retried or compensated until the status is resolved or escalated.

---

## 9. Functional and Non-Functional Requirements

### 9.1 Functional Requirements

| ID | Requirement |
|---|---|
| FR-01 | The system shall accept an order request through the API Gateway. |
| FR-02 | The orchestrator shall create and persist a unique Saga instance for each accepted workflow. |
| FR-03 | The orchestrator shall publish commands to participant services using RabbitMQ. |
| FR-04 | Each participant service shall execute its own local database transaction. |
| FR-05 | Each command shall carry a stable Saga ID, step ID, correlation ID, and idempotency key. |
| FR-06 | The orchestrator shall persist participant results and Saga step transitions. |
| FR-07 | The recovery engine shall classify supported failures and select a recovery action. |
| FR-08 | The system shall support bounded retry and scheduled deferral. |
| FR-09 | The system shall verify ambiguous operation outcomes before replaying unsafe commands. |
| FR-10 | The system shall execute configured compensating operations in the defined order. |
| FR-11 | The system shall persist compensation attempts and expose incomplete compensation for intervention. |
| FR-12 | Participant services shall detect duplicate command/event processing. |
| FR-13 | The orchestrator shall resume eligible non-terminal Sagas after restart. |
| FR-14 | Users shall be able to query order and Saga execution status. |
| FR-15 | The system shall expose health, metrics, logs, and trace correlation information. |

### 9.2 Non-Functional Requirements

- **Reliability:** Supported faults should lead to a documented recovery or explicit escalation state.
- **Consistency:** The system should preserve the documented business invariants; do not claim global ACID isolation.
- **Durability:** Saga state and step outcomes must survive application restart.
- **Idempotency:** Redelivered commands must not create duplicate business effects.
- **Maintainability:** Service responsibilities, event contracts, and recovery policies should be modular.
- **Scalability:** Services should be independently deployable and configurable; scaling claims must be measured.
- **Observability:** Logs, metrics, and traces should be correlated by Saga ID and correlation ID.
- **Security:** Validate requests, restrict management endpoints, protect secrets, and avoid exposing internal error details.
- **Portability:** The prototype should run locally using open-source runtimes and container tooling.
- **Testability:** Failure injection and test data must be reproducible.

---

## 10. Open-Source Technology Stack

The project will use open-source software only. Prefer upstream/community distributions and avoid proprietary managed services or features that require paid licenses. Verify the license of the exact version/distribution selected before freezing the SRS.

### 10.1 Core Development Stack

| Layer | Technology | Purpose | License / open-source note |
|---|---|---|---|
| Programming language | Java 25 LTS (OpenJDK distribution) | Backend implementation | OpenJDK is GPLv2 with Classpath Exception. Select an open-source JDK distribution. |
| Backend framework | Spring Boot 4.1.x | Build independently deployable services and orchestrator | Apache License 2.0. |
| Microservices gateway | Spring Cloud Gateway | API routing and gateway filters | Apache License 2.0. Use the Spring Cloud 2025.1.x train with a compatible Spring Boot 4.1.x release; verify the official compatibility matrix before generating projects. |
| Messaging integration | Spring AMQP | RabbitMQ integration | Apache License 2.0. |
| Message broker | RabbitMQ Community | Durable asynchronous command/event transport | Mozilla Public License 2.0. |
| Persistence | Spring Data JPA + Hibernate ORM | Relational persistence | Spring components are Apache 2.0; Hibernate ORM is LGPL 2.1 or later. |
| Database | PostgreSQL | Per-service data and durable Saga state | PostgreSQL License. |
| Schema migration | Liquibase Community | Versioned database migrations | Apache License 2.0. |
| Resilience | Resilience4j | Circuit breaker, retry utilities, bulkhead where needed | Apache License 2.0. Implement the project's recovery decision logic separately. |
| API contract | Springdoc OpenAPI / Swagger UI | API documentation | Open-source project; verify selected module license, generally Apache 2.0. |
| Build tool | Apache Maven | Dependency and multi-module build management | Apache License 2.0. |

### 10.2 Testing and Fault Injection

| Tool | Purpose | License / open-source note |
|---|---|---|
| JUnit 5 | Unit and component tests | Eclipse Public License 2.0. |
| Mockito | Mocking in unit tests | MIT. |
| Testcontainers for Java | Integration tests against PostgreSQL and RabbitMQ containers | MIT. |
| Toxiproxy | Simulate network latency, disconnections, and connection faults | MIT. |
| k6 OSS | Load and performance testing | AGPLv3 for the open-source distribution. |
| Bruno | API collection and manual API testing | MIT. |

### 10.3 Observability and Operations

| Tool | Purpose | License / open-source note |
|---|---|---|
| Micrometer | Application metrics instrumentation | Apache License 2.0. |
| Prometheus | Metrics collection and time-series monitoring | Apache License 2.0. |
| Grafana OSS | Monitoring dashboards | AGPLv3 for Grafana OSS. |
| OpenTelemetry | Traces, metrics, and context propagation instrumentation | Apache License 2.0. |
| Jaeger | Distributed trace collection and visualization | Apache License 2.0. |
| Structured application logs | Correlate events using Saga ID and correlation ID | Use open-source logging libraries provided by the Spring ecosystem. |

### 10.4 Runtime, CI, and Documentation Tools

| Tool | Purpose | License / open-source note |
|---|---|---|
| Podman | Container runtime | Apache License 2.0. |
| Podman Compose or another open-source Compose-compatible workflow | Local multi-container development | Check the selected provider and its license. |
| Jenkins | Open-source CI automation | MIT License. |
| Git | Version control | GPLv2. |
| Gitea (optional, self-hosted) | Self-hosted Git repository service | MIT License. |
| Mermaid | Architecture and sequence diagrams in Markdown | MIT License. |

**Avoid as a mandatory dependency:** Redis. Redis server licensing changed in 2024 for newer releases and is not an uncomplicated OSI-open-source choice. This project does not need Redis: PostgreSQL unique constraints and inbox/idempotency tables can provide the core correctness controls. If a cache is later required, evaluate an OSI-approved alternative such as Valkey and verify the exact distribution/license at that time.

**Container note:** Prefer Podman or a Linux installation of Docker Engine Community. Do not make Docker Desktop a required project dependency if the requirement is a fully open-source toolchain.

### 10.5 Recommended Initial Version Policy

- Use Java 25 LTS as the project baseline; confirm the selected open-source JDK distribution and record it in the experiment environment.
- For Spring Cloud Gateway, use a supported Spring Boot 4.1.x release with the compatible Spring Cloud 2025.1.x release train. The official Spring Cloud matrix currently maps 2025.1.x to Spring Boot 4.0.x and 4.1.x (from 2025.1.2); it does not list Boot 4.2.x in that mapping. Do not combine Boot 4.2.x with Gateway until an official compatible Spring Cloud release is documented.
- Use the Spring dependency-management BOM; do not independently force incompatible Spring component versions.
- Check that third-party libraries (including springdoc-openapi, Testcontainers integrations, and observability instrumentation) explicitly support the selected Spring Boot generation.
- Pin all container image tags and Maven dependency versions for reproducible experiments.
- Record the JDK, Maven, OS, container runtime, Spring Boot/Spring Cloud, PostgreSQL, and RabbitMQ versions in the experiment report.

---

## 11. High-Level Architecture

### 11.1 Logical Architecture

```mermaid
flowchart TB
    Client[Client / API consumer] --> Gateway[Spring Cloud Gateway]
    Gateway --> Orchestrator[Spring Boot Saga Orchestrator]

    Orchestrator <--> OrchestratorDB[(Orchestrator PostgreSQL)]
    Orchestrator <--> Broker[RabbitMQ]

    Broker <--> Order[Order Service]
    Broker <--> Inventory[Inventory Service]
    Broker <--> Payment[Payment Service]
    Broker <--> Shipping[Shipping Service]
    Broker <--> Notification[Notification Service]

    Order <--> OrderDB[(Order DB)]
    Inventory <--> InventoryDB[(Inventory DB)]
    Payment <--> PaymentDB[(Payment DB)]
    Shipping <--> ShippingDB[(Shipping DB)]
    Notification <--> NotificationDB[(Notification DB)]

    Orchestrator --> Policy[Failure Classification and Recovery Policy Engine]
    Policy --> Orchestrator

    Orchestrator -. metrics/traces .-> Obs[Prometheus / OpenTelemetry / Jaeger]
    Order -. metrics/traces .-> Obs
    Inventory -. metrics/traces .-> Obs
    Payment -. metrics/traces .-> Obs
    Shipping -. metrics/traces .-> Obs
    Obs --> Grafana[Grafana OSS]
```

### 11.2 Architecture Principles

- Each microservice owns its database and schema.
- The orchestrator owns workflow state, not participant business data.
- RabbitMQ carries commands and events; the orchestrator makes workflow decisions.
- Each participant uses a local transaction for its business change and outbox record.
- Consumers use an inbox/deduplication record or equivalent unique constraint to prevent repeated processing.
- Message delivery is treated as at-least-once; business handlers are designed to be idempotent.
- Recovery policies are explicit, configurable, bounded, and observable.
- The initial project uses a single-node local runtime; high availability and production-grade cluster deployment are outside the minimum scope.

### 11.3 Low-Level Design Components

**Orchestrator modules:**

1. `saga-api` — endpoints to start and query Sagas.
2. `saga-definition` — workflow steps, dependency order, and compensation definitions.
3. `saga-state-machine` — valid transitions and terminal-state checks.
4. `command-publisher` — durable command publication using outbox records.
5. `event-consumer` — receives participant results and deduplicates events.
6. `failure-classifier` — maps failures to documented categories.
7. `recovery-policy` — chooses retry, defer, verify, compensate, or escalate.
8. `compensation-manager` — coordinates and records compensating steps.
9. `recovery-scheduler` — dispatches due retries and deferred work.
10. `restart-recovery` — scans and resumes eligible non-terminal Saga instances.
11. `observability` — metrics, structured logs, tracing, and audit fields.

### 11.4 Suggested Core Database Tables

| Table | Important fields | Purpose |
|---|---|---|
| `saga_instance` | `saga_id`, `business_key`, `saga_type`, `status`, `created_at`, `updated_at`, `version` | Durable Saga-level state. |
| `saga_step_execution` | `step_execution_id`, `saga_id`, `step_name`, `status`, `attempt_count`, `last_error_class`, `started_at`, `completed_at` | Per-step execution history. |
| `recovery_decision` | `decision_id`, `saga_id`, `step_name`, `failure_class`, `selected_action`, `policy_version`, `decision_time` | Auditable policy decisions. |
| `orchestrator_outbox` | `event_id`, `aggregate_id`, `event_type`, `payload`, `created_at`, `published_at` | Reliable publication of commands/events. |
| `orchestrator_inbox` | `event_id`, `consumer_name`, `received_at`, `processing_status` | Duplicate event detection. |
| `compensation_execution` | `compensation_id`, `saga_id`, `step_name`, `status`, `attempt_count`, `last_error` | Compensation tracking. |
| `manual_intervention` | `case_id`, `saga_id`, `reason`, `created_at`, `resolved_at`, `resolution_note` | Unresolved recovery cases. |

The participant services should have their own outbox and inbox/idempotency storage appropriate to their own business data. Keep transaction ownership local to each service.

### 11.5 Example API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/api/orders` | Start an order Saga. |
| `GET` | `/api/orders/{orderId}` | Retrieve order status. |
| `GET` | `/api/sagas/{sagaId}` | Retrieve Saga status and step history. |
| `GET` | `/api/sagas/{sagaId}/decisions` | Retrieve recovery decision history. |
| `GET` | `/api/admin/recovery/pending` | List cases awaiting manual intervention (protected). |
| `POST` | `/api/admin/recovery/{sagaId}/resume` | Resume a manually reviewed Saga (protected and audited). |

Do not expose unrestricted retry or compensation endpoints publicly. Administrative recovery actions must be authenticated, authorized, audited, and idempotent.

---

## 12. Repository Folder Structure

The repository will follow a **Maven multi-module monorepo** structure. Each business service and the orchestrator can be built and deployed independently, while common event contracts and development infrastructure remain versioned together.

```text
adaptivesagaorchestrator/
│
├── pom.xml
├── README.md
├── LICENSE
├── .gitignore
├── .editorconfig
│
├── docs/
│   ├── proposal/
│   │   ├── abstract.md
│   │   ├── problem-statement.md
│   │   ├── objectives.md
│   │   └── methodology.md
│   ├── literature-review/
│   │   ├── ieee-papers.md
│   │   ├── review-of-literature.md
│   │   ├── comparison-matrix.md
│   │   └── research-gaps.md
│   ├── requirements/
│   │   └── srs.md
│   ├── architecture/
│   │   ├── hld.md
│   │   ├── lld.md
│   │   ├── architecture.mmd
│   │   ├── saga-sequence.mmd
│   │   ├── state-machine.mmd
│   │   └── database-design.md
│   ├── testing/
│   │   ├── test-plan.md
│   │   ├── fault-injection-plan.md
│   │   └── evaluation-metrics.md
│   ├── experiments/
│   │   ├── experiment-protocol.md
│   │   ├── raw-results/
│   │   ├── processed-results/
│   │   └── plots/
│   └── reports/
│       ├── phase-1-report.md
│       └── phase-2-report.md
│
├── common-contracts/
│   ├── pom.xml
│   └── src/
│       ├── main/java/.../contracts/
│       │   ├── command/
│       │   ├── event/
│       │   ├── dto/
│       │   └── enums/
│       └── test/java/
│
├── api-gateway/
│   ├── pom.xml
│   └── src/
│       ├── main/java/.../gateway/
│       ├── main/resources/application.yml
│       └── test/java/
│
├── saga-orchestrator/
│   ├── pom.xml
│   └── src/
│       ├── main/java/.../orchestrator/
│       │   ├── api/
│       │   ├── application/
│       │   ├── domain/
│       │   ├── state/
│       │   ├── messaging/
│       │   ├── outbox/
│       │   ├── inbox/
│       │   ├── failureclassification/
│       │   ├── recoverypolicy/
│       │   ├── compensation/
│       │   ├── scheduler/
│       │   ├── persistence/
│       │   └── observability/
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/changelog/
│       └── test/java/
│
├── order-service/
│   ├── pom.xml
│   └── src/main/java/.../order/
│       ├── api/
│       ├── application/
│       ├── domain/
│       ├── messaging/
│       ├── outbox/
│       ├── idempotency/
│       └── persistence/
│
├── inventory-service/
│   ├── pom.xml
│   └── src/main/java/.../inventory/
│       ├── api/
│       ├── application/
│       ├── domain/
│       ├── messaging/
│       ├── outbox/
│       ├── idempotency/
│       └── persistence/
│
├── payment-service/
│   ├── pom.xml
│   └── src/main/java/.../payment/
│       ├── api/
│       ├── application/
│       ├── domain/
│       ├── messaging/
│       ├── outbox/
│       ├── idempotency/
│       └── persistence/
│
├── shipping-service/
│   ├── pom.xml
│   └── src/main/java/.../shipping/
│       ├── api/
│       ├── application/
│       ├── domain/
│       ├── messaging/
│       ├── outbox/
│       ├── idempotency/
│       └── persistence/
│
├── notification-service/
│   ├── pom.xml
│   └── src/main/java/.../notification/
│       ├── application/
│       ├── messaging/
│       └── persistence/
│
├── infrastructure/
│   ├── containers/
│   │   ├── podman-compose.yml
│   │   └── .env.example
│   ├── rabbitmq/
│   │   ├── definitions.json
│   │   └── README.md
│   ├── postgres/
│   │   └── init-databases.sql
│   ├── prometheus/
│   │   └── prometheus.yml
│   ├── grafana/
│   │   └── provisioning/
│   ├── otel/
│   │   └── otel-collector.yml
│   └── jaeger/
│       └── README.md
│
├── testing/
│   ├── integration/
│   ├── contract/
│   ├── fault-injection/
│   │   ├── toxiproxy/
│   │   └── scenarios/
│   └── performance/
│       ├── k6/
│       └── datasets/
│
└── scripts/
    ├── build-all.sh
    ├── start-local.sh
    ├── stop-local.sh
    ├── run-tests.sh
    ├── run-fault-scenarios.sh
    └── collect-results.sh
```

**Package naming:** Replace `...` with a consistent lowercase Java package such as `com.example.adaptivesaga`. Do not use the repository name itself as a Java package if it creates an awkward package structure.

**Scope control:** The folder structure is a target structure. Do not implement every module in Phase I. Begin with the orchestrator, order, inventory, and payment services; add shipping, notification, and advanced observability in increments.

---

## 13. Implementation Methodology

### 13.1 Phase I Implementation Plan

1. Create the Maven parent project and common event-contract module.
2. Create the local development environment with PostgreSQL and RabbitMQ.
3. Implement the Order, Inventory, and Payment participant services with independent persistence.
4. Implement a basic Saga orchestrator with persistent state and a fixed sequence of commands.
5. Implement the success path and basic reverse compensation.
6. Demonstrate a fixed-policy baseline with a small set of deterministic faults.
7. Record initial performance and correctness observations.

The Phase-I prototype should be deliberately small. The main deliverable is a defensible problem statement, complete design, and a working baseline—not the entire adaptive platform.

### 13.2 Phase II Implementation Plan

1. Implement the failure taxonomy and recovery-policy interface.
2. Add bounded retries, exponential backoff, jitter, and retry scheduling.
3. Add outcome verification for ambiguous participant results.
4. Add participant idempotency and inbox deduplication.
5. Add transactional outbox publication for participant results and orchestrator commands.
6. Add compensation tracking, retry, and manual-intervention handling.
7. Add restart recovery for persisted non-terminal Sagas.
8. Add tracing, metrics, dashboards, and structured audit records.
9. Automate fault-injection scenarios and k6 workloads.
10. Run controlled experiments against the fixed-policy baseline and analyze results.

### 13.3 Development Milestones

| Milestone | Main output |
|---|---|
| M1 | Literature review, problem statement, and research questions |
| M2 | SRS, HLD, LLD, service contracts, and database design |
| M3 | Local infrastructure and baseline microservices |
| M4 | Fixed-policy Saga workflow and Phase-I demonstration |
| M5 | Failure classifier and recovery policy engine |
| M6 | Outbox/inbox, idempotency, and compensation tracking |
| M7 | Restart recovery, observability, and fault injection |
| M8 | Load testing, comparative evaluation, research article, and Phase-II demonstration |

---

## 14. Testing and Experimental Evaluation

### 14.1 Baseline and Proposed Variants

To isolate the impact of the recovery-policy contribution, use controlled variants:

- **B0 — Fixed-policy baseline:** Conventional orchestrated Saga with a fixed retry limit and predefined reverse compensation.
- **P1 — Failure-aware policy:** Same core workflow and durable messaging approach, but recovery actions are selected by the proposed failure classifier and policy engine.
- **P2 — Failure-aware policy with restart recovery:** P1 plus recovery from persisted Saga/step state after orchestrator restart and explicit ambiguous-outcome verification.

Keep workload, service topology, database configuration, broker configuration, and fault scenarios identical wherever a fair comparison is intended. If a feature is added between variants, document that difference.

### 14.2 Test Scenarios

| ID | Test scenario | Fault injection / setup | Expected observation |
|---|---|---|---|
| T01 | Successful transaction | No injected fault | Saga reaches `COMPLETED`; all required steps succeed. |
| T02 | Temporary participant error | Return a temporary 5xx or transient error | Retry/defer occurs within configured limits. |
| T03 | Service unavailable | Stop a participant temporarily | Workflow pauses/retries safely; no false completion. |
| T04 | Permanent business rejection | Simulate insufficient inventory or payment rejection | Forward execution stops and required compensation runs. |
| T05 | Ambiguous participant outcome | Commit participant operation but drop/loss the response | Orchestrator verifies operation status before retry or compensation. |
| T06 | Duplicate command/event | Deliver same message more than once | One business side effect per idempotency key. |
| T07 | Orchestrator crash | Terminate orchestrator during an active Saga | After restart, the system resumes from persisted state. |
| T08 | Participant crash | Restart a participant during message handling | Outbox/inbox and idempotency behavior preserve recoverability. |
| T09 | Compensation failure | Fail refund or stock-release operation | Saga remains non-terminal or enters manual intervention; it is not falsely marked compensated. |
| T10 | Concurrent orders | Submit orders competing for limited stock | Inventory and order invariants remain valid. |
| T11 | Delayed/out-of-order event | Delay or replay selected result messages | Invalid/stale state transitions are rejected or handled safely. |
| T12 | Broker interruption | Stop/restart RabbitMQ during workflow | Durable messages/outbox publication recover according to configuration. |

### 14.3 Evaluation Metrics

| Metric | Definition / interpretation |
|---|---|
| Transaction completion rate | Percentage of started Sagas that reach the intended successful terminal state within the defined observation window. |
| Valid terminal-state rate | Percentage of Sagas that reach an allowed terminal state without violating the business invariants. |
| Recovery time | Elapsed time from injected failure detection to successful recovery or a documented terminal escalation state. Report successful recovery separately from escalation. |
| Compensation success rate | Successful required compensations divided by all required compensation attempts or workflows; state the denominator clearly. |
| Duplicate side-effect count | Number of repeated business effects for the same participant operation key. Target is zero in tested idempotent operations. |
| Unresolved Saga count | Number of non-terminal Sagas remaining after the observation window. Report manual-intervention states separately. |
| Throughput | Completed business transactions per second under a defined workload. |
| P95/P99 latency | 95th/99th percentile end-to-end transaction latency. Include failures and retries in a clearly stated way. |
| Resource consumption | CPU and memory utilization for the orchestrator and participant services. |
| Recovery decision accuracy | Correct policy actions divided by classified fault cases, using a predefined expected-action matrix. |

### 14.4 Experimental Procedure

1. Record the hardware, operating system, Java/JVM settings, container runtime, service versions, PostgreSQL settings, RabbitMQ settings, and network configuration.
2. Build and run all services using pinned software versions.
3. Validate the normal workflow before injecting faults.
4. Execute the baseline and proposed variants using the same workload and test data.
5. Run each fault scenario repeatedly; choose the number of repetitions based on practical runtime and report it explicitly. Avoid relying on one run.
6. Test multiple concurrency levels that the development machine can sustain without resource exhaustion.
7. Save raw outputs, configuration, fault injection timing, logs, and trace IDs.
8. Calculate averages and variability; use confidence intervals or appropriate statistical tests if the dataset supports them.
9. Plot recovery time, throughput, tail latency, and correctness metrics.
10. Discuss trade-offs and negative results honestly. A policy may improve correctness while increasing latency or resource use.

### 14.5 Suggested Result Tables

Populate these tables only after experiments. Do not fabricate values in the proposal or report.

| Variant | Valid terminal-state rate | Duplicate side effects | Median recovery time | P95 latency | Throughput |
|---|---:|---:|---:|---:|---:|
| B0 — Fixed policy | To be measured | To be measured | To be measured | To be measured | To be measured |
| P1 — Failure-aware policy | To be measured | To be measured | To be measured | To be measured | To be measured |
| P2 — Policy + restart recovery | To be measured | To be measured | To be measured | To be measured | To be measured |

---

## 15. Project Scope and Limitations

### 15.1 Included in Scope

- Custom Saga orchestration engine for a defined e-commerce workflow.
- Java and Spring Boot microservices.
- RabbitMQ-based asynchronous commands and events.
- PostgreSQL persistence with logical database ownership per service.
- Failure classification and deterministic adaptive recovery policy.
- Idempotency, outbox/inbox, and duplicate handling.
- Retry, deferral, outcome verification, compensation, and manual escalation.
- Orchestrator restart recovery.
- Metrics, tracing, fault injection, and load testing.

### 15.2 Out of Scope for the Minimum Viable Project

- Real payment processing or financial integration.
- Global ACID transaction guarantees across services.
- Universal exactly-once message delivery.
- Automatic compensation for inherently irreversible real-world actions.
- Machine-learning-based failure prediction (unless explicitly justified and approved as an extension).
- Multi-region production deployment and enterprise-grade high availability.
- Kubernetes as a mandatory dependency; local containers are sufficient for the initial research prototype.
- Building a general-purpose workflow engine for arbitrary business processes.

### 15.3 Risks and Mitigation

| Risk | Mitigation |
|---|---|
| Research novelty overlaps recent papers | Read 2026 IEEE and 2024 ASO-Saga papers in full; narrow the contribution and obtain guide approval. |
| Too many microservices increase implementation time | Start with Order, Inventory, Payment, and Orchestrator; add Shipping/Notification after the core flow works. |
| Message delivery and idempotency are misunderstood | Explicitly implement at-least-once semantics, inbox/outbox, and unique operation keys. |
| Compensation logic is oversimplified | Define business invariants and compensation semantics before implementing each participant. |
| Measurements vary with machine load | Fix workload and configuration, repeat runs, record environment, and report variability. |
| Spring component versions conflict | Use compatible Spring Boot and Spring Cloud BOMs and pin dependency versions. |
| Local machine resources are limited | Use one local PostgreSQL instance with separate databases, a single RabbitMQ node, and only essential observability services during development. |

---

## 16. Suggested Timeline

The following is an illustrative 24-week schedule. Align the actual dates with the department calendar and guide's review schedule.

| Weeks | Phase | Planned work |
|---|---|---|
| 1–3 | MCSP34 | Literature collection, comparison, research gap refinement, problem statement, research questions |
| 4–6 | MCSP34 | SRS, HLD, LLD, event contracts, state model, database design |
| 7–9 | MCSP34 | Environment setup and fixed-policy baseline implementation |
| 10–12 | MCSP34 | Preliminary tests, literature survey article draft, Phase-I report and final review |
| 13–15 | MCSP41 | Failure classifier, recovery policy, bounded retries and ambiguous-outcome handling |
| 16–18 | MCSP41 | Outbox/inbox, idempotency, compensation failure handling and restart recovery |
| 19–21 | MCSP41 | Fault-injection experiments, load testing, metrics and result analysis |
| 22–24 | MCSP41 | Original-work research article, final report, presentation and demonstration |

---

## 17. Expected Outcomes

At the end of Project Work-II, the expected outcome is a runnable research prototype that:

1. Executes a distributed business workflow across independently deployable Spring Boot microservices.
2. Persists Saga and step state in PostgreSQL.
3. Uses RabbitMQ for event-driven command/result communication.
4. Classifies supported failure types and selects an explicit recovery action.
5. Handles duplicate delivery through idempotent processing.
6. Recovers eligible non-terminal transactions after orchestrator restart.
7. Tracks compensation progress and exposes unresolved recovery cases.
8. Provides metrics, logs, traces, and dashboards for investigation.
9. Produces reproducible experimental evidence comparing fixed-policy and failure-aware recovery.

The research result may show improvements in some measures and trade-offs in others. The final report should present actual measurements, not expected improvements as achieved results.

---

## 18. Repository README Checklist

The final Git repository should contain:

- [ ] Clear project overview and abstract.
- [ ] Problem statement and objectives for both phases.
- [ ] Architecture and Saga workflow diagrams.
- [ ] Prerequisites and open-source license information.
- [ ] Local setup instructions.
- [ ] Environment variable example file without secrets.
- [ ] Build and test commands.
- [ ] API documentation and sample requests.
- [ ] Failure scenarios and how to execute them.
- [ ] Experiment protocol and metric definitions.
- [ ] Results with configuration and raw data.
- [ ] Known limitations and future work.
- [ ] Research-paper citations and acknowledgements.

### Suggested Local Commands (to be finalized during implementation)

```bash
# Build all Maven modules
./mvnw clean verify

# Start local infrastructure (command depends on the selected Podman Compose provider)
podman compose -f infrastructure/containers/podman-compose.yml up -d

# Start each Spring Boot service using its documented profile
./mvnw -pl saga-orchestrator spring-boot:run

# Run tests
./mvnw test
```

The exact `podman compose` command and Maven module paths must be tested on the selected development environment before publishing the README. Do not document commands as working until they have been verified. The Spring Boot and Spring Cloud release train must also be selected from the official [Spring Cloud compatibility matrix](https://spring.io/projects/spring-cloud/).

---

## 19. Conclusion

The project proposes a practical enterprise backend system for managing distributed transactions across event-driven microservices. It uses the Saga orchestration pattern and focuses on how the orchestrator responds to different failure outcomes, tracks compensation, prevents duplicate business effects, and resumes incomplete workflows after restart. Java and Spring Boot provide the implementation foundation, while PostgreSQL, RabbitMQ, and open-source observability and testing tools support the distributed architecture and evaluation.

The two-phase structure aligns with the academic expectations of MCSP34 and MCSP41: Phase I establishes the research basis, comparison, requirements, design, and baseline prototype; Phase II implements the proposed recovery approach, validates it through fault injection, and reports measured results. The research contribution must be narrowed and validated against the recent IEEE and non-IEEE work identified in this document before the final problem statement is submitted.

---

## 20. References

### IEEE Publications

1. K. M. Koyya and B. Muthukumar, “A Survey of Saga Frameworks for Distributed Transactions in Event-driven Microservices,” 2022 International Conference on Smart Technologies and Computing Electrical Systems (ICSTCEE), 2022. [https://doi.org/10.1109/ICSTCEE56972.2022.10099533](https://doi.org/10.1109/ICSTCEE56972.2022.10099533)
2. S. Speth, S. Stieß, and S. Becker, “A Saga Pattern Microservice Reference Architecture for an Elastic SLO Violation Analysis,” 2022 IEEE 19th International Conference on Software Architecture Companion (ICSA-C), pp. 116–119, 2022. [https://doi.org/10.1109/ICSA-C54293.2022.00029](https://doi.org/10.1109/ICSA-C54293.2022.00029)
3. A. Megargel, C. M. Poskitt, and V. Shankararaman, “Microservices Orchestration vs. Choreography: A Decision Framework,” 2021 IEEE 25th International Enterprise Distributed Object Computing Conference (EDOC), pp. 134–141, 2021. [https://doi.org/10.1109/EDOC52215.2021.00024](https://doi.org/10.1109/EDOC52215.2021.00024)
4. G. Zhang, K. Ren, J.-S. Ahn, and S. Ben-Romdhane, “GRIT: Consistent Distributed Transactions Across Polyglot Microservices with Multiple Databases,” 2019 IEEE 35th International Conference on Data Engineering (ICDE), 2019. [https://doi.org/10.1109/ICDE.2019.00230](https://doi.org/10.1109/ICDE.2019.00230)
5. A. Nadeem and M. Z. Malik, “A Case for Microservices Orchestration Using Workflow Engines,” 2022 IEEE/ACM 44th International Conference on Software Engineering: New Ideas and Emerging Results (ICSE-NIER), 2022. [https://doi.org/10.1109/ICSE-NIER55298.2022.9793520](https://doi.org/10.1109/ICSE-NIER55298.2022.9793520)
6. G. Babin, Y. Aït-Ameur, and M. Pantel, “Formal Verification of Runtime Compensation of Web Service Compositions: A Refinement and Proof Based Proposal with Event-B,” 2015 IEEE International Conference on Services Computing (SCC), 2015. [https://doi.org/10.1109/SCC.2015.23](https://doi.org/10.1109/SCC.2015.23)
7. P. Jamshidi, C. Pahl, N. C. Mendonça, J. Lewis, and S. Tilkov, “Microservices: The Journey So Far and Challenges Ahead,” *IEEE Software*, vol. 35, no. 3, pp. 24–35, 2018. [https://doi.org/10.1109/MS.2018.2141039](https://doi.org/10.1109/MS.2018.2141039)
8. J. Chen, “Distributed Transaction Processing and Consistency Guarantee of E-Commerce Transaction Systems under Cloud-Native Architecture,” 2026 5th International Conference on Distributed Computing and Electrical Circuits and Electronics (ICDCECE), 2026. [https://doi.org/10.1109/ICDCECE68961.2026.11645832](https://doi.org/10.1109/ICDCECE68961.2026.11645832)
9. Y. Li and J. Li, “Distributed Business Systems: A Five-Layer Review of Correctness, Deployment, and Cost,” 2026 23rd International Computer Conference on Wavelet Active Media Technology and Information Processing (ICCWAMTIP), 2026. [https://doi.org/10.1109/ICCWAMTIP72078.2026.11769259](https://doi.org/10.1109/ICCWAMTIP72078.2026.11769259)

### Supporting Non-IEEE Research

10. E. Daraghmi, C.-P. Zhang, and S.-M. Yuan, “Enhancing Saga Pattern for Distributed Transactions within a Microservices Architecture,” *Applied Sciences*, vol. 12, no. 12, 6242, 2022. [https://doi.org/10.3390/app12126242](https://doi.org/10.3390/app12126242)
11. A. Mishra, “ASO-Saga: Adaptive Saga Orchestration with Parallel Execution and Batched Compensation for Distributed Transactions in Enterprise Microservices,” *Journal of Information Systems Engineering and Management*, vol. 9, no. 4s, 2024. [https://doi.org/10.52710/jisem.v9i4s.15322](https://doi.org/10.52710/jisem.v9i4s.15322)

### Architecture and Technical Guidance (Not Research Papers)

12. Microsoft, “Saga distributed transactions pattern,” Azure Architecture Center. [https://learn.microsoft.com/azure/architecture/patterns/saga](https://learn.microsoft.com/azure/architecture/patterns/saga)
13. Amazon Web Services, “Saga patterns,” AWS Prescriptive Guidance. [https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga-patterns.html](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga-patterns.html)

---

**End of project blueprint**
