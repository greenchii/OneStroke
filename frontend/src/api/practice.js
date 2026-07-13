import { notebookPages, practiceTips } from '../mock/practice'

export async function listPracticeRecords() {
  return notebookPages
}

export async function getPracticeTips() {
  return practiceTips
}

export async function createPracticeRecord(payload) {
  return { id: Date.now(), ...payload }
}

export async function updatePracticeRecord(id, payload) {
  return { id, ...payload }
}
