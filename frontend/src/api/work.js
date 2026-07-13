import { works } from '../mock/works'

export async function listWorks() {
  return works
}

export async function uploadWork(payload) {
  return { id: Date.now(), likes: 0, ...payload }
}

export async function deleteWork(id) {
  return { success: true, id }
}
