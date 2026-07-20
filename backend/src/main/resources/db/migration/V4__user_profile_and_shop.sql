alter table users add column email varchar(128) null after role;
alter table users add column notification_enabled boolean not null default true after email;

create table if not exists shop_categories (
    id bigint primary key auto_increment,
    category_key varchar(32) not null unique,
    label varchar(64) not null,
    icon varchar(64),
    sort_order int not null default 0,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp
);

create table if not exists shop_products (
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

create table if not exists shop_cart_items (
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

insert into shop_categories (id, category_key, label, icon, sort_order)
values
    (1, 'brush', '毛笔', 'EditPen', 1),
    (2, 'paper', '纸张', 'Document', 2),
    (3, 'ink', '墨汁', 'Pouring', 3),
    (4, 'inkstone', '砚台', 'Collection', 4),
    (5, 'set', '套装', 'Star', 5)
on duplicate key update label = values(label), icon = values(icon), sort_order = values(sort_order);

insert into shop_products (id, name, category, price, image, featured, size, stock)
values
    (1, '狼毫中楷笔', 'brush', 28, 'https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=800&q=80', true, 'normal', 99),
    (2, '宣纸练习100张', 'paper', 45, 'https://images.unsplash.com/photo-1601987077677-5346c0c57d3f?auto=format&fit=crop&w=800&q=80', true, 'normal', 80),
    (3, '优质墨汁500ml', 'ink', 32, 'https://images.unsplash.com/photo-1579548122080-c35fd6820ecb?auto=format&fit=crop&w=800&q=80', true, 'normal', 120),
    (4, '初学者专属套装', 'set', 128, 'https://images.unsplash.com/photo-1589578228447-e1a4e481c6c8?auto=format&fit=crop&w=800&q=80', true, 'wide', 36),
    (5, '天然砚台学生款', 'inkstone', 68, 'https://images.unsplash.com/photo-1596495578065-6e0763fa1178?auto=format&fit=crop&w=800&q=80', true, 'wide', 42)
on duplicate key update name = values(name), category = values(category), price = values(price), image = values(image), featured = values(featured), size = values(size), stock = values(stock);
