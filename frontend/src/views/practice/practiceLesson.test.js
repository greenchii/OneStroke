import { describe, expect, it } from 'vitest'
import {
  FIRST_PRACTICE_LESSON,
  FIRST_PRACTICE_ROUTE,
  resolvePracticeLesson,
} from './practiceLesson'

describe('first supported practice lesson', () => {
  it('routes the notebook entry to the supported Ouyang Xun Liang lesson', () => {
    expect(FIRST_PRACTICE_ROUTE).toBe('/practice/103')
    expect(FIRST_PRACTICE_LESSON).toMatchObject({
      id: 103,
      glyph: '亮',
      calligrapherLabel: '欧阳询楷书',
      targetStyleId: 'ouyang_xun_regular_calli_tongji_beta',
      modelCourseId: 'ouyang_xun_regular_100_beta',
    })
  })

  it('overrides stale server data that still labels lesson 103 as Yong or Yan Zhenqing', () => {
    expect(resolvePracticeLesson([
      {
        id: 103,
        glyph: '永',
        calligrapherLabel: '颜真卿楷书',
        targetStyleId: 'yan_zhenqing_kaishu',
      },
    ], 103)).toMatchObject(FIRST_PRACTICE_LESSON)
  })

  it('does not silently fall back to the first unrelated lesson', () => {
    expect(resolvePracticeLesson([{ id: 101, glyph: '一' }], 999)).toBeNull()
  })
})
