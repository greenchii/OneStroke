set @schema_name = database();

set @sql = (
    select if(count(*) = 0,
        'alter table practice_records add column target_char varchar(16)',
        'select 1')
    from information_schema.columns
    where table_schema = @schema_name and table_name = 'practice_records' and column_name = 'target_char'
);
prepare stmt from @sql;
execute stmt;
deallocate prepare stmt;

set @sql = (
    select if(count(*) = 0,
        'alter table practice_records add column target_style_id varchar(64)',
        'select 1')
    from information_schema.columns
    where table_schema = @schema_name and table_name = 'practice_records' and column_name = 'target_style_id'
);
prepare stmt from @sql;
execute stmt;
deallocate prepare stmt;

set @sql = (
    select if(count(*) = 0,
        'alter table practice_records add column reference_id varchar(64)',
        'select 1')
    from information_schema.columns
    where table_schema = @schema_name and table_name = 'practice_records' and column_name = 'reference_id'
);
prepare stmt from @sql;
execute stmt;
deallocate prepare stmt;

set @sql = (
    select if(count(*) = 0,
        'alter table practice_records add column canvas_width int',
        'select 1')
    from information_schema.columns
    where table_schema = @schema_name and table_name = 'practice_records' and column_name = 'canvas_width'
);
prepare stmt from @sql;
execute stmt;
deallocate prepare stmt;

set @sql = (
    select if(count(*) = 0,
        'alter table practice_records add column canvas_height int',
        'select 1')
    from information_schema.columns
    where table_schema = @schema_name and table_name = 'practice_records' and column_name = 'canvas_height'
);
prepare stmt from @sql;
execute stmt;
deallocate prepare stmt;

set @sql = (
    select if(count(*) = 0,
        'alter table practice_records add column strokes_json longtext',
        'select 1')
    from information_schema.columns
    where table_schema = @schema_name and table_name = 'practice_records' and column_name = 'strokes_json'
);
prepare stmt from @sql;
execute stmt;
deallocate prepare stmt;
