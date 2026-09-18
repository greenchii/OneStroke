# Chat Message Retry Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add visible chat send states and idempotent retry behavior while preserving the existing REST/STOMP deduplication flow.

**Architecture:** Keep operation state on optimistic message objects already owned by `ChatView.vue`. Route every optimistic message, HTTP acknowledgement, realtime event, and reconnect snapshot through the existing message merge path; retries call the same send function with the original immutable payload.

**Tech Stack:** Vue 3 Composition API, Vitest, Vue Test Utils, Axios, STOMP, Spring Boot integration tests

## Global Constraints

- A retry must reuse the original conversation, content, type, image URL, and `clientMessageId`.
- A normal composer send always generates a new `clientMessageId`.
- HTTP 409 must show a message-id conflict explanation.
- HTTP acknowledgement, STOMP delivery, and reconnect history must render one message.
- Make surgical changes only to the chat view and its tests unless verification reveals a contract defect.

---

### Task 1: Failed text state and same-operation retry

**Files:**
- Modify: `frontend/src/views/profile/ChatView.vue`
- Test: `frontend/src/views/profile/ChatView.test.js`

**Interfaces:**
- Consumes: `sendChatMessage(conversationId, payload)` and the existing `mergeMessageLists(current, incoming)` function.
- Produces: optimistic message fields `sendState`, `sendError`, and `retryPayload`; `retryMessage(message)` for the template retry action.

- [ ] **Step 1: Write failing tests**

Add tests that reject the first request, assert the failed bubble remains with `发送失败` and a retry button, click retry, and assert both API calls use the same payload object values and `clientMessageId`.

- [ ] **Step 2: Verify the tests fail for the missing failure UI**

Run: `npm test -- src/views/profile/ChatView.test.js`

Expected: FAIL because the current catch branch removes the optimistic message and no retry action exists.

- [ ] **Step 3: Implement the minimal state transitions**

Change `sendPayload` so it merges `{ sendState: 'sending' }`, merges the acknowledgement as `{ sendState: 'sent' }`, and on rejection merges `{ sendState: 'failed', sendError, retryPayload: payload }`. Add `retryMessage(message)` which calls `sendPayload(message.conversationId, message.retryPayload, message)` without generating an ID.

- [ ] **Step 4: Render state and retry controls**

For the sender's bubble, show `发送中`, `发送失败`, or `已发送`; show a retry button only for `failed`. Disable that retry while the same message is sending.

- [ ] **Step 5: Run the focused tests**

Run: `npm test -- src/views/profile/ChatView.test.js`

Expected: the new failure/retry tests and existing chat tests pass.

### Task 2: New ID for edited resend and explicit conflict handling

**Files:**
- Modify: `frontend/src/views/profile/ChatView.vue`
- Test: `frontend/src/views/profile/ChatView.test.js`

**Interfaces:**
- Consumes: Axios-derived errors with `status`, and `crypto.randomUUID()` for new composer sends.
- Produces: conflict copy `消息编号冲突，请修改内容后重新发送` while retaining the failed operation.

- [ ] **Step 1: Write failing tests**

Add one test where a failed operation is followed by edited composer content and verify the second normal send uses a different ID. Add one test where a 409 rejection retains the bubble and renders the conflict copy.

- [ ] **Step 2: Verify the tests fail for current behavior**

Run: `npm test -- src/views/profile/ChatView.test.js`

Expected: FAIL because failed bubbles are removed and all failures use the backend message directly.

- [ ] **Step 3: Implement conflict copy without changing the backend contract**

Map `requestError.status === 409` to the explicit conflict copy when storing the failed state and page-level error. Leave normal composer ID generation unchanged so edited sends receive a fresh UUID.

- [ ] **Step 4: Run the focused tests**

Run: `npm test -- src/views/profile/ChatView.test.js`

Expected: all chat view tests pass.

### Task 3: Deduplication regression and full verification

**Files:**
- Modify only if a regression test exposes a defect: `frontend/src/views/profile/ChatView.vue`
- Test: `frontend/src/views/profile/ChatView.test.js`

**Interfaces:**
- Consumes: server `id`, browser `clientMessageId`, `CHAT_MESSAGE_CREATED`, and reconnect REST pages.
- Produces: exactly one rendered bubble per logical message.

- [ ] **Step 1: Add a regression test for response/event order**

Cover both HTTP-first and STOMP-first completion using the same `clientMessageId`; assert one bubble remains and its state is `sent`.

- [ ] **Step 2: Verify red if state merging is incomplete, then implement the smallest correction**

Run: `npm test -- src/views/profile/ChatView.test.js`

Expected before correction: FAIL only if a realtime message can retain or overwrite the wrong local state. Preserve local-only retry metadata only while failed; authoritative messages always set `sent`.

- [ ] **Step 3: Run frontend verification**

Run: `npm test`

Expected: all Vitest suites pass.

Run: `npm run build`

Expected: Vite build exits with code 0.

- [ ] **Step 4: Run backend idempotency verification**

Run from `backend`: `mvn '-Dtest=ChatIntegrationTests' test`

Expected: duplicate/concurrent submissions persist one row and payload conflicts return 409.

- [ ] **Step 5: Review the final diff**

Run: `git diff --check` and `git status --short`

Expected: no whitespace errors; only the planned chat files and plan document are changed after the earlier design commit.
