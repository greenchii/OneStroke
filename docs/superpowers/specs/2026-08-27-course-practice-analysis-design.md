# Course Practice Analysis Design

## Scope

Keep `POST /api/v1/practice-evaluations`, but require `image`, `practice_id`, `course_id`, and `target_char`. `target_style_id`, canvas metadata, and strokes remain optional compatibility fields. `reference_id` is rejected and never accepted from the browser.

## Architecture

The request validates ownership and the local course snapshot, persists the original image, and inserts one durable `pending` row keyed by `(user_id, practice_id)`. A scheduled database worker atomically claims due work as `running`, calls the GPU model, validates the response identity, downloads all result assets, stores them in platform storage, and finishes the row as `succeeded` or `failed`.

Existing `pending`, `running`, or `succeeded` work is returned idempotently. A `failed` row is reset to `pending` for a new attempt cycle without creating a second analysis version.

## Retry and failure policy

- Maximum attempts: 3.
- Retry delays: 5 seconds, then 15 seconds.
- Retry: timeout, connection failure, HTTP 429, and HTTP 5xx.
- Do not retry other HTTP 4xx failures.
- A stale `running` task is recoverable after 60 seconds.
- The original uploaded image is retained for every failure path after task creation.

## Persistence

`practice_evaluations` stores `course_id`, backend task ID, model task ID, state, attempt metadata, original image URL, model version, reference ID, complete raw result JSON, public result JSON, platform asset URL JSON, timing, and mapped error information. `target_style_id` is nullable.

The stored assets are `overlay`, `alignment-overlay`, `mask-vec1`, `mask-vec2`, `mask-vec3`, `mask-vec4`, `mask-vec5`, and `mask-keypoint`. Model temporary URLs are used only during processing and are not retained in the public result or asset URL snapshot.

## API behavior

Creation immediately returns HTTP 202 with the backend task ID and `pending` (or the existing idempotent state). Polling returns `pending`, `running`, `succeeded`, or `failed`. Successful results expose platform long-lived URLs. Asset access remains ownership-checked.

## Verification

Integration tests cover required fields, forbidden `reference_id`, course membership, idempotency, failed retry, all state transitions, retryability mapping, response identity validation, original-image retention, nine persisted assets, and absence of model URLs. Full Maven regression remains required.
