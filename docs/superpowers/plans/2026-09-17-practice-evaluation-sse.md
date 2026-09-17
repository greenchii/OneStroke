# Practice Evaluation SSE Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace repeated AI-evaluation status polling with an authenticated SSE stream while retaining latest-status recovery and polling fallback, and produce repeatable before/after request-count and display-latency measurements.

**Architecture:** Spring MVC exposes an authenticated task-scoped `SseEmitter`; a single-node registry publishes snapshots after task status is persisted and closes terminal streams. Vue uses an authenticated Fetch stream because the existing Bearer token cannot be attached by native `EventSource`; a transport monitor performs latest-status recovery, bounded reconnect, and polling fallback.

**Tech Stack:** Java 21, Spring Boot MVC/Security, MyBatis, JUnit/MockMvc, Vue 3, Fetch/ReadableStream, Vitest.

## Global Constraints

- Keep the current REST status endpoint as the recovery and fallback contract.
- Validate both login identity and task ownership before opening an event stream.
- Never place the JWT in an SSE query string.
- Close the stream on terminal state, task replacement, and component unmount.
- Do not change the existing task persistence, retry, or atomic-claim semantics.
- Work in the current checkout because the requested feature and its prerequisite async-evaluation work are already uncommitted here; do not reset or commit unrelated changes.

---

### Task 1: Backend authenticated SSE stream

**Files:**
- Create: `backend/src/main/java/com/onestroke/onestroke/service/PracticeEvaluationEventService.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/controller/PracticeEvaluationController.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/PracticeEvaluationProcessor.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/PracticeEvaluationSseIntegrationTests.java`

**Interfaces:**
- Produces: `SseEmitter subscribe(Long userId, String taskId)` and `void publish(Long userId, String taskId)`.
- Events: `status` for non-terminal snapshots, `completed` for `succeeded`, and `failed` for `failed`.

- [ ] Write integration tests proving unauthenticated access is rejected, another user's task is hidden, pre-completed tasks return immediately, and subscribed tasks receive completed/failed events.
- [ ] Run `mvn -Dtest=PracticeEvaluationSseIntegrationTests test` and confirm failure because the endpoint/service do not exist.
- [ ] Implement a concurrent emitter registry, ownership lookup through `PracticeEvaluationService.getEvaluation`, post-registration snapshot, terminal completion, cleanup callbacks, and `GET /{taskId}/events` with `text/event-stream`, no-cache, and no-buffer headers.
- [ ] Publish only after successful mapper state changes in claim, retry, success, and failure branches.
- [ ] Re-run the focused backend test and the existing evaluation integration/processor tests.

### Task 2: Authenticated frontend SSE transport

**Files:**
- Create: `frontend/src/views/practice/practiceEvaluationStream.js`
- Test: `frontend/src/views/practice/practiceEvaluationStream.test.js`

**Interfaces:**
- Produces: `streamPracticeEvaluation(taskId, { signal, onEvent, fetchImpl }) : Promise<void>`.
- Parses SSE blocks and supplies `{ event, data }`, attaching `Authorization: Bearer <onestroke_token>` and `Accept: text/event-stream`.

- [ ] Write tests for fragmented chunks, multiple events in one chunk, Bearer authentication, terminal payloads, HTTP errors, and aborts.
- [ ] Run the focused Vitest file and confirm failure because the module is missing.
- [ ] Implement the minimal Fetch/ReadableStream SSE parser without adding a dependency or putting credentials in the URL.
- [ ] Re-run the focused test until green.

### Task 3: Reconnect, recovery, and polling fallback

**Files:**
- Create: `frontend/src/views/practice/practiceEvaluationMonitor.js`
- Create: `frontend/src/views/practice/practiceEvaluationMonitor.test.js`
- Modify: `frontend/src/views/practice/PracticeView.vue`

**Interfaces:**
- Produces: `createPracticeEvaluationMonitor({ taskId, stream, getLatest, onEvaluation, onError, schedule, cancelSchedule })` with `start()` and `stop()`.
- Recovery: after a stream failure, query latest status once; reconnect after 1s, 2s, and 4s; after three failed streams, poll every 1.5s.

- [ ] Write fake-timer tests for normal completion, explicit failed task, disconnect/latest-state recovery, three-disconnect polling fallback, pre-completed snapshot, and stop/unmount cleanup.
- [ ] Run the focused test and confirm failure because the monitor does not exist.
- [ ] Implement one-active-transport state management so stream and polling never run together and transient network errors do not become task failures.
- [ ] Replace `PracticeView.vue`'s direct timer loop with the monitor, stopping the previous monitor before a new task and on unmount.
- [ ] Re-run monitor, stream, existing practice evaluation, and canvas tests.

### Task 4: Repeatable optimization measurements and full verification

**Files:**
- Create: `frontend/src/views/practice/practiceEvaluationPerformance.test.js`
- Modify: `README.md`

**Interfaces:**
- Measurement fixture: controlled 10s and 30s completion times; report status HTTP requests and terminal display delay for legacy 1s/1.5s polling versus SSE delivery.

- [ ] Write deterministic fake-clock measurement tests that execute the legacy polling schedule and the new monitor against the same completion timeline.
- [ ] Confirm the test initially fails until the new monitor exposes its transport counters/timestamps through a test callback.
- [ ] Add the minimal observation callback and document the SSE/recovery behavior and measurement command.
- [ ] Run all backend tests, all frontend tests, and the frontend production build.
- [ ] Record exact test counts, measured request reductions, display-delay changes, and any environmental limits in the final report.
