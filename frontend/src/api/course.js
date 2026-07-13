import { courses, lessons, reviews } from '../mock/courses'

export async function listCourses(filters = {}) {
  const keyword = (filters.keyword || '').trim()
  return courses.filter((course) => {
    const matchesKeyword = !keyword || course.title.includes(keyword) || course.teacher.includes(keyword)
    const matchesStyle = !filters.style || filters.style === '全部' || course.style === filters.style
    const matchesAge = !filters.age || filters.age === '适合年龄' || course.age === filters.age
    return matchesKeyword && matchesStyle && matchesAge
  })
}

export async function getCourseDetail(id) {
  const course = courses.find((item) => item.id === Number(id)) || courses[0]
  return {
    ...course,
    lessons: lessons.map((lesson) => ({ ...lesson, courseId: course.id })),
    reviews,
    benefits: ['专业示范讲解', '互动答疑', '课后练习建议'],
  }
}

export async function listLessons(courseId) {
  return lessons.map((lesson) => ({ ...lesson, courseId: Number(courseId) }))
}
