export async function getTodayCheckin() {
  return { checked: true, days: 28 }
}

export async function checkin(payload = {}) {
  return { checked: true, days: 29, ...payload }
}

export async function getCheckinStats() {
  return { continuousDays: 28, totalDays: 48 }
}
