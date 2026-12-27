CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    login_id VARCHAR(50) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_users_login_id UNIQUE (login_id)
);

CREATE TABLE trains (
    train_number VARCHAR(10) PRIMARY KEY,
    train_name VARCHAR(150) NOT NULL,
    source_code VARCHAR(10) NOT NULL,
    source_name VARCHAR(150) NOT NULL,
    destination_code VARCHAR(10) NOT NULL,
    destination_name VARCHAR(150) NOT NULL,
    running_days VARCHAR(7) NOT NULL
);

CREATE TABLE train_stops (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    train_number VARCHAR(10) NOT NULL,
    sequence INT NOT NULL,
    station_code VARCHAR(10) NOT NULL,
    station_name VARCHAR(150) NOT NULL,
    arrival_time TIME NULL,
    departure_time TIME NULL,
    journey_day INT NOT NULL,
    CONSTRAINT fk_train_stops_train FOREIGN KEY (train_number) REFERENCES trains (train_number),
    CONSTRAINT uk_train_stops_train_sequence UNIQUE (train_number, sequence)
);

CREATE TABLE reservations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pnr VARCHAR(10) NOT NULL,
    user_id BIGINT NOT NULL,
    train_number VARCHAR(10) NOT NULL,
    class_type VARCHAR(10) NOT NULL,
    journey_date DATE NOT NULL,
    source_code VARCHAR(10) NOT NULL,
    destination_code VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    cancelled_at DATETIME(6) NULL,
    CONSTRAINT uk_reservations_pnr UNIQUE (pnr),
    CONSTRAINT fk_reservations_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_reservations_train FOREIGN KEY (train_number) REFERENCES trains (train_number)
);

CREATE TABLE passengers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    age INT NOT NULL,
    gender VARCHAR(10) NOT NULL,
    CONSTRAINT fk_passengers_reservation FOREIGN KEY (reservation_id) REFERENCES reservations (id)
);
