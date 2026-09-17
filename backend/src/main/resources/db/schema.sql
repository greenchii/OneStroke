drop table if exists chat_messages;
drop table if exists conversation_members;
drop table if exists conversations;
drop table if exists notifications;
drop table if exists friendships;
drop table if exists friend_requests;
drop table if exists shop_cart_items;
drop table if exists shop_products;
drop table if exists shop_categories;
drop table if exists assignment_submissions;
drop table if exists assignments;
drop table if exists checkins;
drop table if exists works;
drop table if exists practice_evaluations;
drop table if exists practice_tips;
drop table if exists practice_records;
drop table if exists course_character;
drop table if exists calligraphy_course;
drop table if exists course_reviews;
drop table if exists course_lessons;
drop table if exists courses;
drop table if exists users;

create table users (
    id bigint primary key auto_increment,
    account varchar(64) not null unique,
    password_hash varchar(255) not null,
    name varchar(64) not null,
    phone varchar(32),
    grade varchar(32),
    school varchar(128),
    level varchar(64),
    following int not null default 0,
    followers int not null default 0,
    works int not null default 0,
    avatar_text varchar(8),
    role varchar(16) not null default 'student',
    email varchar(128),
    notification_enabled boolean not null default true,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp
);

create table friend_requests (
    id bigint primary key auto_increment,
    requester_id bigint not null,
    recipient_id bigint not null,
    message varchar(255),
    status varchar(16) not null default 'pending',
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    index idx_friend_requests_recipient_status (recipient_id, status),
    index idx_friend_requests_requester_status (requester_id, status),
    constraint fk_friend_requests_requester foreign key (requester_id) references users(id),
    constraint fk_friend_requests_recipient foreign key (recipient_id) references users(id)
);

create table friendships (
    user_id bigint not null,
    friend_user_id bigint not null,
    created_at timestamp not null default current_timestamp,
    primary key (user_id, friend_user_id),
    constraint fk_friendships_user foreign key (user_id) references users(id),
    constraint fk_friendships_friend foreign key (friend_user_id) references users(id)
);

create table notifications (
    id bigint primary key auto_increment,
    user_id bigint not null,
    actor_user_id bigint,
    type varchar(16) not null,
    title varchar(255) not null,
    read_flag boolean not null default false,
    target_type varchar(32),
    target_id bigint,
    created_at timestamp not null default current_timestamp,
    index idx_notifications_user_type_created (user_id, type, created_at),
    constraint fk_notifications_user foreign key (user_id) references users(id),
    constraint fk_notifications_actor foreign key (actor_user_id) references users(id)
);

create table conversations (
    id bigint primary key auto_increment,
    type varchar(16) not null default 'direct',
    direct_pair_key varchar(64) not null,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint uk_conversations_direct_pair unique (direct_pair_key)
);

create table conversation_members (
    conversation_id bigint not null,
    user_id bigint not null,
    last_read_message_id bigint,
    joined_at timestamp not null default current_timestamp,
    primary key (conversation_id, user_id),
    constraint fk_conversation_members_conversation foreign key (conversation_id) references conversations(id),
    constraint fk_conversation_members_user foreign key (user_id) references users(id)
);

create table chat_messages (
    id bigint primary key auto_increment,
    conversation_id bigint not null,
    sender_id bigint not null,
    client_message_id varchar(64),
    type varchar(16) not null,
    content varchar(2000),
    image varchar(1024),
    sent_at timestamp not null default current_timestamp,
    constraint uk_chat_messages_sender_client unique (sender_id, client_message_id),
    index idx_chat_messages_conversation_id (conversation_id, id),
    constraint fk_chat_messages_conversation foreign key (conversation_id) references conversations(id),
    constraint fk_chat_messages_sender foreign key (sender_id) references users(id)
);

create table assignments (
    id bigint primary key auto_increment,
    title varchar(128) not null,
    description varchar(512),
    requirements varchar(2000),
    sample_title varchar(128),
    sample_image varchar(1024),
    sample_description varchar(512),
    due_at timestamp,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp
);

create table assignment_submissions (
    id bigint primary key auto_increment,
    assignment_id bigint not null,
    user_id bigint not null,
    image varchar(1024) not null,
    images varchar(3000),
    note varchar(512),
    status varchar(16) not null default 'submitted',
    score int,
    ai_level varchar(32),
    annotations varchar(2000),
    teacher_name varchar(64),
    teacher_avatar varchar(1024),
    teacher_comment varchar(2000),
    submitted_at timestamp not null default current_timestamp,
    corrected_at timestamp,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint uk_assignment_submissions_assignment_user unique (assignment_id, user_id),
    index idx_assignment_submissions_user_status (user_id, status),
    constraint fk_assignment_submissions_assignment foreign key (assignment_id) references assignments(id),
    constraint fk_assignment_submissions_user foreign key (user_id) references users(id)
);

create table shop_categories (
    id bigint primary key auto_increment,
    category_key varchar(32) not null unique,
    label varchar(64) not null,
    icon varchar(64),
    sort_order int not null default 0,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp
);

create table shop_products (
    id bigint primary key auto_increment,
    name varchar(128) not null,
    category varchar(32) not null,
    price int not null,
    image varchar(1024),
    featured boolean not null default false,
    size varchar(32),
    stock int not null default 0,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp
);

create table shop_cart_items (
    id bigint primary key auto_increment,
    user_id bigint not null,
    product_id bigint not null,
    quantity int not null,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint uk_shop_cart_user_product unique (user_id, product_id),
    constraint fk_shop_cart_user foreign key (user_id) references users(id),
    constraint fk_shop_cart_product foreign key (product_id) references shop_products(id)
);

create table courses (
    id bigint primary key auto_increment,
    title varchar(128) not null,
    glyph varchar(16),
    style varchar(32),
    age varchar(32),
    level varchar(32),
    lessons int not null default 0,
    learned int not null default 0,
    color varchar(32),
    teacher varchar(64),
    students int not null default 0,
    rating decimal(2, 1) not null default 0.0,
    description varchar(512),
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp
);

create table course_lessons (
    id bigint primary key auto_increment,
    course_id bigint not null,
    title varchar(128) not null,
    duration int not null default 0,
    status varchar(32),
    glyph varchar(16),
    sort_order int not null default 0,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint fk_course_lessons_course foreign key (course_id) references courses(id)
);

create table course_reviews (
    id bigint primary key auto_increment,
    course_id bigint not null,
    name varchar(64) not null,
    star int not null,
    content varchar(512) not null,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint fk_course_reviews_course foreign key (course_id) references courses(id)
);

create table calligraphy_course (
    course_id varchar(128) primary key,
    display_name varchar(255) not null,
    style_id varchar(128) not null,
    source_dataset varchar(128),
    source_license varchar(64),
    course_status varchar(64),
    enabled boolean not null default false,
    scoring_label varchar(64) not null,
    schema_version int not null,
    supported_character_count int not null,
    cache_available boolean not null default false,
    catalog_synced_at timestamp not null,
    index idx_calligraphy_course_enabled (enabled)
);

create table course_character (
    course_id varchar(128) not null,
    target_char varchar(16) not null,
    reference_id varchar(255) not null,
    display_order int not null,
    enabled boolean not null default true,
    reference_asset_url varchar(1024),
    constraint uk_course_character_course_target unique (course_id, target_char),
    index idx_course_character_course_order (course_id, display_order),
    constraint fk_course_character_course foreign key (course_id) references calligraphy_course(course_id)
);

create table practice_records (
    id bigint primary key auto_increment,
    user_id bigint not null,
    title varchar(128) not null,
    practice_date varchar(32),
    course varchar(128),
    image varchar(512),
    summary varchar(512),
    teacher_comment varchar(512),
    target_char varchar(16),
    target_style_id varchar(64),
    reference_id varchar(64),
    course_id varchar(128),
    analysis_status varchar(16),
    analysis_completed_at timestamp,
    canvas_width int,
    canvas_height int,
    strokes_json longtext,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint fk_practice_records_user foreign key (user_id) references users(id)
);

create table practice_evaluations (
    id bigint primary key auto_increment,
    task_id varchar(64) not null unique,
    idempotency_key varchar(128) unique,
    user_id bigint not null,
    practice_id bigint not null,
    course_id varchar(128) not null,
    status varchar(16) not null default 'pending',
    target_char varchar(16) not null,
    target_style_id varchar(128),
    reference_id varchar(255),
    model_task_id varchar(64),
    canvas_width int,
    canvas_height int,
    image_url varchar(1024) not null,
    strokes_json longtext,
    schema_version int not null default 1,
    model_version varchar(64),
    capabilities_json longtext not null,
    result_json longtext not null,
    raw_result_json longtext,
    asset_urls_json longtext not null,
    error_code varchar(32),
    error_message varchar(512),
    latency_ms int not null default 0,
    attempt_count int not null default 0,
    max_attempts int not null default 3,
    next_attempt_at timestamp,
    started_at timestamp,
    completed_at timestamp,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    index idx_practice_evaluations_user_task (user_id, task_id),
    index idx_practice_evaluations_practice (practice_id),
    index idx_practice_evaluations_due (status, next_attempt_at),
    constraint fk_practice_evaluations_user foreign key (user_id) references users(id),
    constraint fk_practice_evaluations_practice foreign key (practice_id) references practice_records(id)
);

create table practice_tips (
    id bigint primary key auto_increment,
    content varchar(512) not null,
    sort_order int not null default 0,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp
);

create table works (
    id bigint primary key auto_increment,
    user_id bigint not null,
    title varchar(128) not null,
    likes int not null default 0,
    image varchar(512),
    deleted boolean not null default false,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint fk_works_user foreign key (user_id) references users(id)
);

create table checkins (
    id bigint primary key auto_increment,
    user_id bigint not null,
    checkin_date date not null,
    note varchar(255),
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint uk_checkins_user_date unique (user_id, checkin_date),
    constraint fk_checkins_user foreign key (user_id) references users(id)
);
