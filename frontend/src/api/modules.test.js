import { beforeEach, describe, expect, it } from 'vitest'
import http from './http'
import { getMe, login, register } from './auth'
import { checkin, getCheckinStats, getTodayCheckin } from './checkin'
import { getCourseDetail, listCourses, listLessons } from './course'
import {
  createPracticeRecord,
  deletePracticeRecord,
  getPracticeTips,
  listPracticeRecords,
  uploadPracticeImage,
  updatePracticeRecord,
} from './practice'
import { getOverview, getRecentRecords } from './statistics'
import { deleteWork, listWorks, uploadWork } from './work'

let capturedConfig

function responseFor(config) {
  capturedConfig = config
  return Promise.resolve({
    data: { code: 0, message: 'ok', data: { ok: true } },
    status: 200,
    statusText: 'OK',
    headers: {},
    config,
    request: {},
  })
}

function requestBody() {
  return typeof capturedConfig.data === 'string'
    ? JSON.parse(capturedConfig.data)
    : capturedConfig.data
}

beforeEach(() => {
  capturedConfig = undefined
  http.defaults.adapter = responseFor
  globalThis.localStorage = {
    getItem: () => null,
    removeItem: () => {},
  }
})

describe('auth API routes', () => {
  it('maps login, register, and current user requests', async () => {
    await login({ account: 'demo', password: 'secret' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/auth/login' })
    expect(requestBody()).toEqual({ account: 'demo', password: 'secret' })

    await register({ account: 'new', password: 'secret', name: '新用户' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/auth/register' })
    expect(requestBody()).toEqual({ account: 'new', password: 'secret', name: '新用户' })

    await getMe()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/auth/me' })
  })
})

describe('course API routes', () => {
  it('maps filters, detail, and lesson requests', async () => {
    await listCourses({ keyword: '永', style: '全部', age: '6-12岁' })
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/courses' })
    expect(capturedConfig.params).toEqual({ keyword: '永', age: '6-12岁' })

    await getCourseDetail(3)
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/courses/3' })

    await listLessons(3)
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/courses/3/lessons' })
  })
})

describe('practice API routes', () => {
  it('maps record and tip requests', async () => {
    await listPracticeRecords()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/practice/records' })

    await createPracticeRecord({ title: '永字练习' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/practice/records' })
    expect(requestBody()).toEqual({ title: '永字练习' })

    await updatePracticeRecord(9, { title: '更新练习' })
    expect(capturedConfig).toMatchObject({ method: 'put', url: '/practice/records/9' })
    expect(requestBody()).toEqual({ title: '更新练习' })

    await deletePracticeRecord(9)
    expect(capturedConfig).toMatchObject({ method: 'delete', url: '/practice/records/9' })

    await getPracticeTips()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/practice/tips' })
  })

  it('uploads a practice canvas image as multipart form data', async () => {
    const image = new File(['practice-image'], 'practice.png', { type: 'image/png' })

    await uploadPracticeImage(image)

    expect(capturedConfig).toMatchObject({
      method: 'post',
      url: '/files',
      params: { scene: 'practice' },
    })
    expect(capturedConfig.data).toBeInstanceOf(FormData)
    expect(capturedConfig.data.get('file')).toBe(image)
  })
})

describe('work, check-in, and statistics API routes', () => {
  it('maps work requests', async () => {
    await listWorks()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/works' })

    await uploadWork({ title: '作品', image: 'image.jpg' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/works' })
    expect(requestBody()).toEqual({ title: '作品', image: 'image.jpg' })

    await deleteWork(5)
    expect(capturedConfig).toMatchObject({ method: 'delete', url: '/works/5' })
  })

  it('maps check-in requests', async () => {
    await getTodayCheckin()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/checkin/today' })

    await checkin({ note: '完成练习' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/checkin' })
    expect(requestBody()).toEqual({ note: '完成练习' })

    await getCheckinStats()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/checkin/stats' })
  })

  it('maps overview and recent record requests', async () => {
    await getOverview()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/statistics/overview' })

    await getRecentRecords()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/practice/records' })
  })
})
