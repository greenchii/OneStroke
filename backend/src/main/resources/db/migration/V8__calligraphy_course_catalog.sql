create table if not exists calligraphy_course (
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

create table if not exists course_character (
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
