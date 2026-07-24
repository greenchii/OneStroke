// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { canvasToWhitePngFile } from './practiceEvaluation'

describe('practice canvas export', () => {
  it('exports practice canvas as a white-background png file', async () => {
    const sourceCanvas = {
      width: 320,
      height: 180,
    }
    const fillRect = vi.fn()
    const drawImage = vi.fn()
    const toBlob = vi.fn((callback, type) => {
      callback(new Blob(['white-png'], { type }))
    })
    const exportCanvas = {
      width: 0,
      height: 0,
      getContext: vi.fn(() => ({
        fillStyle: '',
        fillRect,
        drawImage,
      })),
      toBlob,
    }

    vi.spyOn(document, 'createElement').mockReturnValue(exportCanvas)

    const file = await canvasToWhitePngFile(sourceCanvas, 'practice-7.png')

    expect(exportCanvas.width).toBe(320)
    expect(exportCanvas.height).toBe(180)
    expect(fillRect).toHaveBeenCalledWith(0, 0, 320, 180)
    expect(drawImage).toHaveBeenCalledWith(sourceCanvas, 0, 0)
    expect(toBlob).toHaveBeenCalledWith(expect.any(Function), 'image/png')
    expect(file.name).toBe('practice-7.png')
    expect(file.type).toBe('image/png')
  })
})
