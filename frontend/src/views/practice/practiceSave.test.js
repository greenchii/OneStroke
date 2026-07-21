import { describe, expect, it, vi } from 'vitest'
import { savePracticeSession } from './practiceSave'

describe('practice session saving', () => {
  it('creates a record when the session has not been saved', async () => {
    const create = vi.fn().mockResolvedValue({ id: 18 })
    const update = vi.fn()
    const payload = { title: '永字练习', image: 'practice.png' }

    const result = await savePracticeSession({ recordId: null, payload, create, update })

    expect(create).toHaveBeenCalledWith(payload)
    expect(update).not.toHaveBeenCalled()
    expect(result).toEqual({ id: 18 })
  })

  it('updates the existing record after the first save', async () => {
    const create = vi.fn()
    const update = vi.fn().mockResolvedValue({ id: 18 })
    const payload = { title: '永字练习', image: 'practice-updated.png' }

    const result = await savePracticeSession({ recordId: 18, payload, create, update })

    expect(update).toHaveBeenCalledWith(18, payload)
    expect(create).not.toHaveBeenCalled()
    expect(result).toEqual({ id: 18 })
  })
})
