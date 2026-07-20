alter table users add column role varchar(16) not null default 'student' after avatar_text;

create table if not exists friend_requests (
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

create table if not exists friendships (
    user_id bigint not null,
    friend_user_id bigint not null,
    created_at timestamp not null default current_timestamp,
    primary key (user_id, friend_user_id),
    constraint fk_friendships_user foreign key (user_id) references users(id),
    constraint fk_friendships_friend foreign key (friend_user_id) references users(id)
);

create table if not exists notifications (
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

create table if not exists conversations (
    id bigint primary key auto_increment,
    type varchar(16) not null default 'direct',
    direct_pair_key varchar(64) not null,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint uk_conversations_direct_pair unique (direct_pair_key)
);

create table if not exists conversation_members (
    conversation_id bigint not null,
    user_id bigint not null,
    last_read_message_id bigint,
    joined_at timestamp not null default current_timestamp,
    primary key (conversation_id, user_id),
    constraint fk_conversation_members_conversation foreign key (conversation_id) references conversations(id),
    constraint fk_conversation_members_user foreign key (user_id) references users(id)
);

create table if not exists chat_messages (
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
