// @vitest-environment jsdom
import { describe, expect, it, vi } from 'vitest'
import { canvasToWhitePngFile, strokesToWhiteDarkPngFile } from './practiceEvaluation'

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

  it('exports model image from strokes with dark ink on a white background', async () => {
    const sourceCanvas = {
      width: 640,
      height: 640,
      getBoundingClientRect: () => ({ width: 320, height: 320 }),
    }
    const fillRect = vi.fn()
    const moveTo = vi.fn()
    const lineTo = vi.fn()
    const stroke = vi.fn()
    const drawImage = vi.fn()
    const context = {
      fillStyle: '',
      strokeStyle: '',
      lineCap: '',
      lineJoin: '',
      lineWidth: 0,
      fillRect,
      beginPath: vi.fn(),
      moveTo,
      lineTo,
      stroke,
      drawImage,
    }
    const exportCanvas = {
      width: 0,
      height: 0,
      getContext: vi.fn(() => context),
      toBlob: vi.fn((callback, type) => {
        callback(new Blob(['model-png'], { type }))
      }),
    }

    vi.spyOn(document, 'createElement').mockReturnValue(exportCanvas)

    const file = await strokesToWhiteDarkPngFile(sourceCanvas, [[
      { x: 10, y: 20 },
      { x: 30, y: 40 },
    ]], 'practice-model.png')

    expect(fillRect).toHaveBeenCalledWith(0, 0, 640, 640)
    expect(context.strokeStyle).toBe('#241f36')
    expect(moveTo).toHaveBeenCalledWith(20, 40)
    expect(lineTo).toHaveBeenCalledWith(60, 80)
    expect(stroke).toHaveBeenCalled()
    expect(drawImage).not.toHaveBeenCalled()
    expect(file.name).toBe('practice-model.png')
    expect(file.type).toBe('image/png')
  })
})
