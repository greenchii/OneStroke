create table if not exists assignments (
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

create table if not exists assignment_submissions (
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
