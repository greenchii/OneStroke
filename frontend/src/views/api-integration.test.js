import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

const migratedViews = {
  'HomeView.vue': ['../api/statistics', '../api/course'],
  'course/CourseListView.vue': ['../../api/course'],
  'course/CourseFilterView.vue': ['../../api/course'],
  'course/CourseDetailView.vue': ['../../api/course'],
  'course/CourseReviewsView.vue': ['../../api/course'],
  'course/VideoLessonView.vue': ['../../api/course'],
  'practice/PracticeView.vue': ['../../api/course', '../../api/practice'],
  'notebook/NotebookView.vue': ['../../api/practice'],
  'work/WorksView.vue': ['../../api/work'],
  'profile/ProfileView.vue': ['../../api/auth', '../../api/course', '../../api/work'],
  'profile/MessagesView.vue': ['../../api/notification', '../../api/friend', '../../services/realtime'],
  'profile/ChatView.vue': ['../../api/chat', '../../api/file', '../../services/realtime'],
}

const blockedMockImports = [
  'mock/courses',
  'mock/home',
  'mock/practice',
  'mock/works',
  'mock/user',
]

describe('backend-supported views', () => {
  for (const [relativePath, apiImports] of Object.entries(migratedViews)) {
    it(`${relativePath} reads backend-supported data through the API layer`, () => {
      const url = new URL(relativePath, import.meta.url)
      const source = readFileSync(fileURLToPath(url), 'utf8')

      for (const blockedImport of blockedMockImports) {
        expect(source).not.toContain(blockedImport)
      }
      for (const apiImport of apiImports) {
        expect(source).toContain(apiImport)
      }
    })
  }
})
