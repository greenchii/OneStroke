insert into users (id, account, password_hash, name, phone, grade, school, level, following, followers, works, avatar_text, role)
values
    (1, '13800000000', '$2a$10$9Dfkm6FZP/ddPqYoK.uVUOgX5IfM8cuF4f8eg54nPfY1OVrCfJDUW', '小明同学', '13800000000', '三年级', '北京市示例小学', 'Lv.5 书法秀才', 28, 156, 47, '明', 'student'),
    (2, 'teacher01', '$2a$10$9Dfkm6FZP/ddPqYoK.uVUOgX5IfM8cuF4f8eg54nPfY1OVrCfJDUW', '王老师', null, null, '一笔一划书法教研室', 'Lv.8 翰墨名师', 0, 0, 0, '王', 'teacher'),
    (3, 'student02', '$2a$10$9Dfkm6FZP/ddPqYoK.uVUOgX5IfM8cuF4f8eg54nPfY1OVrCfJDUW', '李晨', null, '六年级', '北京市示例小学', 'Lv.4 墨香少年', 0, 0, 0, '晨', 'student');

insert into friend_requests (id, requester_id, recipient_id, message, status)
values (1, 3, 2, '王老师您好，我想向您请教书法。', 'pending');

insert into friendships (user_id, friend_user_id)
values (1, 3), (3, 1);

insert into conversations (id, type, direct_pair_key)
values (1, 'direct', '1:3');

insert into conversation_members (conversation_id, user_id, last_read_message_id)
values (1, 1, 2), (1, 3, 2);

insert into chat_messages (id, conversation_id, sender_id, client_message_id, type, content)
values
    (1, 1, 1, 'seed-message-1', 'text', '你好，最近练字怎么样？'),
    (2, 1, 3, 'seed-message-2', 'text', '进步很大，谢谢你的鼓励！');

insert into assignments (
    id, title, description, requirements, sample_title, sample_image, sample_description, due_at
)
values
    (1, '颜真卿多宝塔碑临摹', '完成 3 个字帖临摹并拍照提交。', '临摹颜真卿《多宝塔碑》中的 3 个字帖，要求笔法规范，结构匀称
使用毛笔书写，选用宣纸或练习纸均可，每字大小约 5cm x 5cm
拍照上传，保证光线充足、图片清晰、背景简洁', '王老师示范作品', 'https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=700&q=80', '注意起笔藏锋、行笔中锋、收笔回锋，保持气韵贯通。', '2026-07-21 20:00:00'),
    (2, '横竖基本笔画巩固', '提交一张横画和竖画组合练习。', '横画不少于 10 个，竖画不少于 10 个
每一笔保持起收清楚
提交前检查图片方向和清晰度', '基础笔画示范', 'https://images.unsplash.com/photo-1596495578065-6e0763fa1178?auto=format&fit=crop&w=700&q=80', '先慢后稳，重点观察线条粗细变化。', '2026-07-23 20:00:00');

insert into assignment_submissions (
    id, assignment_id, user_id, image, images, note, status, score, ai_level, annotations,
    teacher_name, teacher_avatar, teacher_comment, submitted_at, corrected_at
)
values
    (1, 1, 1, 'https://images.unsplash.com/photo-1596495578065-6e0763fa1178?auto=format&fit=crop&w=900&q=80', 'https://images.unsplash.com/photo-1596495578065-6e0763fa1178?auto=format&fit=crop&w=900&q=80', '请老师批改。', 'corrected', 90, 'A', '横画力度控制较好
竖画收笔还可以再干净
整体结构比较稳定', '王芳老师', 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?auto=format&fit=crop&w=100&q=80', '这次作业完成得很好，横画和竖画都有明显进步。竖画结尾的收笔动作需要再练习，可以参考示范视频继续巩固。', '2026-07-19 18:30:00', '2026-07-20 09:00:00');

insert into shop_categories (id, category_key, label, icon, sort_order)
values
    (1, 'brush', '毛笔', 'EditPen', 1),
    (2, 'paper', '纸张', 'Document', 2),
    (3, 'ink', '墨汁', 'Pouring', 3),
    (4, 'inkstone', '砚台', 'Collection', 4),
    (5, 'set', '套装', 'Star', 5);

insert into shop_products (id, name, category, price, image, featured, size, stock)
values
    (1, '狼毫中楷笔', 'brush', 28, 'https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=800&q=80', true, 'normal', 99),
    (2, '宣纸练习100张', 'paper', 45, 'https://images.unsplash.com/photo-1601987077677-5346c0c57d3f?auto=format&fit=crop&w=800&q=80', true, 'normal', 80),
    (3, '优质墨汁500ml', 'ink', 32, 'https://images.unsplash.com/photo-1579548122080-c35fd6820ecb?auto=format&fit=crop&w=800&q=80', true, 'normal', 120),
    (4, '初学者专属套装', 'set', 128, 'https://images.unsplash.com/photo-1589578228447-e1a4e481c6c8?auto=format&fit=crop&w=800&q=80', true, 'wide', 36),
    (5, '天然砚台学生款', 'inkstone', 68, 'https://images.unsplash.com/photo-1596495578065-6e0763fa1178?auto=format&fit=crop&w=800&q=80', true, 'wide', 42);

insert into courses (id, title, glyph, style, age, level, lessons, learned, color, teacher, students, rating, description)
values
    (1, '楷书·永字八法', '永', '楷书', '6-12岁', '入门级', 16, 3, 'purple', '王书洁老师', 2680, 4.9, '从笔画基础到整字书写，循序渐进掌握楷书入门。'),
    (2, '行书·清风帖练习', '清', '行书', '10-15岁', '初级', 10, 3, 'blue', '林述墨老师', 1540, 4.8, '学习行书连带、节奏与笔意流动。'),
    (3, '楷书·福字专题', '福', '楷书', '6-12岁', '入门级', 8, 8, 'pink', '王书洁老师', 980, 4.7, '节日主题练习，掌握结构稳定与收放。'),
    (4, '隶书·春联创作', '春', '隶书', '12岁以上', '进阶级', 12, 5, 'yellow', '陈碑意老师', 1268, 4.8, '从横势、蚕头燕尾到春联作品创作。'),
    (5, '行书·天下行书', '天', '行书', '10-15岁', '进阶级', 20, 6, 'purple', '林述墨老师', 2130, 4.9, '建立行书章法意识和节奏意识。'),
    (6, '楷书·古诗临摹', '诗', '楷书', '6-12岁', '中级', 15, 9, 'blue', '王书洁老师', 1880, 4.8, '以古诗为载体训练整篇书写。');

insert into course_lessons (id, course_id, title, duration, status, glyph, sort_order)
values
    (101, 1, '第1课 执笔姿势与基本站姿', 8, '已完成', '一', 1),
    (102, 1, '第2课 横折撇捺基本笔画', 12, '已完成', '二', 2),
    (103, 1, '第3课 偏旁部首一', 15, '学习中', '亮', 3),
    (104, 1, '第4课 结构与重心', 14, '未开始', '中', 4),
    (201, 2, '第1课 行书牵丝入门', 12, '学习中', '清', 1);

insert into course_reviews (course_id, name, star, content)
values
    (1, '墨香少年', 5, '老师讲得很细，孩子每天都愿意练二十分钟。'),
    (1, '书法小达人', 5, '永字八法的拆解很清晰，适合入门。'),
    (2, '清风同学', 5, '行书节奏讲得很直观。');

insert into practice_records (id, user_id, title, practice_date, course, image, summary, teacher_comment)
values
    (1, 1, '永字练习', '2024.1.15', '楷书 第3课', 'https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=900&q=80', '练习永字八法，横要有力度，收尾有回锋。', '笔画劲健，结构匀称，继续保持。'),
    (2, 1, '横竖撇捺', '昨天', '笔画练习', 'https://images.unsplash.com/photo-1596495578065-6e0763fa1178?auto=format&fit=crop&w=900&q=80', '基础笔画稳定性训练。', '横画更稳定了，竖画还可以更挺拔。'),
    (3, 1, '偏旁部首', '2天前', '结构练习', 'https://images.unsplash.com/photo-1589578228447-e1a4e481c6c8?auto=format&fit=crop&w=900&q=80', '左右结构重心训练。', '注意左右部件的间距。');

insert into practice_tips (content, sort_order)
values
    ('横画要有力度，起笔稍顿，行笔平稳。', 1),
    ('竖钩收笔要果断，钩尖不要拖泥带水。', 2),
    ('撇捺注意舒展，整体重心保持居中。', 3),
    ('四个方向的留白尽量均衡。', 4),
    ('练习时先慢后快，保证笔画完整。', 5);

insert into works (id, user_id, title, likes, image, deleted)
values
    (1, 1, '永字八法', 128, 'https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=800&q=80', false),
    (2, 1, '春夏秋冬', 89, 'https://images.unsplash.com/photo-1579548122080-c35fd6820ecb?auto=format&fit=crop&w=800&q=80', false),
    (3, 1, '颜真卿临摹', 76, 'https://images.unsplash.com/photo-1601987077677-5346c0c57d3f?auto=format&fit=crop&w=800&q=80', false);

insert into checkins (user_id, checkin_date, note)
values
    (1, current_date, '今日练习完成');
