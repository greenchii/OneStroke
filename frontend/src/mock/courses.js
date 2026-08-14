export const categories = ['全部', '楷书', '行书', '隶书', '草书', '篆书']

export const courses = [
  { id: 1, title: '楷书·永字八法', glyph: '永', style: '楷书', age: '6-12岁', level: '入门级', lessons: 16, learned: 3, color: 'purple', teacher: '王书洁老师', students: 2680, rating: 4.9, desc: '从笔画基础到整字书写，循序渐进掌握楷书入门。' },
  { id: 2, title: '行书·清风帖练习', glyph: '清', style: '行书', age: '10-15岁', level: '初级', lessons: 10, learned: 3, color: 'blue', teacher: '林翰墨老师', students: 1540, rating: 4.8, desc: '学习行书连带、节奏与笔意流动。' },
  { id: 3, title: '楷书·福字专题', glyph: '福', style: '楷书', age: '6-12岁', level: '入门级', lessons: 8, learned: 8, color: 'pink', teacher: '王书洁老师', students: 980, rating: 4.7, desc: '节日主题练习，掌握结构稳定与收放。' },
  { id: 4, title: '隶书·春联创作', glyph: '春', style: '隶书', age: '12岁以上', level: '进阶级', lessons: 12, learned: 5, color: 'yellow', teacher: '陈碑意老师', students: 1268, rating: 4.8, desc: '从横势、蚕头燕尾到春联作品创作。' },
  { id: 5, title: '行书·天下行书', glyph: '天', style: '行书', age: '10-15岁', level: '进阶级', lessons: 20, learned: 6, color: 'purple', teacher: '林翰墨老师', students: 2130, rating: 4.9, desc: '建立行书章法意识和节奏意识。' },
  { id: 6, title: '楷书·古诗临摹', glyph: '诗', style: '楷书', age: '6-12岁', level: '中级', lessons: 15, learned: 9, color: 'blue', teacher: '王书洁老师', students: 1880, rating: 4.8, desc: '以古诗为载体训练整篇书写。' },
  { id: 7, title: '草书·山水意境', glyph: '山', style: '草书', age: '12岁以上', level: '高级', lessons: 18, learned: 2, color: 'pink', teacher: '张草堂老师', students: 760, rating: 4.6, desc: '体验草书线条变化和章法留白。' },
  { id: 8, title: '隶书·道德经节选', glyph: '道', style: '隶书', age: '12岁以上', level: '中级', lessons: 14, learned: 0, color: 'yellow', teacher: '陈碑意老师', students: 1320, rating: 4.7, desc: '适合用经典文本训练隶书稳定性。' },
  { id: 9, title: '楷书·竹影清风', glyph: '竹', style: '楷书', age: '6-12岁', level: '入门级', lessons: 12, learned: 9, color: 'purple', teacher: '王书洁老师', students: 1180, rating: 4.8, desc: '练习横竖撇捺与结构疏密。' },
  { id: 10, title: '篆书·菊韵精选', glyph: '菊', style: '篆书', age: '12岁以上', level: '中级', lessons: 10, learned: 0, color: 'yellow', teacher: '秦篆老师', students: 690, rating: 4.6, desc: '了解篆书线条、对称和装饰性。' },
]

export const lessons = [
  { id: 101, courseId: 1, title: '第1课 执笔姿势与基本站姿', duration: 8, status: '已完成', glyph: '一' },
  { id: 102, courseId: 1, title: '第2课 横折撇捺基本笔画', duration: 12, status: '已完成', glyph: '人' },
  { id: 103, courseId: 1, title: '第3课 偏旁部首一', duration: 15, status: '学习中', glyph: '亮', targetStyleId: 'ouyang_xun_regular_calli_tongji_beta', modelCourseId: 'ouyang_xun_regular_100_beta' },
  { id: 104, courseId: 1, title: '第4课 结构与重心', duration: 14, status: '未开始', glyph: '中' },
]

export const reviews = [
  { name: '墨香少年', star: 5, content: '老师讲得很细，孩子每天都愿意练二十分钟。' },
  { name: '书法小达人', star: 5, content: '永字八法的拆解很清楚，适合入门。' },
]
