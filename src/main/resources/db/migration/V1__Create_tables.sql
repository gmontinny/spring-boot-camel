CREATE TABLE product (
    id BIGINT PRIMARY KEY,
    title VARCHAR(255),
    price DOUBLE PRECISION,
    description TEXT,
    category VARCHAR(255),
    image VARCHAR(255)
);

CREATE TABLE cart (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,
    date VARCHAR(255)
);

CREATE TABLE cart_products (
    cart_id BIGINT NOT NULL,
    product_id BIGINT,
    quantity INTEGER,
    FOREIGN KEY (cart_id) REFERENCES cart(id)
);

CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    email VARCHAR(255),
    username VARCHAR(255),
    password VARCHAR(255),
    firstname VARCHAR(255),
    lastname VARCHAR(255),
    city VARCHAR(255),
    street VARCHAR(255),
    number INTEGER,
    zipcode VARCHAR(255),
    lat VARCHAR(255),
    long_val VARCHAR(255),
    phone VARCHAR(255)
);
