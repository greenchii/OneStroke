function parseEventBlock(block) {
  let event = 'message'
  let id = ''
  const dataLines = []

  for (const line of block.split(/\r?\n/)) {
    if (!line || line.startsWith(':')) continue
    const separator = line.indexOf(':')
    const field = separator === -1 ? line : line.slice(0, separator)
    const rawValue = separator === -1 ? '' : line.slice(separator + 1)
    const value = rawValue.startsWith(' ') ? rawValue.slice(1) : rawValue
    if (field === 'event') event = value
    if (field === 'id') id = value
    if (field === 'data') dataLines.push(value)
  }

  if (!dataLines.length) return null
  return { event, id, data: JSON.parse(dataLines.join('\n')) }
}

export async function streamPracticeEvaluation(taskId, {
  signal,
  onEvent,
  fetchImpl = fetch,
  getToken = () => localStorage.getItem('onestroke_token'),
} = {}) {
  const token = getToken()
  const headers = { Accept: 'text/event-stream' }
  if (token) headers.Authorization = `Bearer ${token}`

  const response = await fetchImpl(`/api/v1/practice-evaluations/${taskId}/events`, {
    method: 'GET',
    headers,
    signal,
    cache: 'no-store',
  })

  if (!response.ok) {
    if (response.status === 401 && typeof localStorage !== 'undefined') {
      localStorage.removeItem('onestroke_token')
      localStorage.removeItem('onestroke_user')
      if (typeof window !== 'undefined' && window.location.pathname !== '/login') {
        window.location.assign('/login')
      }
    }
    const error = new Error(`SSE request failed with status ${response.status}`)
    error.status = response.status
    throw error
  }
  if (!response.headers.get('Content-Type')?.includes('text/event-stream') || !response.body) {
    const error = new Error('SSE unavailable')
    error.code = 'SSE_UNAVAILABLE'
    throw error
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  try {
    while (true) {
      const { done, value } = await reader.read()
      buffer += decoder.decode(value || new Uint8Array(), { stream: !done })
      const blocks = buffer.split(/\r?\n\r?\n/)
      buffer = blocks.pop() || ''
      for (const block of blocks) {
        const parsed = parseEventBlock(block)
        if (parsed) onEvent?.(parsed)
      }
      if (done) break
    }
  } finally {
    reader.releaseLock()
  }
}
