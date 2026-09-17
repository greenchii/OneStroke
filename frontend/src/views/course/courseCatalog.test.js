import { describe, expect, it } from 'vitest'
import {
  courseCharacterRoute,
  normalizeCalligraphyCourse,
  normalizeCalligraphyCourseDetail,
} from './courseCatalog'

describe('calligraphy course catalog helpers', () => {
  it('normalizes backend course packages for the list page', () => {
    expect(normalizeCalligraphyCourse({
      course_id: 'ouyang_xun_regular_100_beta',
      display_name: '欧阳询楷书·100字练习包（Beta）',
      style_id: 'ouyang_xun_regular_calli_tongji_beta',
      source_dataset: 'Calli-Tongji Beta',
      source_license: 'CC-BY-NC-4.0',
      status: 'beta_reference_pack',
      scoring_label: '参考结构匹配度',
      supported_character_count: 100,
    })).toMatchObject({
      id: 'ouyang_xun_regular_100_beta',
      title: '欧阳询楷书·100字练习包（Beta）',
      style: '楷书',
      lessons: 100,
      scoringLabel: '参考结构匹配度',
    })
  })

  it('joins the 100-character catalog with practice history', () => {
    const detail = normalizeCalligraphyCourseDetail({
      course_id: 'ouyang_xun_regular_100_beta',
      display_name: '欧阳询楷书·100字练习包（Beta）',
      style_id: 'ouyang_xun_regular_calli_tongji_beta',
      supported_character_count: 100,
      characters: [
        { target_char: '永', display_order: 1 },
        { target_char: '中', display_order: 2 },
      ],
    }, [
      { courseId: 'ouyang_xun_regular_100_beta', targetChar: '永', recentScore: 86, analysisStatus: 'succeeded' },
      { courseId: 'other_course', targetChar: '中', recentScore: 95 },
    ])

    expect(detail.learned).toBe(1)
    expect(detail.characters[0]).toMatchObject({
      courseId: 'ouyang_xun_regular_100_beta',
      glyph: '永',
      practiced: true,
      recentScore: 86,
      modelCourseId: 'ouyang_xun_regular_100_beta',
    })
    expect(detail.characters[1]).toMatchObject({
      glyph: '中',
      practiced: false,
      recentScore: null,
    })
  })

  it('builds a practice route with course id and target char', () => {
    expect(courseCharacterRoute('ouyang_xun_regular_100_beta', '永')).toEqual({
      name: 'course-practice',
      params: {
        courseId: 'ouyang_xun_regular_100_beta',
        targetChar: '永',
      },
    })
  })
})
