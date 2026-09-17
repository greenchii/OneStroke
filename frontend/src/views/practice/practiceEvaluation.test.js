import { describe, expect, it } from 'vitest'
import {
  DEFAULT_TARGET_STYLE_ID,
  buildPracticeEvaluationPayload,
  buildPracticeEvaluationProgress,
  buildPracticeEvaluationPresentation,
  buildPracticeRecordContext,
  buildPracticeEvaluationAnnotationMarkers,
  buildStrokePoint,
  canRetryPracticeEvaluation,
  endStrokeCapture,
  enforcePracticeImageLimit,
  getPracticeEvaluationErrorAction,
  isPracticeEvaluationPending,
  normalizePracticeEvaluation,
  serializeStrokeGroups,
} from './practiceEvaluation'

describe('practice evaluation state helpers', () => {
  it('builds the required AI analysis payload from the current practice page state', () => {
    const image = new File(['practice-image'], 'practice.png', { type: 'image/png' })
    const payload = buildPracticeEvaluationPayload({
      image,
      recordId: 18,
      lesson: { id: 7, glyph: '永' },
      canvas: { width: 1536, height: 968 },
    })

    expect(payload).toEqual({
      image,
      practiceId: 18,
      targetChar: '永',
      targetStyleId: DEFAULT_TARGET_STYLE_ID,
      canvasWidth: 1536,
      canvasHeight: 968,
    })
  })

  it('uses lesson-specific style and course id when present', () => {
    const image = new File(['practice-image'], 'practice.png', { type: 'image/png' })
    const payload = buildPracticeEvaluationPayload({
      image,
      recordId: 18,
      lesson: {
        id: 7,
        glyph: '永',
        targetStyleId: 'zhao_mengfu_kaishu',
        modelCourseId: 'ouyang_xun_regular_100_beta',
      },
      canvas: { width: 1024, height: 1024 },
    })

    expect(payload.targetStyleId).toBe('zhao_mengfu_kaishu')
    expect(payload.courseId).toBe('ouyang_xun_regular_100_beta')
    expect(payload.referenceId).toBeUndefined()
  })

  it('builds practice record context for persistence', () => {
    expect(buildPracticeRecordContext({
      lesson: {
        id: 7,
        glyph: '永',
        targetStyleId: 'zhao_mengfu_kaishu',
        modelCourseId: 'ouyang_xun_regular_100_beta',
      },
      canvas: { width: 1024, height: 768 },
      strokesJson: '{"strokes":[]}',
    })).toEqual({
      targetChar: '永',
      targetStyleId: 'zhao_mengfu_kaishu',
      courseId: 'ouyang_xun_regular_100_beta',
      canvasWidth: 1024,
      canvasHeight: 768,
      strokesJson: '{"strokes":[]}',
    })
  })

  it('normalizes wrapped API responses', () => {
    expect(normalizePracticeEvaluation({ data: { task_id: 'eval_1' } })).toEqual({ task_id: 'eval_1' })
    expect(normalizePracticeEvaluation({ task_id: 'eval_2' })).toEqual({ task_id: 'eval_2' })
  })

  it('identifies polling states', () => {
    expect(isPracticeEvaluationPending({ status: 'pending' })).toBe(true)
    expect(isPracticeEvaluationPending({ status: 'running' })).toBe(true)
    expect(isPracticeEvaluationPending({ status: 'succeeded' })).toBe(false)
    expect(isPracticeEvaluationPending({ status: 'failed' })).toBe(false)
  })

  it('commits a completed stroke and resets the active capture', () => {
    const existing = [[{ x: 1, y: 1 }]]
    const current = [{ x: 2, y: 2 }, { x: 3, y: 3 }]

    expect(endStrokeCapture(existing, current)).toEqual({
      strokeGroups: [...existing, current],
      currentStroke: null,
      drawing: false,
    })
  })

  it('discards a cancelled stroke without preventing the next stroke', () => {
    const existing = [[{ x: 1, y: 1 }]]
    const cancelled = endStrokeCapture(existing, [{ x: 2, y: 2 }], { cancelled: true })
    expect(cancelled).toEqual({
      strokeGroups: existing,
      currentStroke: null,
      drawing: false,
    })

    const next = [{ x: 4, y: 4 }, { x: 5, y: 5 }]
    expect(endStrokeCapture(cancelled.strokeGroups, next).strokeGroups).toEqual([...existing, next])
  })

  it('serializes an empty stroke list after clearing capture state', () => {
    const cleared = endStrokeCapture([], null, { cancelled: true })
    expect(serializeStrokeGroups(cleared.strokeGroups)).toBe('{"strokes":[]}')
  })

  it('builds retry progress while remaining compatible with legacy responses', () => {
    expect(buildPracticeEvaluationProgress({
      status: 'running',
      attempt_count: 2,
      max_attempts: 3,
    })).toBe('正在进行第 2/3 次尝试')
    expect(buildPracticeEvaluationProgress({
      status: 'pending',
      attempt_count: 1,
      max_attempts: 3,
    })).toBe('正在进行第 2/3 次尝试')
    expect(buildPracticeEvaluationProgress({ status: 'pending' })).toBe('AI 分析中，请稍候。')
  })

  it('rejects generated practice images larger than 10MB', () => {
    expect(enforcePracticeImageLimit(new File(['ok'], 'ok.png'))).toBeInstanceOf(File)
    expect(() => enforcePracticeImageLimit({ size: 10 * 1024 * 1024 + 1 })).toThrow('练习图片不能超过 10MB')
  })

  it('allows retry only before analysis or after failure', () => {
    expect(canRetryPracticeEvaluation('idle')).toBe(true)
    expect(canRetryPracticeEvaluation('failed')).toBe(true)
    expect(canRetryPracticeEvaluation('analyzing')).toBe(false)
    expect(canRetryPracticeEvaluation('succeeded')).toBe(false)
  })

  it('maps AI analysis errors to user-facing recovery actions', () => {
    expect(getPracticeEvaluationErrorAction({ status: 400, message: 'Invalid image' })).toMatchObject({
      status: 'failed',
      stopPolling: true,
      message: '图片无法分析，请重新书写。',
    })
    expect(getPracticeEvaluationErrorAction({ status: 404 })).toMatchObject({
      status: 'failed',
      stopPolling: true,
      refreshRecords: true,
    })
    expect(getPracticeEvaluationErrorAction({ status: 429, retryAfterMs: 2400 })).toMatchObject({
      status: 'analyzing',
      retryAfterMs: 2400,
    })
    expect(getPracticeEvaluationErrorAction({ status: 503 })).toMatchObject({
      status: 'failed',
      stopPolling: true,
      message: '模型服务暂不可用，请稍后重试。',
    })
  })

  it('falls back when reference assets are not ready', () => {
    expect(getPracticeEvaluationErrorAction({ code: 'REFERENCE_NOT_READY' })).toMatchObject({
      status: 'succeeded',
      fallbackToBasicSegmentation: true,
      message: '参考字资源未准备，已回退到基础分割展示。',
    })
  })

  it('builds display metadata from schema version and capabilities', () => {
    const presentation = buildPracticeEvaluationPresentation({
      schema_version: 1,
      model_version: 'mock-segformer-b2-v1',
      capabilities: {
        segmentation: true,
        style_scoring: false,
        natural_language_feedback: false,
      },
      result: {
        feedback: [],
        scores: null,
        overlay_url: '/assets/overlay.png',
        mask_assets: { vec1: '/assets/vec1.png' },
      },
    })

    expect(presentation).toMatchObject({
      schemaVersionLabel: 'Schema v1',
      modelVersionLabel: 'mock-segformer-b2-v1',
      showSegmentation: true,
      showScores: false,
      showNaturalLanguageFeedback: false,
      hasFeedback: false,
      feedbackEmptyText: '暂无结构化反馈，当前仅展示分割结果。',
    })
  })

  it('prefers model ai feedback items and exposes the structure score label', () => {
    const presentation = buildPracticeEvaluationPresentation({
      schema_version: 1,
      model_version: 'segformer-b2-v1',
      capabilities: {
        segmentation: true,
        style_scoring: true,
        natural_language_feedback: true,
      },
      result: {
        scores: { prototype_structure_score: 6.18 },
        feedback: [{ message: 'fallback' }],
        ai_feedback: {
          source: 'deterministic',
          items: [{ title: '整体大小比例', message: '面积偏大', action: '控制整体大小' }],
        },
        alignment_overlay_url: '/api/alignment',
      },
    })

    expect(presentation.feedback).toEqual([{ title: '整体大小比例', message: '面积偏大', action: '控制整体大小' }])
    expect(presentation.structureScoreLabel).toBe('6 分')
    expect(presentation.structureScoreTone).toBe('danger')
    expect(presentation.feedbackSource).toBe('deterministic')
  })

  it('displays fractional model structure scores as percentages', () => {
    const presentation = buildPracticeEvaluationPresentation({
      capabilities: { style_scoring: true },
      result: { scores: { prototype_structure_score: 0.4191546521500497 } },
    })

    expect(presentation.structureScoreLabel).toBe('42 分')
    expect(presentation.structureScoreTone).toBe('danger')
  })

  it('maps structure score tones for display emphasis', () => {
    function tone(score) {
      return buildPracticeEvaluationPresentation({
        capabilities: { style_scoring: true },
        result: { scores: { prototype_structure_score: score } },
      }).structureScoreTone
    }

    expect(tone(59.9)).toBe('danger')
    expect(tone(60)).toBe('warning')
    expect(tone(80)).toBe('warning')
    expect(tone(90)).toBe('success')
  })

  it('builds reserved annotation markers for frontend overlay display', () => {
    const markers = buildPracticeEvaluationAnnotationMarkers({
      result: {
        annotations: [
          { type: 'stroke_hint', label: 'horizontal stroke', x_pct: 42, y_pct: 34, severity: 'info' },
          { type: 'structure_warning', label: 'center balance', x: 768, y: 640, severity: 'warning' },
          { type: 'unknown', label: '', x_pct: 120, y_pct: -5 },
        ],
      },
    }, { width: 1536, height: 1024 })

    expect(markers).toEqual([
      {
        key: 'stroke_hint-0',
        label: 'horizontal stroke',
        type: 'stroke_hint',
        severity: 'info',
        left: '42%',
        top: '34%',
      },
      {
        key: 'structure_warning-1',
        label: 'center balance',
        type: 'structure_warning',
        severity: 'warning',
        left: '50%',
        top: '62.5%',
      },
      {
        key: 'unknown-2',
        label: 'Annotation 3',
        type: 'unknown',
        severity: 'info',
        left: '100%',
        top: '0%',
      },
    ])
  })

  it('serializes pointer stroke data for backend persistence', () => {
    const start = 1000
    const canvas = {
      getBoundingClientRect: () => ({ left: 10, top: 20 }),
    }
    const event = {
      clientX: 42,
      clientY: 65,
      timeStamp: 1120,
      pressure: 0.62,
    }

    expect(buildStrokePoint(event, canvas, start)).toEqual({
      x: 32,
      y: 45,
      t_ms: 120,
      pressure: 0.62,
    })
    expect(serializeStrokeGroups([[buildStrokePoint(event, canvas, start)]])).toBe(
      '{"strokes":[[{"x":32,"y":45,"t_ms":120,"pressure":0.62}]]}',
    )
  })
})
