import { afterEach, describe, expect, it, vi } from 'vitest'
import { createPracticeEvaluationMonitor } from './practiceEvaluationMonitor'

function legacyPollingMetrics(completedAtMs) {
  let observedAtMs = 1000
  let requests = 1
  while (observedAtMs < completedAtMs) {
    observedAtMs += 1500
    requests += 1
  }
  return {
    statusRequests: requests,
    displayDelayMs: observedAtMs - completedAtMs,
  }
}

async function sseMetrics(completedAtMs) {
  let displayedAtMs = null
  const stream = (taskId, { onEvent }) => new Promise((resolve) => {
    setTimeout(() => {
      onEvent({ event: 'completed', data: { task_id: taskId, status: 'succeeded' } })
      resolve()
    }, completedAtMs)
  })
  const monitor = createPracticeEvaluationMonitor({
    taskId: 'eval_performance',
    stream,
    getLatest: vi.fn(),
    onEvaluation: () => {
      displayedAtMs = Date.now()
    },
    now: Date.now,
  })

  const running = monitor.start()
  await vi.advanceTimersByTimeAsync(completedAtMs)
  await running
  return {
    streamRequests: monitor.stats().streamConnections,
    statusRequests: monitor.stats().statusQueries,
    displayDelayMs: displayedAtMs - completedAtMs,
  }
}

describe('practice evaluation transport measurements', () => {
  afterEach(() => vi.useRealTimers())

  it.each([
    { completedAtMs: 10_250, legacyRequests: 8, legacyDelayMs: 1250 },
    { completedAtMs: 30_250, legacyRequests: 21, legacyDelayMs: 750 },
  ])('reduces requests and terminal display delay at $completedAtMs ms', async ({
    completedAtMs,
    legacyRequests,
    legacyDelayMs,
  }) => {
    vi.useFakeTimers()
    vi.setSystemTime(0)

    const before = legacyPollingMetrics(completedAtMs)
    const after = await sseMetrics(completedAtMs)

    expect(before).toEqual({ statusRequests: legacyRequests, displayDelayMs: legacyDelayMs })
    expect(after).toEqual({ streamRequests: 1, statusRequests: 0, displayDelayMs: 0 })
  })
})
