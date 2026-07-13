import { currentUser } from '../mock/user'

export async function login(payload) {
  return {
    token: `mock-token-${payload.account || 'guest'}`,
    user: currentUser,
  }
}

export async function register(payload) {
  return {
    token: `mock-token-${payload.account || 'new-user'}`,
    user: { ...currentUser, name: payload.name || currentUser.name },
  }
}

export async function getMe() {
  return currentUser
}
