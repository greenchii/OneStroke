alter table users add column if not exists email varchar(128) null after role;
alter table users add column if not exists notification_enabled boolean not null default true after email;
