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