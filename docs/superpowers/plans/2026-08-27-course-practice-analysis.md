# Course Practice Analysis Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build durable asynchronous course-practice analysis with idempotency, retryable state transitions, complete result provenance, and platform-owned assets.

**Architecture:** HTTP creation persists the input and a database task before returning. A scheduled worker atomically claims tasks, invokes the model, validates and persists results/assets, and records retry or terminal failure state.

**Tech Stack:** Spring Boot, MyBatis, MySQL/H2, scheduled worker, existing model `RestClient`, existing storage gateway, JUnit/MockMvc/Mockito.

## Global Constraints

- Require `image + practice_id + course_id + target_char`.
- Never accept browser-supplied `reference_id`.
- Keep `target_style_id` optional for compatibility and out of course validation.
- Use `pending/running/succeeded/failed` only.
- Three attempts with 5-second and 15-second retry delays; retry timeout, connection, 429, and 5xx only.
- Preserve the original image on failure and never persist model temporary URLs as public result assets.

---

### Task 1: Durable task schema and mapper

**Files:** migration/schema, `PracticeEvaluation`, mapper interface/XML, integration tests.

- [ ] Write tests for course provenance, idempotent uniqueness, claim/update state transitions, and failed reset.
- [ ] Run the targeted tests and confirm they fail because the schema and mapper operations are absent.
- [ ] Add the V9 migration, test schema, POJO fields, and atomic mapper updates.
- [ ] Run targeted tests and confirm they pass.

### Task 2: Request contract and enqueue service

**Files:** controller, service interface/implementation, request integration tests.

- [ ] Write tests requiring course mode fields, rejecting `reference_id`, allowing omitted style/canvas metadata, preserving the input image, and returning an existing task idempotently.
- [ ] Run them and confirm contract failures.
- [ ] Implement validation, upload-before-enqueue, and failed-task reset.
- [ ] Run targeted tests and confirm they pass.

### Task 3: Worker, retry, and response validation

**Files:** worker/processor services, mapper, model integration tests.

- [ ] Write tests for pending-to-running-to-succeeded, terminal failure, retry scheduling, stale-running recovery, and response identity mismatch.
- [ ] Run them and confirm worker behavior is missing.
- [ ] Implement atomic claiming, processing, retry classification, error mapping, and identity validation.
- [ ] Run targeted tests and confirm they pass.

### Task 4: Platform asset persistence

**Files:** storage service, processor, response mapping, storage/model integration tests.

- [ ] Write tests requiring overlay, alignment, and six masks to be downloaded and stored, with only platform URLs returned.
- [ ] Run them and confirm model URLs or missing masks fail.
- [ ] Add binary image storage and persist the nine platform URLs plus complete raw JSON.
- [ ] Run targeted tests and confirm they pass.

### Task 5: Regression and review

**Files:** all changed files.

- [ ] Run `mvn test` and require zero failures.
- [ ] Run `git diff --check` and inspect the exact changed/untracked file boundary.
- [ ] Review every requirement against tests and implementation; fix all critical or important findings.
- [ ] Re-run full verification after final changes.
