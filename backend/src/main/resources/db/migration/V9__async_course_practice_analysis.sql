alter table practice_records
    add column course_id varchar(128) null after reference_id,
    add column analysis_status varchar(16) null after course_id,
    add column analysis_completed_at timestamp null after analysis_status;

alter table practice_evaluations
    add column idempotency_key varchar(128) null after task_id,
    add column course_id varchar(128) null after practice_id,
    add column model_task_id varchar(64) null after reference_id,
    add column raw_result_json longtext null after result_json,
    add column asset_urls_json longtext null after raw_result_json,
    add column attempt_count int not null default 0 after latency_ms,
    add column max_attempts int not null default 3 after attempt_count,
    add column next_attempt_at timestamp null after max_attempts,
    add column started_at timestamp null after next_attempt_at,
    add column completed_at timestamp null after started_at;

update practice_evaluations
set course_id = case target_style_id
    when 'ouyang_xun_regular_calli_tongji_beta' then 'ouyang_xun_regular_100_beta'
    when 'wang_xizhi_running_calli_tongji_beta' then 'wang_xizhi_running_100_beta'
    else 'legacy_unknown'
end,
asset_urls_json = '{}',
status = case when status = 'queued' then 'pending' else status end;

update practice_records record
set course_id = (
        select evaluation.course_id
        from practice_evaluations evaluation
        where evaluation.practice_id = record.id and evaluation.user_id = record.user_id
        order by evaluation.id desc
        limit 1
    ),
    analysis_status = (
        select evaluation.status
        from practice_evaluations evaluation
        where evaluation.practice_id = record.id and evaluation.user_id = record.user_id
        order by evaluation.id desc
        limit 1
    )
where exists (
    select 1 from practice_evaluations evaluation
    where evaluation.practice_id = record.id and evaluation.user_id = record.user_id
);

alter table practice_evaluations
    modify column course_id varchar(128) not null,
    modify column target_style_id varchar(128) null,
    modify column status varchar(16) not null default 'pending',
    modify column reference_id varchar(255) null,
    modify column canvas_width int null,
    modify column canvas_height int null,
    modify column model_version varchar(64) null,
    modify column capabilities_json longtext not null,
    modify column asset_urls_json longtext not null,
    add constraint uk_practice_evaluations_idempotency unique (idempotency_key),
    add index idx_practice_evaluations_due (status, next_attempt_at);
