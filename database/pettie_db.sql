-- 1. Định nghĩa các kiểu ENUM (Bạn có thể thêm bớt giá trị tùy theo nhu cầu thực tế)
SET search_path TO public;
CREATE TYPE auth_provider_enum AS ENUM ('email', 'google', 'facebook');
CREATE TYPE gender_enum AS ENUM ('male', 'female', 'other');

-- 2. Tạo bảng users
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255),
    auth_provider auth_provider_enum NOT NULL DEFAULT 'email',
    provider_user_id VARCHAR(255),
    phone_number VARCHAR(20),
    gender gender_enum,
    date_of_birth DATE,
    avatar_url TEXT,
    email_verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Tạo các chỉ mục (Indexes)
CREATE UNIQUE INDEX uq_users_email ON users (lower(email));
CREATE UNIQUE INDEX uq_users_provider ON users (auth_provider, provider_user_id);

CREATE TABLE otps (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    code_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    is_used BOOLEAN NOT NULL DEFAULT false,
    attempt_count SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. Tạo chỉ mục (Index) cho bảng otps
CREATE INDEX idx_otps_lookup ON otps (lower(email), created_at);
CREATE SCHEMA public;
SELECT current_schema();
SELECT * FROM users;

-- 1. Tạo Sequence cho health_id và Enum cho gender (nếu chưa có)
CREATE SEQUENCE IF NOT EXISTS pet_health_id_seq START WITH 1 INCREMENT BY 1;

DO $$ 
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'gender_enum') THEN
        CREATE TYPE gender_enum AS ENUM ('MALE', 'FEMALE', 'OTHER');
    END IF;
END $$;

-- 2. Bảng pet_species
CREATE TABLE pet_species (
    id SMALLSERIAL PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(50) NOT NULL
);

-- 3. Bảng pets
CREATE TABLE pets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id),
    species_id SMALLINT NOT NULL REFERENCES pet_species(id),
    name VARCHAR(100) NOT NULL,
    breed VARCHAR(100),
    gender gender_enum,
    date_of_birth DATE,
    weight_kg NUMERIC(5, 2),
    avatar_url TEXT,
    health_id VARCHAR(20) NOT NULL UNIQUE DEFAULT ('PHR-' || lpad(nextval('pet_health_id_seq')::text, 6, '0')),
    qr_token UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    last_vet_visit_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ
);

-- Thêm ghi chú cho trường soft delete
COMMENT ON COLUMN pets.deleted_at IS 'Delete pet profile: đánh dấu, KHÔNG xóa dòng';

-- Index cho bảng pets
CREATE INDEX idx_pets_user_active ON pets(user_id);
CREATE UNIQUE INDEX uq_pets_user_name
  ON pets (user_id, lower(name)) WHERE deleted_at IS NULL;
  
-- 4. Bảng pet_allergies
CREATE TABLE pet_allergies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pet_id UUID NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    allergen VARCHAR(100) NOT NULL
);

-- Index cho bảng pet_allergies
CREATE UNIQUE INDEX uq_pet_allergies ON pet_allergies(pet_id, lower(allergen));
INSERT INTO pet_species (code, name) VALUES
  ('dog', 'Chó'),
  ('cat', 'Mèo'),
  ('hamster', 'Hamster'),
  ('rabbit', 'Thỏ'),
  ('bird', 'Chim'),
  ('fish', 'Cá'),
  ('other', 'Khác')
ON CONFLICT (code) DO NOTHING;

SELECT * FROM pets ORDER BY id;
SELECT * FROM pet_species ORDER BY id;

SELECT * FROM tasks;

-- 1. Tạo các kiểu ENUM
CREATE TYPE repeat_type_enum AS ENUM ('once', 'daily', 'weekly', 'monthly');
CREATE TYPE appointment_status_enum AS ENUM ('scheduled', 'completed', 'cancelled');

-- 2. Tạo bảng tasks
CREATE TABLE tasks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    notes TEXT,
    start_date DATE NOT NULL,
    task_time TIME NOT NULL,
    repeat_type repeat_type_enum NOT NULL DEFAULT 'once',
    repeat_until DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes cho bảng tasks
CREATE INDEX idx_tasks_user_start ON tasks (user_id, start_date);

-- 3. Tạo bảng trung gian task_pets (Quan hệ nhiều-nhiều giữa tasks và pets)
CREATE TABLE task_pets (
    task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    pet_id UUID NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    
    PRIMARY KEY (task_id, pet_id)
);

-- Index tra cứu ngược từ pet_id
CREATE INDEX idx_task_pets_pet ON task_pets (pet_id, task_id);

-- 4. Tạo bảng task_completions
CREATE TABLE task_completions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    occurrence_date DATE NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    CONSTRAINT idx_task_completions_task_occurrence UNIQUE (task_id, occurrence_date)
);