import { describe, expect, it, vi } from 'vitest'
import { streamPracticeEvaluation } from './practiceEvaluationStream'

function streamResponse(chunks, init = {}) {
  const encoder = new TextEncoder()
  return new Response(new ReadableStream({
    start(controller) {
      chunks.forEach((chunk) => controller.enqueue(encoder.encode(chunk)))
      controller.close()
    },
  }), {
    status: init.status || 200,
    headers: { 'Content-Type': init.contentType || 'text/event-stream' },
  })
}

describe('practice evaluation SSE transport', () => {
  it('authenticates and parses fragmented SSE events', async () => {
    const fetchImpl = vi.fn().mockResolvedValue(streamResponse([
      'event:status\nid:1\ndata:{"task_id":"eval_1","status":"run',
      'ning"}\n\nevent:completed\nid:2\ndata:{"task_id":"eval_1","status":"succeeded"}\n\n',
    ]))
    const events = []

    await streamPracticeEvaluation('eval_1', {
      fetchImpl,
      getToken: () => 'jwt-token',
      onEvent: (event) => events.push(event),
    })

    expect(fetchImpl).toHaveBeenCalledWith('/api/v1/practice-evaluations/eval_1/events', expect.objectContaining({
      headers: {
        Accept: 'text/event-stream',
        Authorization: 'Bearer jwt-token',
      },
    }))
    expect(events).toEqual([
      { event: 'status', id: '1', data: { task_id: 'eval_1', status: 'running' } },
      { event: 'completed', id: '2', data: { task_id: 'eval_1', status: 'succeeded' } },
    ])
  })

  it('rejects non-SSE and unsuccessful responses with status details', async () => {
    await expect(streamPracticeEvaluation('eval_2', {
      fetchImpl: vi.fn().mockResolvedValue(new Response('unauthorized', { status: 401 })),
      getToken: () => 'jwt-token',
      onEvent: vi.fn(),
    })).rejects.toMatchObject({ status: 401 })

    await expect(streamPracticeEvaluation('eval_2', {
      fetchImpl: vi.fn().mockResolvedValue(streamResponse(['{}'], { contentType: 'application/json' })),
      getToken: () => 'jwt-token',
      onEvent: vi.fn(),
    })).rejects.toThrow('SSE unavailable')
  })

  it('stops reading when aborted', async () => {
    const controller = new AbortController()
    const fetchImpl = vi.fn().mockImplementation(async (url, options) => {
      expect(options.signal).toBe(controller.signal)
      throw new DOMException('Aborted', 'AbortError')
    })

    controller.abort()
    await expect(streamPracticeEvaluation('eval_3', {
      fetchImpl,
      getToken: () => 'jwt-token',
      signal: controller.signal,
      onEvent: vi.fn(),
    })).rejects.toMatchObject({ name: 'AbortError' })
  })
})
