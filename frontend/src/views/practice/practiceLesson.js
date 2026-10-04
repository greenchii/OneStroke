export const FIRST_PRACTICE_LESSON = Object.freeze({
  id: 103,
  courseId: 1,
  title: '第3课 偏旁部首一',
  lessonLabel: '第3课',
  glyph: '亮',
  calligrapherLabel: '欧阳询楷书',
  targetStyleId: 'ouyang_xun_regular_calli_tongji_beta',
  modelCourseId: 'ouyang_xun_regular_100_beta',
  referenceImageUrl: '/references/ouyang_xun_regular_100_beta/亮.png',
})

export const FIRST_PRACTICE_ROUTE = `/practice/${FIRST_PRACTICE_LESSON.id}`

export function resolvePracticeLesson(lessons, lessonId) {
  const requestedId = Number(lessonId)
  const requestedLesson = lessons.find((item) => item.id === requestedId)

  if (requestedId === FIRST_PRACTICE_LESSON.id) {
    return { ...requestedLesson, ...FIRST_PRACTICE_LESSON }
  }

  return requestedLesson || null
}
