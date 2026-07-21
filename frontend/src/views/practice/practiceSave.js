export function savePracticeSession({ recordId, payload, create, update }) {
  return recordId
    ? update(recordId, payload)
    : create(payload)
}
