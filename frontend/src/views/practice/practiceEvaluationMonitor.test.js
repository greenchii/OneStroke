import { afterEach, describe, expect, it, vi } from 'vitest'
import { createPracticeEvaluationMonitor } from './practiceEvaluationMonitor'

async function flush() {
  await Promise.resolve()
  await Promise.resolve()
  await Promise.resolve()
}

describe('practice evaluation status monitor', () => {
  afterEach(() => vi.useRealTimers())

  it.each([
    ['completed', 'succeeded'],
    ['failed', 'failed'],
  ])('renders terminal %s events and stops', async (event, status) => {
    const evaluations = []
    const stream = vi.fn(async (taskId, options) => {
      options.onEvent({ event, data: { task_id: taskId, status } })
    })
    const monitor = createPracticeEvaluationMonitor({
      taskId: 'eval_1',
      stream,
      getLatest: vi.fn(),
      onEvaluation: (evaluation) => evaluations.push(evaluation),
    })

    await monitor.start()

    expect(evaluations).toEqual([{ task_id: 'eval_1', status }])
    expect(monitor.stats()).toMatchObject({ streamConnections: 1, statusQueries: 0, stopped: true })
  })

  it('queries the latest state after a disconnect before reconnecting', async () => {
    const latest = vi.fn().mockResolvedValue({ task_id: 'eval_2', status: 'succeeded' })
    const evaluations = []
    const monitor = createPracticeEvaluationMonitor({
      taskId: 'eval_2',
      stream: vi.fn().mockRejectedValue(new TypeError('network disconnected')),
      getLatest: latest,
      onEvaluation: (evaluation) => evaluations.push(evaluation),
    })

    await monitor.start()

    expect(latest).toHaveBeenCalledOnce()
    expect(evaluations.at(-1)?.status).toBe('succeeded')
    expect(monitor.stats()).toMatchObject({ streamConnections: 1, statusQueries: 1, stopped: true })
  })

  it('falls back to polling after three reconnect attempts', async () => {
    vi.useFakeTimers()
    const stream = vi.fn().mockRejectedValue(new TypeError('SSE unavailable'))
    const latest = vi.fn()
      .mockResolvedValueOnce({ status: 'running' })
      .mockResolvedValueOnce({ status: 'running' })
      .mockResolvedValueOnce({ status: 'running' })
      .mockResolvedValueOnce({ status: 'running' })
      .mockResolvedValueOnce({ status: 'succeeded' })
    const monitor = createPracticeEvaluationMonitor({
      taskId: 'eval_3',
      stream,
      getLatest: latest,
      onEvaluation: vi.fn(),
    })

    const running = monitor.start()
    await flush()
    await vi.advanceTimersByTimeAsync(1000)
    await vi.advanceTimersByTimeAsync(2000)
    await vi.advanceTimersByTimeAsync(4000)
    await vi.advanceTimersByTimeAsync(1500)
    await running

    expect(stream).toHaveBeenCalledTimes(4)
    expect(latest).toHaveBeenCalledTimes(5)
    expect(monitor.stats()).toMatchObject({
      streamConnections: 4,
      statusQueries: 5,
      fallbackPolls: 1,
      stopped: true,
    })
  })

  it('falls back immediately when the server does not provide an SSE stream', async () => {
    vi.useFakeTimers()
    const unavailable = Object.assign(new Error('SSE unavailable'), { code: 'SSE_UNAVAILABLE' })
    const latest = vi.fn()
      .mockResolvedValueOnce({ status: 'running' })
      .mockResolvedValueOnce({ status: 'succeeded' })
    const monitor = createPracticeEvaluationMonitor({
      taskId: 'eval_no_sse',
      stream: vi.fn().mockRejectedValue(unavailable),
      getLatest: latest,
      onEvaluation: vi.fn(),
    })

    const running = monitor.start()
    await flush()
    await vi.advanceTimersByTimeAsync(1500)
    await running

    expect(monitor.stats()).toMatchObject({
      streamConnections: 1,
      statusQueries: 2,
      fallbackPolls: 1,
      stopped: true,
    })
  })

  it('aborts the stream and clears scheduled recovery when stopped', async () => {
    vi.useFakeTimers()
    let capturedSignal
    const stream = vi.fn((taskId, options) => {
      capturedSignal = options.signal
      return Promise.reject(new TypeError('disconnect'))
    })
    const monitor = createPracticeEvaluationMonitor({
      taskId: 'eval_4',
      stream,
      getLatest: vi.fn().mockResolvedValue({ status: 'running' }),
      onEvaluation: vi.fn(),
    })

    const running = monitor.start()
    await flush()
    monitor.stop()
    await vi.runAllTimersAsync()
    await running

    expect(capturedSignal.aborted).toBe(true)
    expect(stream).toHaveBeenCalledOnce()
    expect(monitor.stats().stopped).toBe(true)
  })
})
