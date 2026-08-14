import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

function viewSource(relativePath) {
  return readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8')
}

describe('empty content page integration', () => {
  it('gives the works page loading, empty, and error states', () => {
    const source = viewSource('./work/WorksView.vue')

    expect(source).toContain("import ContentState from '../../components/ContentState.vue'")
    expect(source).toContain('const loading = ref(true)')
    expect(source).toContain("const error = ref('')")
    expect(source).toContain('上传第一幅作品')
    expect(source).toContain('@action="dialogVisible = true"')
    expect(source).toContain('@action="loadWorks"')
  })

  it('gives the notebook page loading, empty, and error states without fake records', () => {
    const source = viewSource('./notebook/NotebookView.vue')

    expect(source).toContain("import ContentState from '../../components/ContentState.vue'")
    expect(source).toContain('const loading = ref(true)')
    expect(source).toContain("const error = ref('')")
    expect(source).toContain('开始第一次练习')
    expect(source).toContain("import { FIRST_PRACTICE_ROUTE } from '../practice/practiceLesson'")
    expect(source).toContain('@action="router.push(FIRST_PRACTICE_ROUTE)"')
    expect(source).toContain('@action="loadPages"')
    expect(source).not.toContain('山水田园')
  })
})
