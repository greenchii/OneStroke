export const DEFAULT_TARGET_STYLE_ID = 'yan_zhenqing_kaishu'

export function buildPracticeEvaluationPayload({ image, recordId, lesson, canvas }) {
  const context = buildPracticeRecordContext({ lesson, canvas })
  return {
    image,
    practiceId: recordId,
    ...context,
  }
}

export function buildPracticeRecordContext({ lesson, canvas, strokesJson }) {
  const context = {
    targetChar: lesson.glyph,
    targetStyleId: lesson.targetStyleId || DEFAULT_TARGET_STYLE_ID,
    courseId: lesson.modelCourseId || lesson.model_course_id,
    referenceId: lesson.referenceId || `lesson_${lesson.id}`,
    canvasWidth: canvas.width,
    canvasHeight: canvas.height,
  }
  if (strokesJson) {
    context.strokesJson = strokesJson
  }
  return context
}

export function buildPracticeEvaluationPresentation(evaluation) {
  const capabilities = evaluation?.capabilities || {}
  const result = evaluation?.result || {}
  const feedback = Array.isArray(result.ai_feedback?.items) ? result.ai_feedback.items : (Array.isArray(result.feedback) ? result.feedback : [])
  const scores = result.scores
  const maskAssets = result.mask_assets || {}
  const overlayUrl = result.overlay_url || ''
  const alignmentOverlayUrl = result.alignment_overlay_url || ''
  const structureScore = Number(scores?.prototype_structure_score)

  return {
    schemaVersionLabel: evaluation?.schema_version ? `Schema v${evaluation.schema_version}` : 'Schema unknown',
    modelVersionLabel: evaluation?.model_version || '模型版本未知',
    showSegmentation: Boolean(capabilities.segmentation && (overlayUrl || alignmentOverlayUrl || Object.keys(maskAssets).length)),
    showScores: Boolean(capabilities.style_scoring && scores),
    structureScoreLabel: Number.isFinite(structureScore) ? `${Math.round(structureScore)} 分` : '',
    structureScoreTone: scoreTone(structureScore),
    showNaturalLanguageFeedback: Boolean(capabilities.natural_language_feedback),
    feedbackSource: result.ai_feedback?.source || 'rules',
    hasFeedback: feedback.length > 0,
    feedback,
    feedbackEmptyText: '暂无结构化反馈，当前仅展示分割结果。',
  }
}

function scoreTone(score) {
  if (!Number.isFinite(score)) return 'neutral'
  if (score < 60) return 'danger'
  if (score >= 90) return 'success'
  return 'warning'
}

function clampPercent(value) {
  if (!Number.isFinite(value)) return 50
  return Math.min(100, Math.max(0, Math.round(value * 10) / 10))
}

function markerPercent(annotation, axis, size) {
  const percentKey = axis === 'x' ? 'x_pct' : 'y_pct'
  if (annotation[percentKey] !== undefined) {
    return clampPercent(Number(annotation[percentKey]))
  }
  if (!size) return 50
  return clampPercent((Number(annotation[axis]) / size) * 100)
}

export function buildPracticeEvaluationAnnotationMarkers(evaluation, canvas = {}) {
  const annotations = evaluation?.result?.annotations
  if (!Array.isArray(annotations)) return []

  return annotations.map((annotation, index) => {
    const type = annotation.type || 'annotation'
    const severity = annotation.severity || 'info'
    return {
      key: `${type}-${index}`,
      label: annotation.label || annotation.message || `Annotation ${index + 1}`,
      type,
      severity,
      left: `${markerPercent(annotation, 'x', canvas.width)}%`,
      top: `${markerPercent(annotation, 'y', canvas.height)}%`,
    }
  })
}

export function buildStrokePoint(event, canvas, startTimeMs) {
  const rect = canvas.getBoundingClientRect()
  return {
    x: Math.round((event.clientX - rect.left) * 100) / 100,
    y: Math.round((event.clientY - rect.top) * 100) / 100,
    t_ms: Math.max(0, Math.round(event.timeStamp - startTimeMs)),
    pressure: event.pressure || 0,
  }
}

export function serializeStrokeGroups(strokeGroups) {
  return JSON.stringify({ strokes: strokeGroups })
}

export function canvasToWhitePngFile(canvas, fileName) {
  return new Promise((resolve, reject) => {
    const exportCanvas = document.createElement('canvas')
    exportCanvas.width = canvas.width
    exportCanvas.height = canvas.height

    const exportContext = exportCanvas.getContext('2d')
    if (!exportContext) {
      reject(new Error('Practice image generation failed'))
      return
    }

    exportContext.fillStyle = '#fff'
    exportContext.fillRect(0, 0, exportCanvas.width, exportCanvas.height)
    exportContext.drawImage(canvas, 0, 0)

    exportCanvas.toBlob((blob) => {
      if (!blob) {
        reject(new Error('Practice image generation failed'))
        return
      }
      resolve(new File([blob], fileName, { type: 'image/png' }))
    }, 'image/png')
  })
}

export function normalizePracticeEvaluation(response) {
  return response?.data ?? response
}

export function isPracticeEvaluationPending(evaluation) {
  return ['queued', 'running'].includes(evaluation?.status)
}

export function canRetryPracticeEvaluation(status) {
  return ['failed', 'idle'].includes(status)
}

export function getPracticeEvaluationErrorAction(error) {
  const status = error?.status
  const code = error?.code
  const message = error?.message || ''

  if (status === 429) {
    return {
      status: 'analyzing',
      stopPolling: false,
      retryAfterMs: error.retryAfterMs || 3000,
      message: '请求过于频繁，稍后自动重试。',
    }
  }

  if (status === 404) {
    return {
      status: 'failed',
      stopPolling: true,
      refreshRecords: true,
      message: '分析任务不存在，已停止轮询，请刷新练习记录。',
    }
  }

  if (code === 'REFERENCE_NOT_READY' || message.includes('reference')) {
    return {
      status: 'succeeded',
      stopPolling: true,
      fallbackToBasicSegmentation: true,
      message: '参考字资源未准备，已回退到基础分割展示。',
    }
  }

  if (status === 503 || code === 'MODEL_SERVICE_UNAVAILABLE') {
    return {
      status: 'failed',
      stopPolling: true,
      message: '模型服务暂不可用，请稍后重试。',
    }
  }

  if (code === 'MODEL_INFERENCE_FAILED') {
    return {
      status: 'failed',
      stopPolling: true,
      message: '模型推理失败，练习记录已保留，可重新分析。',
    }
  }

  if (status === 400 || message.includes('Invalid image') || message.includes('Unsupported image')) {
    return {
      status: 'failed',
      stopPolling: true,
      message: '图片无法分析，请重新书写。',
    }
  }

  return {
    status: 'failed',
    stopPolling: true,
    message: message || 'AI 分析失败，可重新分析。练习记录已保存。',
  }
}
