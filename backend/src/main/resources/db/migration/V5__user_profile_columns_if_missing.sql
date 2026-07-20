set @schema_name = database();

set @email_sql = (
    select if(
        exists (
            select 1
            from information_schema.columns
            where table_schema = @schema_name
              and table_name = 'users'
              and column_name = 'email'
        ),
        'select 1',
        'alter table users add column email varchar(128) null after role'
    )
);
prepare email_stmt from @email_sql;
execute email_stmt;
deallocate prepare email_stmt;

set @notification_sql = (
    select if(
        exists (
            select 1
            from information_schema.columns
            where table_schema = @schema_name
              and table_name = 'users'
              and column_name = 'notification_enabled'
        ),
        'select 1',
        'alter table users add column notification_enabled boolean not null default true after email'
    )
);
prepare notification_stmt from @notification_sql;
execute notification_stmt;
deallocate prepare notification_stmt;
