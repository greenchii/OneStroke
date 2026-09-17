const DEFAULT_RECONNECT_DELAYS = [1000, 2000, 4000]
const DEFAULT_POLL_DELAY = 1500

function normalize(response) {
  return response?.data ?? response
}

function isTerminal(evaluation) {
  return ['succeeded', 'failed'].includes(evaluation?.status)
}

function isPermanentTransportError(error) {
  return [400, 401, 403, 404].includes(error?.status)
}

export function createPracticeEvaluationMonitor({
  taskId,
  stream,
  getLatest,
  onEvaluation,
  onError = () => {},
  onObservation = () => {},
  schedule = setTimeout,
  cancelSchedule = clearTimeout,
  reconnectDelays = DEFAULT_RECONNECT_DELAYS,
  pollDelay = DEFAULT_POLL_DELAY,
  now = () => (typeof performance === 'undefined' ? Date.now() : performance.now()),
}) {
  let stopped = false
  let started = false
  let timer = null
  let controller = null
  let reconnectAttempt = 0
  let resolveDone
  const counters = {
    streamConnections: 0,
    statusQueries: 0,
    fallbackPolls: 0,
    eventsReceived: 0,
  }
  const done = new Promise((resolve) => {
    resolveDone = resolve
  })

  function observe(type, detail = {}) {
    onObservation({ type, taskId, at: now(), ...detail })
  }

  function clearTimer() {
    if (timer !== null) {
      cancelSchedule(timer)
      timer = null
    }
  }

  function finish() {
    if (stopped) return
    stopped = true
    clearTimer()
    controller?.abort()
    resolveDone()
  }

  function acceptEvaluation(response, source) {
    const evaluation = normalize(response)
    counters.eventsReceived += source === 'sse' ? 1 : 0
    observe('evaluation', { source, status: evaluation?.status })
    onEvaluation(evaluation)
    if (isTerminal(evaluation)) {
      finish()
      return true
    }
    return false
  }

  async function queryLatest(source) {
    counters.statusQueries += 1
    if (source === 'poll') counters.fallbackPolls += 1
    observe('status_query', { source })
    const evaluation = await getLatest(taskId)
    return acceptEvaluation(evaluation, source)
  }

  function scheduleNext(callback, delay, type) {
    clearTimer()
    observe(type, { delay })
    timer = schedule(() => {
      timer = null
      void callback()
    }, delay)
  }

  async function poll() {
    if (stopped) return
    try {
      if (await queryLatest('poll')) return
    } catch (error) {
      if (isPermanentTransportError(error)) {
        onError(error)
        finish()
        return
      }
      observe('poll_error', { status: error?.status })
    }
    if (!stopped) scheduleNext(poll, pollDelay, 'poll_scheduled')
  }

  async function recover(error) {
    if (stopped || error?.name === 'AbortError') return
    observe('stream_error', { status: error?.status })
    if (isPermanentTransportError(error)) {
      onError(error)
      finish()
      return
    }

    try {
      if (await queryLatest('recovery')) return
    } catch (latestError) {
      if (isPermanentTransportError(latestError)) {
        onError(latestError)
        finish()
        return
      }
      observe('recovery_query_error', { status: latestError?.status })
    }

    if (error?.code === 'SSE_UNAVAILABLE') {
      scheduleNext(poll, pollDelay, 'fallback_started')
      return
    }

    if (reconnectAttempt < reconnectDelays.length) {
      const delay = reconnectDelays[reconnectAttempt]
      reconnectAttempt += 1
      scheduleNext(connect, delay, 'reconnect_scheduled')
      return
    }
    scheduleNext(poll, pollDelay, 'fallback_started')
  }

  async function connect() {
    if (stopped) return
    controller = new AbortController()
    counters.streamConnections += 1
    observe('stream_connect', { attempt: counters.streamConnections })
    try {
      await stream(taskId, {
        signal: controller.signal,
        onEvent: ({ data }) => {
          reconnectAttempt = 0
          acceptEvaluation(data, 'sse')
        },
      })
      if (!stopped) await recover(new Error('SSE connection closed before task completion'))
    } catch (error) {
      await recover(error)
    }
  }

  return {
    start() {
      if (!started) {
        started = true
        void connect()
      }
      return done
    },
    stop: finish,
    stats() {
      return { ...counters, stopped }
    },
  }
}
