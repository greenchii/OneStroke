const palette = ['purple', 'blue', 'pink', 'yellow']

export function normalizeCalligraphyCourse(course, index = 0) {
  const firstChar = course.characters?.[0]?.target_char || course.first_char || '字'
  const referenceImageUrl = course.characters?.[0]?.reference_asset_url || (course.course_id ? `/references/${course.course_id}/${encodeURIComponent(firstChar)}.png` : '')
  return {
    id: course.course_id,
    courseId: course.course_id,
    title: course.display_name,
    glyph: firstChar,
    referenceImageUrl,
    style: inferStyle(course.display_name, course.style_id),
    age: '12岁以上',
    level: course.status || '课程包',
    lessons: course.supported_character_count || course.characters?.length || 0,
    learned: course.practiced_count || 0,
    color: palette[index % palette.length],
    teacher: course.source_dataset || '模型课程包',
    students: course.supported_character_count || 0,
    rating: 5,
    desc: `${course.display_name}，共 ${course.supported_character_count || course.characters?.length || 0} 个收录字。`,
    scoringLabel: course.scoring_label || '参考结构匹配度',
    sourceDataset: course.source_dataset,
    sourceLicense: course.source_license,
  }
}

export function normalizeCalligraphyCourseDetail(course, records = []) {
  const normalized = normalizeCalligraphyCourse(course)
  const recordMap = buildPracticeRecordMap(records, course.course_id)
  const characters = (course.characters || []).map((item, index) => {
    const record = recordMap.get(item.target_char)
    const referenceImageUrl = item.reference_asset_url || `/references/${course.course_id}/${encodeURIComponent(item.target_char)}.png`
    return {
      id: `${course.course_id}:${item.target_char}`,
      courseId: course.course_id,
      glyph: item.target_char,
      title: `${index + 1}. ${item.target_char}`,
      lessonLabel: `第 ${index + 1} 字`,
      calligrapherLabel: course.display_name,
      targetStyleId: course.style_id,
      modelCourseId: course.course_id,
      practiced: Boolean(record),
      recentScore: extractRecentScore(record),
      analysisStatus: record?.analysisStatus || '',
      referenceAssetUrl: item.reference_asset_url || '',
      referenceImageUrl,
    }
  })
  return {
    ...normalized,
    styleId: course.style_id,
    characters,
    lessons: characters.length,
    learned: characters.filter((item) => item.practiced).length,
    referenceImageUrl: characters[0]?.referenceImageUrl || normalized.referenceImageUrl,
  }
}

export function buildPracticeRecordMap(records = [], courseId) {
  const map = new Map()
  records
    .filter((record) => record.courseId === courseId)
    .forEach((record) => {
      const key = record.targetChar
      if (!key || map.has(key)) return
      map.set(key, record)
    })
  return map
}

export function courseCharacterRoute(courseId, targetChar) {
  return {
    name: 'course-practice',
    params: { courseId, targetChar },
  }
}

function extractRecentScore(record) {
  const score = record?.score ?? record?.recentScore ?? record?.structureScore
  return Number.isFinite(Number(score)) ? Math.round(Number(score)) : null
}

function inferStyle(displayName = '', styleId = '') {
  const text = `${displayName} ${styleId}`
  if (text.includes('行')) return '行书'
  if (text.includes('隶')) return '隶书'
  if (text.includes('草')) return '草书'
  if (text.includes('篆')) return '篆书'
  return '楷书'
}
