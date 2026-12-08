-- ====================================================================
-- PETTIE DATABASE - FULL SCHEMA + SEED
-- File này có thể chạy lại trên database đã khởi tạo (idempotent).
-- Runner (backend/scripts/seed-full.js) sẽ TRUNCATE dữ liệu trước khi chạy.
-- ====================================================================
SET search_path TO public;

-- 1. Định nghĩa các kiểu ENUM (guard để chạy lại không lỗi)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'auth_provider_enum') THEN
        CREATE TYPE auth_provider_enum AS ENUM ('email', 'google', 'facebook');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'gender_enum') THEN
        CREATE TYPE gender_enum AS ENUM ('male', 'female', 'other');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'repeat_type_enum') THEN
        CREATE TYPE repeat_type_enum AS ENUM ('once', 'daily', 'weekly');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'appointment_status_enum') THEN
        CREATE TYPE appointment_status_enum AS ENUM ('scheduled', 'completed', 'cancelled');
    END IF;
END $$;

-- 2. Tạo bảng users
CREATE TABLE IF NOT EXISTS users (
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
    role VARCHAR(20) NOT NULL DEFAULT 'user',
    clinic_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Tạo các chỉ mục (Indexes)
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email ON users (lower(email));
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_provider ON users (auth_provider, provider_user_id);
CREATE INDEX IF NOT EXISTS idx_users_clinic_id ON users (clinic_id);

CREATE TABLE IF NOT EXISTS otps (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    code_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    is_used BOOLEAN NOT NULL DEFAULT false,
    attempt_count SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. Tạo chỉ mục (Index) cho bảng otps
CREATE INDEX IF NOT EXISTS idx_otps_lookup ON otps (lower(email), created_at);
CREATE SCHEMA IF NOT EXISTS public;

-- ====================================================================
-- SEED USERS
-- Mật khẩu test cho cả 3 tài khoản: 123456 (bcrypt, 10 rounds)
-- ====================================================================
INSERT INTO users (id, full_name, email, password_hash, auth_provider, phone_number, gender, date_of_birth, email_verified_at)
VALUES
  ('a0000000-0000-4000-8000-000000000001', 'Phan Vu Nhat Huy', 'pvnhathuy202@gmail.com',
   '$2b$10$WpoGDLTTZJ5KXzTpqB33JugNCDX5dBEhnY4NeKEmJzp1oLS3s0/OG', 'email', '0901234567', 'male', '2004-01-20', NOW()),
  ('9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'Menu', 'huypvn@suctremmt.com',
   '$2b$10$WpoGDLTTZJ5KXzTpqB33JugNCDX5dBEhnY4NeKEmJzp1oLS3s0/OG', 'email', '0902345678', 'female', '2003-05-12', NOW()),
  ('23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'Nhat Huy', 'pvnhathuy204@gmail.com',
   '$2b$10$WpoGDLTTZJ5KXzTpqB33JugNCDX5dBEhnY4NeKEmJzp1oLS3s0/OG', 'email', '0903456789', 'male', '2004-09-08', NOW())
ON CONFLICT (id) DO UPDATE SET
  full_name = EXCLUDED.full_name,
  email = EXCLUDED.email,
  password_hash = EXCLUDED.password_hash,
  auth_provider = EXCLUDED.auth_provider,
  email_verified_at = EXCLUDED.email_verified_at;

SELECT current_schema();
SELECT * FROM users;

-- 1. Tạo Sequence cho health_id
CREATE SEQUENCE IF NOT EXISTS pet_health_id_seq START WITH 1 INCREMENT BY 1;

-- 2. Bảng pet_species
CREATE TABLE IF NOT EXISTS pet_species (
    id SMALLSERIAL PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(50) NOT NULL
);

-- 3. Bảng pets
CREATE TABLE IF NOT EXISTS pets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id),
    species_id SMALLINT NOT NULL REFERENCES pet_species(id),
    name VARCHAR(100) NOT NULL,
    breed VARCHAR(100),
    gender gender_enum,
    date_of_birth DATE,
    weight_kg NUMERIC(5, 2),
    avatar_url TEXT,
    health_id VARCHAR(20) NOT NULL UNIQUE DEFAULT ('#PT-' || lpad(nextval('pet_health_id_seq')::text, 4, '0')),
    qr_token UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    last_vet_visit_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ
);

-- Thêm ghi chú cho trường soft delete
COMMENT ON COLUMN pets.deleted_at IS 'Delete pet profile: đánh dấu, KHÔNG xóa dòng';

-- Index cho bảng pets
CREATE INDEX IF NOT EXISTS idx_pets_user_active ON pets(user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_pets_user_name
  ON pets (user_id, lower(name)) WHERE deleted_at IS NULL;

-- 4. Bảng pet_allergies
CREATE TABLE IF NOT EXISTS pet_allergies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pet_id UUID NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    allergen VARCHAR(100) NOT NULL
);

-- Index cho bảng pet_allergies
CREATE UNIQUE INDEX IF NOT EXISTS uq_pet_allergies ON pet_allergies(pet_id, lower(allergen));

-- Seed species (bảng danh mục - giữ nguyên khi reset)
INSERT INTO pet_species (id, code, name) VALUES
  (1, 'dog', 'Dog'),
  (2, 'cat', 'Cat'),
  (3, 'hamster', 'Hamster'),
  (4, 'rabbit', 'Rabbit'),
  (5, 'bird', 'Bird'),
  (6, 'fish', 'Fish'),
  (7, 'other', 'Other')
ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name;

SELECT setval('pet_species_id_seq', (SELECT MAX(id) FROM pet_species));

-- ====================================================================
-- SEED PETS (thuộc tài khoản chính pvnhathuy202@gmail.com)
-- ====================================================================
INSERT INTO pets (id, user_id, species_id, name, breed, gender, date_of_birth, weight_kg, avatar_url, last_vet_visit_date)
VALUES
  ('d1111111-1111-4111-8111-111111111111', 'a0000000-0000-4000-8000-000000000001', 1, 'Buddy', 'Corgi', 'male',
   '2021-03-15', 12.50, 'https://images.unsplash.com/photo-1612536057832-2ff7ead58194?w=600', CURRENT_DATE - INTERVAL '12 days'),
  ('d2222222-2222-4222-8222-222222222222', 'a0000000-0000-4000-8000-000000000001', 2, 'Whisker', 'Munchkin', 'female',
   '2022-07-01', 4.20, 'https://images.unsplash.com/photo-1514888286974-6c03e2ca1dba?w=600', CURRENT_DATE - INTERVAL '10 days')
ON CONFLICT (id) DO UPDATE SET
  user_id = EXCLUDED.user_id,
  species_id = EXCLUDED.species_id,
  name = EXCLUDED.name,
  breed = EXCLUDED.breed,
  gender = EXCLUDED.gender,
  date_of_birth = EXCLUDED.date_of_birth,
  weight_kg = EXCLUDED.weight_kg,
  avatar_url = EXCLUDED.avatar_url,
  last_vet_visit_date = EXCLUDED.last_vet_visit_date;

-- Pets phụ cho 2 user review (để appointment/review có pet hợp lệ)
INSERT INTO pets (id, user_id, species_id, name, breed, gender, date_of_birth, weight_kg)
VALUES
  ('e1111111-1111-4111-8111-111111111111', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 1, 'Sugar', 'American Shorthair', 'male',
   '2020-11-02', 5.10),
  ('e2222222-2222-4222-8222-222222222222', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 2, 'Brownie', 'Domestic Shorthair', 'female',
   '2019-06-18', 4.60)
ON CONFLICT (id) DO UPDATE SET
  user_id = EXCLUDED.user_id,
  species_id = EXCLUDED.species_id,
  name = EXCLUDED.name,
  breed = EXCLUDED.breed,
  gender = EXCLUDED.gender,
  date_of_birth = EXCLUDED.date_of_birth,
  weight_kg = EXCLUDED.weight_kg;

-- ====================================================================
-- SEED PET ALLERGIES
-- ====================================================================
INSERT INTO pet_allergies (id, pet_id, allergen) VALUES
  ('a1111111-1111-4111-8111-111111111111', 'd1111111-1111-4111-8111-111111111111', 'Chicken'),
  ('a2222222-2222-4222-8222-222222222222', 'd1111111-1111-4111-8111-111111111111', 'Pollen'),
  ('a3333333-3333-4333-8333-333333333333', 'd2222222-2222-4222-8222-222222222222', 'Seafood')
ON CONFLICT (id) DO NOTHING;

SELECT * FROM pets ORDER BY created_at;
SELECT * FROM pet_species ORDER BY id;

-- 2. Tạo bảng tasks
CREATE TABLE IF NOT EXISTS tasks (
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
CREATE INDEX IF NOT EXISTS idx_tasks_user_start ON tasks (user_id, start_date);

-- 3. Tạo bảng trung gian task_pets (Quan hệ nhiều-nhiều giữa tasks và pets)
CREATE TABLE IF NOT EXISTS task_pets (
    task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    pet_id UUID NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    
    PRIMARY KEY (task_id, pet_id)
);

-- Index tra cứu ngược từ pet_id
CREATE INDEX IF NOT EXISTS idx_task_pets_pet ON task_pets (pet_id, task_id);

-- 4. Tạo bảng task_completions
CREATE TABLE IF NOT EXISTS task_completions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    occurrence_date DATE NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    CONSTRAINT idx_task_completions_task_occurrence UNIQUE (task_id, occurrence_date)
);

-- ====================================================================
-- SEED TASKS
-- ====================================================================
INSERT INTO tasks (id, user_id, title, notes, start_date, task_time, repeat_type, repeat_until)
VALUES
  ('70000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000001', 'Morning walk', 'Walk Buddy for 30 minutes around the park.', CURRENT_DATE, '07:00', 'daily', CURRENT_DATE + INTERVAL '30 days'),
  ('70000000-0000-4000-8000-000000000002', 'a0000000-0000-4000-8000-000000000001', 'Brush coat', 'Brush Whisker to reduce shedding and hairballs.', CURRENT_DATE, '20:00', 'weekly', CURRENT_DATE + INTERVAL '60 days'),
  ('70000000-0000-4000-8000-000000000003', 'a0000000-0000-4000-8000-000000000001', 'Give heartworm pill', 'Monthly heartworm prevention for both pets.', CURRENT_DATE, '08:30', 'once', NULL)
ON CONFLICT (id) DO UPDATE SET
  title = EXCLUDED.title,
  notes = EXCLUDED.notes,
  start_date = EXCLUDED.start_date,
  task_time = EXCLUDED.task_time,
  repeat_type = EXCLUDED.repeat_type,
  repeat_until = EXCLUDED.repeat_until;

INSERT INTO task_pets (task_id, pet_id) VALUES
  ('70000000-0000-4000-8000-000000000001', 'd1111111-1111-4111-8111-111111111111'),
  ('70000000-0000-4000-8000-000000000002', 'd2222222-2222-4222-8222-222222222222'),
  ('70000000-0000-4000-8000-000000000003', 'd1111111-1111-4111-8111-111111111111'),
  ('70000000-0000-4000-8000-000000000003', 'd2222222-2222-4222-8222-222222222222')
ON CONFLICT (task_id, pet_id) DO NOTHING;

INSERT INTO task_completions (id, task_id, occurrence_date) VALUES
  ('71000000-0000-4000-8000-000000000001', '70000000-0000-4000-8000-000000000001', CURRENT_DATE)
ON CONFLICT (task_id, occurrence_date) DO NOTHING;

SELECT * FROM tasks;


-- ==========================================================
-- MỤC 4: CLINICS & SERVICES
-- ==========================================================

-- 1. Bảng service_categories (Danh mục dịch vụ)
CREATE TABLE IF NOT EXISTS service_categories (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    icon_url TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Bảng clinics (Phòng khám thú y)
CREATE TABLE IF NOT EXISTS clinics (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    address TEXT NOT NULL,
    phone_number VARCHAR(20),
    email VARCHAR(255),
    avatar_url TEXT,
    description TEXT,
    rating NUMERIC(2, 1) DEFAULT 5.0,
    review_count INT NOT NULL DEFAULT 0,
    latitude NUMERIC(10, 7) NOT NULL,
    longitude NUMERIC(10, 7) NOT NULL,
    max_slots_per_hour INT NOT NULL DEFAULT 3,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Sức chứa tối đa mỗi khung giờ (giờ) cho từng phòng khám (idempotent cho DB cũ)
ALTER TABLE clinics ADD COLUMN IF NOT EXISTS max_slots_per_hour INT NOT NULL DEFAULT 3;

-- Clinic Admin auth: role + clinic link for web admin portal (idempotent for existing DBs)
ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(20) NOT NULL DEFAULT 'user';
ALTER TABLE users ADD COLUMN IF NOT EXISTS clinic_id UUID;
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'fk_users_clinic_id'
  ) THEN
    ALTER TABLE users ADD CONSTRAINT fk_users_clinic_id
      FOREIGN KEY (clinic_id) REFERENCES clinics(id) ON DELETE SET NULL;
  END IF;
END $$;
CREATE INDEX IF NOT EXISTS idx_users_clinic_id ON users (clinic_id);

-- 3. Bảng clinic_opening_hours (Giờ mở cửa phòng khám)
-- day_of_week: 0 = Sunday (Chủ nhật), 1 = Monday (Thứ hai), ..., 6 = Saturday (Thứ bảy)
CREATE TABLE IF NOT EXISTS clinic_opening_hours (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    clinic_id UUID NOT NULL REFERENCES clinics(id) ON DELETE CASCADE,
    day_of_week SMALLINT NOT NULL CHECK (day_of_week BETWEEN 0 AND 6),
    open_time TIME NOT NULL DEFAULT '08:00:00',
    close_time TIME NOT NULL DEFAULT '20:00:00',
    break_start TIME,
    break_end TIME,
    is_closed BOOLEAN NOT NULL DEFAULT false,
    CONSTRAINT uq_clinic_opening_hours UNIQUE (clinic_id, day_of_week)
);

-- Bổ sung cột giờ nghỉ trưa cho database cũ (idempotent)
ALTER TABLE clinic_opening_hours ADD COLUMN IF NOT EXISTS break_start TIME;
ALTER TABLE clinic_opening_hours ADD COLUMN IF NOT EXISTS break_end TIME;

-- 4. Bảng clinic_services (Dịch vụ của phòng khám)
CREATE TABLE IF NOT EXISTS clinic_services (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    clinic_id UUID NOT NULL REFERENCES clinics(id) ON DELETE CASCADE,
    category_id INT NOT NULL REFERENCES service_categories(id) ON DELETE RESTRICT,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    price NUMERIC(12, 2) NOT NULL DEFAULT 0,
    duration_minutes INT NOT NULL DEFAULT 30,
    status VARCHAR(20) NOT NULL DEFAULT 'Active',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Trạng thái dịch vụ cho Web Admin (idempotent cho DB cũ đã tạo bảng)
ALTER TABLE clinic_services ADD COLUMN IF NOT EXISTS status VARCHAR(20) NOT NULL DEFAULT 'Active';

-- Indexes tối ưu truy vấn
CREATE INDEX IF NOT EXISTS idx_clinics_name_lower ON clinics (lower(name));
CREATE INDEX IF NOT EXISTS idx_clinics_location ON clinics (latitude, longitude);
CREATE INDEX IF NOT EXISTS idx_clinic_services_clinic ON clinic_services (clinic_id);
CREATE INDEX IF NOT EXISTS idx_clinic_services_category ON clinic_services (category_id);
CREATE INDEX IF NOT EXISTS idx_opening_hours_clinic_dow ON clinic_opening_hours (clinic_id, day_of_week);

-- Seed data: Service Categories (English)
INSERT INTO service_categories (id, name, icon_url) VALUES
  (1, 'Examination & Diagnostics', 'https://cdn-icons-png.flaticon.com/512/3004/3004458.png'),
  (2, 'Vaccination & Prevention', 'https://cdn-icons-png.flaticon.com/512/2854/2854316.png'),
  (3, 'Surgery & Neutering', 'https://cdn-icons-png.flaticon.com/512/822/822143.png'),
  (4, 'Pet Spa & Grooming', 'https://cdn-icons-png.flaticon.com/512/1076/1076928.png'),
  (5, 'Emergency & Inpatient Care', 'https://cdn-icons-png.flaticon.com/512/2966/2966327.png')
ON CONFLICT (id) DO UPDATE SET
  name = EXCLUDED.name,
  icon_url = EXCLUDED.icon_url;

SELECT setval('service_categories_id_seq', (SELECT MAX(id) FROM service_categories));

-- Seed data: 10 Veterinary Clinics in Ho Chi Minh City (English, real coordinates)
INSERT INTO clinics (id, name, address, phone_number, email, avatar_url, description, rating, review_count, latitude, longitude) VALUES
  ('c1111111-1111-4111-8111-111111111111', 'PetCare Thao Dien Animal Hospital', '124 Xuan Thuy Street, Thao Dien Ward, Thu Duc City, Ho Chi Minh City', '028 3744 2505', 'petcare.thaodien@pettie.app', 'https://images.unsplash.com/photo-1583337130417-3346a1be7dee?w=600', 'International-standard veterinary hospital with advanced diagnostic imaging, in-house laboratory, and sterile surgery suites.', 4, 3, 10.80385, 106.73512),
  ('c2222222-2222-4222-8222-222222222222', 'Pettie Central Clinic District 1', '45 Le Thanh Ton, Ben Nghe Ward, District 1, Ho Chi Minh City', '028 3822 6789', 'central.q1@pettie.app', 'https://images.unsplash.com/photo-1628009368231-7bb7cfcb0def?w=600', 'Located in the heart of District 1, specializing in general wellness, dental scaling, and professional styling for dogs and cats.', 4.7, 3, 10.77653, 106.70098),
  ('c3333333-3333-4333-8333-333333333333', 'New Pet Hospital Tan Dinh', '53 Dang Dung, Tan Dinh Ward, District 1, Ho Chi Minh City', '028 6269 3939', 'newpethospital@pettie.app', 'https://images.unsplash.com/photo-1576201836106-db1758fd1c97?w=600', 'Experienced veterinary team offering 24/7 emergency service, intensive care, and home pet transport.', 4.7, 3, 10.79124, 106.68962),
  ('c4444444-4444-4444-8444-444444444444', 'PetPro Clinic Phu Nhuan', '111 Phan Xich Long, Ward 2, Phu Nhuan District, Ho Chi Minh City', '028 3995 1234', 'petpro.pn@pettie.app', 'https://images.unsplash.com/photo-1548767797-d8c844163c4c?w=600', 'Specialized in core vaccinations, periodic parasite prevention, dermatology therapy, and safe neutering.', 3.7, 3, 10.79841, 106.69085),
  ('c5555555-5555-4555-8555-555555555555', 'Saigon Pet Care Center District 7', '124 Tran Trong Cung, Tan Thuan Dong Ward, District 7, Ho Chi Minh City', '028 3773 1122', 'saigonpet.q7@pettie.app', 'https://images.unsplash.com/photo-1537151625747-768eb6cf92b2?w=600', 'Spacious facility providing luxury pet hotel boarding, comprehensive wellness checks, and orthopedic rehabilitation.', 4.7, 3, 10.74235, 106.72691),
  ('c6666666-6666-4666-8666-666666666666', 'PetCare Animal Hospital District 3', '146 Nguyen Dinh Chieu, Vo Thi Sau Ward, District 3, Ho Chi Minh City', '028 3824 4567', 'petcare.q3@pettie.app', 'https://images.unsplash.com/photo-1599443015574-be5fe8a05783?w=600', 'Modern veterinary facility in District 3 specializing in inpatient hospitalization, orthopedic surgery, and digital radiology.', 4.7, 3, 10.77942, 106.69135),
  ('c7777777-7777-4777-8777-777777777777', 'PetZone Clinic Binh Thanh', '235 Dinh Bo Linh, Ward 26, Binh Thanh District, Ho Chi Minh City', '028 3511 8899', 'petzone.bt@pettie.app', 'https://images.unsplash.com/photo-1608744882201-52a7f7f3dd60?w=600', 'Reputable clinic in Binh Thanh with a caring veterinary team, rapid biochemistry blood tests, and routine immunizations.', 4.7, 3, 10.8123, 106.7112),
  ('c8888888-8888-4888-8888-888888888888', 'Nong Lam Vet Hospital Thu Duc', 'Quarter 6, Linh Trung Ward, Thu Duc City, Ho Chi Minh City (Near VNU Campus)', '028 3896 6780', 'benhxathuy.nonglam@pettie.app', 'https://images.unsplash.com/photo-1584820927498-cfe5211fd8bf?w=600', 'Affiliated with Nong Lam University HCMC, featuring cutting-edge veterinary equipment and student-friendly pricing.', 5, 3, 10.8715, 106.7923),
  ('c9999999-9999-4999-8999-999999999999', 'Saigon Vet Hospital District 5', '288 Tran Hung Dao B, Ward 11, District 5, Ho Chi Minh City', '02838559988', 'contact@saigonvetd5.vn', 'https://images.unsplash.com/photo-1583337130417-3346a1be7dee?auto=format&fit=crop&w=800&q=80', 'Trusted veterinary hospital in District 5 providing internal medicine, digital X-ray, and 24-hour emergency care.', 4.7, 3, 10.75402, 106.66341),
  ('caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 'Happy Paws Clinic Tan Binh', '152 Cong Hoa Street, Ward 12, Tan Binh District, Ho Chi Minh City', '02838112233', 'hello@happypawstb.vn', 'https://images.unsplash.com/photo-1628009368231-7bb7cfcb0def?auto=format&fit=crop&w=800&q=80', 'Friendly neighborhood clinic near Tan Son Nhat offering wellness exams, dental scaling, and gentle grooming.', 4.7, 3, 10.80154, 106.65283)
ON CONFLICT (id) DO UPDATE SET
  name = EXCLUDED.name,
  address = EXCLUDED.address,
  phone_number = EXCLUDED.phone_number,
  email = EXCLUDED.email,
  avatar_url = EXCLUDED.avatar_url,
  description = EXCLUDED.description,
  rating = EXCLUDED.rating,
  review_count = EXCLUDED.review_count,
  latitude = EXCLUDED.latitude,
  longitude = EXCLUDED.longitude;

-- Sức chứa mỗi giờ: 2 phòng khám lớn nhận nhiều lịch hơn, các phòng khám còn lại giữ mặc định 3
UPDATE clinics SET max_slots_per_hour = 5
  WHERE id = 'c1111111-1111-4111-8111-111111111111';
UPDATE clinics SET max_slots_per_hour = 4
  WHERE id = 'c5555555-5555-4555-8555-555555555555';

-- Seed data: Clinic Opening Hours
INSERT INTO clinic_opening_hours (id, clinic_id, day_of_week, open_time, close_time, break_start, break_end, is_closed) VALUES
  ('196a081e-2a85-423b-b4f7-28fffa9326e8', 'c1111111-1111-4111-8111-111111111111', 0, '08:30:00', '17:30:00', NULL, NULL, false),
  ('e8ee2c32-bb93-459d-a051-51ae039abb3e', 'c1111111-1111-4111-8111-111111111111', 1, '08:00:00', '20:00:00', '12:00:00', '13:30:00', false),
  ('8099e828-ee99-42e7-aeca-c89667145577', 'c1111111-1111-4111-8111-111111111111', 2, '08:00:00', '20:00:00', '12:00:00', '13:30:00', false),
  ('4aac27c7-c093-40d7-b74a-6e283011f48f', 'c1111111-1111-4111-8111-111111111111', 3, '08:00:00', '20:00:00', '12:00:00', '13:30:00', false),
  ('d47f5aa6-5e9c-40dc-b82f-1a71e241de09', 'c1111111-1111-4111-8111-111111111111', 4, '08:00:00', '20:00:00', '12:00:00', '13:30:00', false),
  ('79ecf7f1-e222-455a-82d5-65a543486df8', 'c1111111-1111-4111-8111-111111111111', 5, '08:00:00', '20:00:00', '12:00:00', '13:30:00', false),
  ('579f5f21-3588-41ab-9f89-8ca5dc05d095', 'c1111111-1111-4111-8111-111111111111', 6, '08:30:00', '17:00:00', '12:00:00', '13:00:00', false),
  ('0fc01726-216e-4cf3-8ff4-932bc20aefd7', 'c2222222-2222-4222-8222-222222222222', 0, '08:00:00', '18:00:00', NULL, NULL, false),
  ('3a247a37-ef2b-4192-b843-251654991dbd', 'c2222222-2222-4222-8222-222222222222', 1, '08:00:00', '21:00:00', '12:00:00', '13:00:00', false),
  ('31388f11-ad4b-4999-bf64-d0d13523c70c', 'c2222222-2222-4222-8222-222222222222', 2, '08:00:00', '21:00:00', '12:00:00', '13:00:00', false),
  ('86e071af-68e9-43d3-9743-70623d8bc416', 'c2222222-2222-4222-8222-222222222222', 3, '08:00:00', '21:00:00', '12:00:00', '13:00:00', false),
  ('a695dd0b-82c7-418f-9edf-fbda700d0802', 'c2222222-2222-4222-8222-222222222222', 4, '08:00:00', '21:00:00', '12:00:00', '13:00:00', false),
  ('2325f15e-d37d-448a-922e-a8a1ed0fc20a', 'c2222222-2222-4222-8222-222222222222', 5, '08:00:00', '21:00:00', '12:00:00', '13:00:00', false),
  ('db44e60d-eaf5-432e-8087-15edd0574d03', 'c2222222-2222-4222-8222-222222222222', 6, '08:30:00', '18:00:00', '12:00:00', '13:00:00', false),
  ('0eeb05d7-ea13-4faa-99c3-f3c8049b4d4f', 'c3333333-3333-4333-8333-333333333333', 0, '00:00:00', '23:59:59', NULL, NULL, false),
  ('9a58418a-ec0a-4b1e-8c4a-252eda8c254b', 'c3333333-3333-4333-8333-333333333333', 1, '00:00:00', '23:59:59', NULL, NULL, false),
  ('2cea7ddb-3845-4c6d-867f-8fe4ce093466', 'c3333333-3333-4333-8333-333333333333', 2, '00:00:00', '23:59:59', NULL, NULL, false),
  ('c3a5faac-d7ca-451f-ac3b-a2e95f58cb66', 'c3333333-3333-4333-8333-333333333333', 3, '00:00:00', '23:59:59', NULL, NULL, false),
  ('c35f1157-529d-4340-a4ea-173c59a373ab', 'c3333333-3333-4333-8333-333333333333', 4, '00:00:00', '23:59:59', NULL, NULL, false),
  ('28d0a565-9305-45d0-8ee0-68ef07cf22da', 'c3333333-3333-4333-8333-333333333333', 5, '00:00:00', '23:59:59', NULL, NULL, false),
  ('99678bf9-9a30-4568-8bee-21ec5eced74f', 'c3333333-3333-4333-8333-333333333333', 6, '00:00:00', '23:59:59', NULL, NULL, false),
  ('a3c306d2-527e-4643-83c8-d1b326acaa46', 'c4444444-4444-4444-8444-444444444444', 0, '08:00:00', '12:00:00', NULL, NULL, true),
  ('f7dc066a-f162-419d-80d0-5e79742dbdac', 'c4444444-4444-4444-8444-444444444444', 1, '08:00:00', '19:30:00', '12:00:00', '13:30:00', false),
  ('feeee658-7e22-4b24-9e91-eae67aaf4ed5', 'c4444444-4444-4444-8444-444444444444', 2, '08:00:00', '19:30:00', '12:00:00', '13:30:00', false),
  ('b76f2fe4-bee4-430e-9c10-01de9cb40b9e', 'c4444444-4444-4444-8444-444444444444', 3, '08:00:00', '19:30:00', '12:00:00', '13:30:00', false),
  ('0d3d6626-3620-4144-96cf-596530d400bd', 'c4444444-4444-4444-8444-444444444444', 4, '08:00:00', '19:30:00', '12:00:00', '13:30:00', false),
  ('f5dc26c2-1fed-401a-9cf3-63699136c0c5', 'c4444444-4444-4444-8444-444444444444', 5, '08:00:00', '19:30:00', '12:00:00', '13:30:00', false),
  ('168e2653-8a1e-4031-96f5-ab4aa773fde8', 'c4444444-4444-4444-8444-444444444444', 6, '08:00:00', '16:30:00', '12:00:00', '13:00:00', false),
  ('a4eb25e2-d4be-4973-9904-774ddc13807b', 'c5555555-5555-4555-8555-555555555555', 0, '08:30:00', '20:30:00', NULL, NULL, false),
  ('c2fe4a50-91cf-46be-9da6-80d67f097975', 'c5555555-5555-4555-8555-555555555555', 1, '08:30:00', '20:30:00', '12:00:00', '13:30:00', false),
  ('dc58f218-e1a3-4ffe-967d-f25e34a51072', 'c5555555-5555-4555-8555-555555555555', 2, '08:30:00', '20:30:00', '12:00:00', '13:30:00', false),
  ('22af7371-5672-41bc-a24c-2fee71abf3a9', 'c5555555-5555-4555-8555-555555555555', 3, '08:30:00', '20:30:00', '12:00:00', '13:30:00', false),
  ('ebe5eab3-2e05-4bf5-9d80-32540436c394', 'c5555555-5555-4555-8555-555555555555', 4, '08:30:00', '20:30:00', '12:00:00', '13:30:00', false),
  ('13b0fe3f-c28d-40e0-b7c7-c01cd3e357f2', 'c5555555-5555-4555-8555-555555555555', 5, '08:30:00', '20:30:00', '12:00:00', '13:30:00', false),
  ('a9308a35-57df-4b09-9ef2-0635d1297b05', 'c5555555-5555-4555-8555-555555555555', 6, '08:30:00', '17:00:00', '12:00:00', '13:00:00', false),
  ('682a471f-d011-4302-a834-4fb69112e46a', 'c6666666-6666-4666-8666-666666666666', 0, '08:00:00', '20:00:00', NULL, NULL, false),
  ('a12a92ed-ea00-4fea-99eb-a39e49077205', 'c6666666-6666-4666-8666-666666666666', 1, '08:00:00', '20:00:00', NULL, NULL, false),
  ('335b17a0-20df-4315-9387-72fdff07fe0f', 'c6666666-6666-4666-8666-666666666666', 2, '08:00:00', '20:00:00', NULL, NULL, false),
  ('9e81bf9c-132a-4941-a819-71b61923b9cf', 'c6666666-6666-4666-8666-666666666666', 3, '08:00:00', '20:00:00', NULL, NULL, false),
  ('79d3022e-df06-458e-b779-2aa048606409', 'c6666666-6666-4666-8666-666666666666', 4, '08:00:00', '20:00:00', NULL, NULL, false),
  ('4a78ce66-c2c1-458e-9ad8-26d990d93b93', 'c6666666-6666-4666-8666-666666666666', 5, '08:00:00', '20:00:00', NULL, NULL, false),
  ('2b386bf4-1056-4b54-8c6d-5e0bd14a48d4', 'c6666666-6666-4666-8666-666666666666', 6, '08:00:00', '20:00:00', NULL, NULL, false),
  ('b7bb182e-4f23-42d2-aec7-09d9573baa23', 'c7777777-7777-4777-8777-777777777777', 0, '08:00:00', '20:00:00', NULL, NULL, false),
  ('561e36e1-5580-4c44-a141-5a2720c071b9', 'c7777777-7777-4777-8777-777777777777', 1, '08:00:00', '20:00:00', NULL, NULL, false),
  ('509ba788-f2fa-4248-920e-12faafcef8cf', 'c7777777-7777-4777-8777-777777777777', 2, '08:00:00', '20:00:00', NULL, NULL, false),
  ('1756c2e6-963e-4e9d-b7d3-685c7e7169ee', 'c7777777-7777-4777-8777-777777777777', 3, '08:00:00', '20:00:00', NULL, NULL, false),
  ('20b5fed7-a03c-4509-9a00-24f01f5fc3de', 'c7777777-7777-4777-8777-777777777777', 4, '08:00:00', '20:00:00', NULL, NULL, false),
  ('85e7b074-9381-447e-a719-1e66a608a6b8', 'c7777777-7777-4777-8777-777777777777', 5, '08:00:00', '20:00:00', NULL, NULL, false),
  ('a0fde1a6-bc54-46a8-a6f7-08fd6b314cf7', 'c7777777-7777-4777-8777-777777777777', 6, '08:00:00', '20:00:00', NULL, NULL, false),
  ('e426f08a-7ca7-4194-a9f4-177a3b61d3c9', 'c8888888-8888-4888-8888-888888888888', 0, '08:00:00', '20:00:00', NULL, NULL, false),
  ('edb52732-08a2-44e6-9304-bb7ac77215a8', 'c8888888-8888-4888-8888-888888888888', 1, '08:00:00', '20:00:00', NULL, NULL, false),
  ('e1ed0e9f-db22-4f7b-8307-701a640fea09', 'c8888888-8888-4888-8888-888888888888', 2, '08:00:00', '20:00:00', NULL, NULL, false),
  ('64038246-7dcd-4c3d-8271-cbb52f55fff7', 'c8888888-8888-4888-8888-888888888888', 3, '08:00:00', '20:00:00', NULL, NULL, false),
  ('2a0c3d8e-d9aa-438c-a203-de8b972e6df9', 'c8888888-8888-4888-8888-888888888888', 4, '08:00:00', '20:00:00', NULL, NULL, false),
  ('d3934e46-a1c6-43fd-88f6-692a3da54311', 'c8888888-8888-4888-8888-888888888888', 5, '08:00:00', '20:00:00', NULL, NULL, false),
  ('5af26eef-e20d-48dd-b497-87b1e39a079b', 'c8888888-8888-4888-8888-888888888888', 6, '08:00:00', '20:00:00', NULL, NULL, false),
  ('39d57142-d0a7-4969-9991-e35e06a9e736', 'c9999999-9999-4999-8999-999999999999', 1, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('a04f34d1-6177-4e85-987e-09f7be616777', 'c9999999-9999-4999-8999-999999999999', 2, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('d956f191-459f-47f5-8213-5cf001765e75', 'c9999999-9999-4999-8999-999999999999', 3, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('02370cce-30cf-4057-8f7d-72f0f9968548', 'c9999999-9999-4999-8999-999999999999', 4, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('13d2f8e3-3852-4028-bf48-2974039406ff', 'c9999999-9999-4999-8999-999999999999', 5, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('49c5d1cd-a33d-4c03-9e42-c701d49467d4', 'c9999999-9999-4999-8999-999999999999', 6, '08:30:00', '17:30:00', '12:00:00', '13:00:00', false),
  ('a56bdab4-2c16-42e0-ac9d-8d874cce229b', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 1, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('4706b7ee-d70d-4639-9a32-40462005c0a8', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 2, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('bb941971-42ce-493d-9b06-23820db0a61b', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 3, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('9f703344-67bb-435d-909b-c6381659a305', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 4, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('dc2b6c9c-a4c8-49de-9e17-4a875c098fd3', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 5, '08:00:00', '20:00:00', '12:00:00', '13:00:00', false),
  ('ec005810-e247-4616-814c-d1506cd1ebc0', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 6, '08:30:00', '17:30:00', '12:00:00', '13:00:00', false)
ON CONFLICT (id) DO UPDATE SET
  open_time = EXCLUDED.open_time,
  close_time = EXCLUDED.close_time,
  break_start = EXCLUDED.break_start,
  break_end = EXCLUDED.break_end,
  is_closed = EXCLUDED.is_closed;

-- Seed data: Clinic Services (English, <= 5 words, USD pricing)
INSERT INTO clinic_services (id, clinic_id, category_id, name, description, price, duration_minutes) VALUES
  ('32821a30-2b13-4dee-bf45-83498b32a36b', 'c1111111-1111-4111-8111-111111111111', 1, 'General Checkup', 'Comprehensive physical examination including eyes, ears, teeth, heart, lungs, and vitals.', 20.00, 30),
  ('a6ed6544-4e5c-44e1-b41e-3adad7fce8fe', 'c1111111-1111-4111-8111-111111111111', 1, 'General Checkup', 'Comprehensive physical examination including eyes, ears, teeth, heart, lungs, and vitals.', 20.00, 30),
  ('bd069608-4462-4acb-b9ac-c0e80b1cc1e4', 'c1111111-1111-4111-8111-111111111111', 1, 'Abdominal Ultrasound', 'High-resolution color ultrasound scan for abdominal organs and soft tissues.', 35.00, 30),
  ('d3b42ca2-b376-4eb0-a625-5bc96751bd3a', 'c1111111-1111-4111-8111-111111111111', 2, 'Rabies Booster', 'Mandatory annual rabies immunization with official vaccination certificate.', 15.00, 15),
  ('318a1f0e-4ba6-43ec-aad6-aae8c0362e85', 'c1111111-1111-4111-8111-111111111111', 2, '7-in-1 Canine Vaccine', 'Protection against Distemper, Parvovirus, Infectious Hepatitis, Kennel Cough, and more.', 38.00, 20),
  ('e5bd95ce-f053-4980-9bf4-bca34ec08bae', 'c1111111-1111-4111-8111-111111111111', 3, 'Male Cat Neutering', 'Safe surgical castration with modern anesthesia and fast postoperative recovery.', 68.00, 45),
  ('3f35f432-6ced-4cf1-a2eb-69c39338121e', 'c1111111-1111-4111-8111-111111111111', 4, 'Full Grooming Spa', 'Shampoo bath, blow dry, ear cleaning, nail trim, and anal gland expression.', 30.00, 60),
  ('7229f2a6-5607-4169-961b-fbe403d0ec24', 'c1111111-1111-4111-8111-111111111111', 5, 'Inpatient Pet Boarding', 'Air-conditioned private suites with customized clinical diets and vet monitoring.', 25.00, 60),
  ('3593e622-1916-4de5-8f42-780e1d386337', 'c2222222-2222-4222-8222-222222222222', 1, 'General Health Checkup', 'Comprehensive clinical examination and physical condition check.', 20.00, 30),
  ('01e330bc-eb6c-43ac-9f9a-258770ac44f5', 'c2222222-2222-4222-8222-222222222222', 1, 'General Health Exam', 'Clinical examination paired with personalized nutrition and weight management.', 25.00, 30),
  ('8582f64e-5615-4f09-ab63-f97b16ef2fa1', 'c2222222-2222-4222-8222-222222222222', 2, '4-in-1 Feline Vaccine', 'Immunization against Panleukopenia, Rhinotracheitis, Calicivirus, and Chlamydia.', 48.00, 20),
  ('4eb33fd9-4968-421a-98a2-355561997a27', 'c2222222-2222-4222-8222-222222222222', 3, 'Ultrasonic Dental Scaling', 'Safe plaque and tartar removal with enamel polishing and breath freshening.', 60.00, 40),
  ('0b935bd3-a694-40c6-a82c-7e548927f3b4', 'c2222222-2222-4222-8222-222222222222', 4, 'Safe Herbal Dyeing', 'Ear and tail color accents using non-toxic 100% natural organic dyes.', 28.00, 45),
  ('91e0691e-8b8c-4e46-8138-e5af3a3838fa', 'c2222222-2222-4222-8222-222222222222', 4, 'Artistic Fur Styling', 'Professional breed-standard styling and scissoring for fluffy coats.', 48.00, 90),
  ('b8cc277d-5915-4926-b550-0ba8402c3370', 'c3333333-3333-4333-8333-333333333333', 1, 'General Health Checkup', 'Comprehensive clinical examination and physical condition check.', 20.00, 30),
  ('07820de2-77df-4ab3-83e9-0d5a6fcb4079', 'c3333333-3333-4333-8333-333333333333', 1, 'Complete Blood Count', 'Rapid 18-parameter hematology and biochemistry organ function analysis.', 48.00, 20),
  ('9a2f9d29-6781-4910-819a-0e6a41c69530', 'c3333333-3333-4333-8333-333333333333', 2, 'Imported Rabies Vaccine', 'European-standard rabies vaccination including international pet passport record.', 18.00, 15),
  ('b9a58782-4c02-4a82-bf75-c5c8bf3ab441', 'c3333333-3333-4333-8333-333333333333', 3, 'Endoscopic Cat Spaying', 'Minimally invasive laparoscopy with minimal discomfort and tiny incisions.', 95.00, 60),
  ('101d6fb8-9d40-4ad5-8a03-903824bc5fd9', 'c3333333-3333-4333-8333-333333333333', 5, 'Intensive ICU Care', 'Continuous 24-hour vital sign telemetry under intensive veterinary care.', 55.00, 60),
  ('4a1425b2-4fdd-402b-a48b-416abe14a7d8', 'c3333333-3333-4333-8333-333333333333', 5, 'Emergency Oxygen Care', '24/7 critical emergency stabilization in an ICU oxygen-enriched chamber.', 78.00, 60),
  ('f0584736-1280-4bcf-a5fa-c89a1829b4b4', 'c4444444-4444-4444-8444-444444444444', 1, 'Skin Dermatology Check', 'Microscopic analysis for mites, fungal infections, and personalized treatment plans.', 15.00, 25),
  ('9418dab8-9e43-4e0f-8ccd-4662e9a0cb8a', 'c4444444-4444-4444-8444-444444444444', 1, 'General Health Checkup', 'Comprehensive clinical examination and physical condition check.', 20.00, 30),
  ('76e280bc-8f3b-433e-bb49-0cb13012c082', 'c4444444-4444-4444-8444-444444444444', 2, 'Deworming & Flea Care', 'Comprehensive oral dewormer combined with topical spot-on parasite protection.', 22.00, 15),
  ('bb4cff9c-b9ad-41cd-8af7-a546b79d74cd', 'c4444444-4444-4444-8444-444444444444', 2, '5-in-1 Puppy Vaccine', 'Core immunization protecting puppies against 5 dangerous viral diseases.', 30.00, 20),
  ('abed2a72-30eb-4192-b870-93c34dea8fa8', 'c4444444-4444-4444-8444-444444444444', 3, 'Male Dog Castration', 'Safe sterile surgical castration under continuous pulse-oximetry monitoring.', 78.00, 45),
  ('271055b9-63ac-4982-9dd3-10ece00eae89', 'c4444444-4444-4444-8444-444444444444', 4, 'Medicated Skin Bath', 'Therapeutic antiseptic bath to soothe pruritus, hot spots, and dermatitis.', 28.00, 45),
  ('83be8605-ceda-40ba-b587-72644b0ee74c', 'c5555555-5555-4555-8555-555555555555', 1, 'Periodic Health Check', 'Routine full-body physical evaluation with mobility and conditioning score.', 20.00, 30),
  ('d8775a23-96ad-472e-a34d-933d9c25f1ad', 'c5555555-5555-4555-8555-555555555555', 1, 'Periodic Health Check', 'Routine full-body physical evaluation with mobility and conditioning score.', 20.00, 30),
  ('70a174c1-a6a6-4a78-9a8a-b4218ec987e9', 'c5555555-5555-4555-8555-555555555555', 1, 'Digital X-Ray Exam', 'Dual-angle high-resolution radiographs for orthopedic and thorax diagnostics.', 42.00, 25),
  ('858e511b-a3eb-4de7-9d1f-b918b2d297c8', 'c5555555-5555-4555-8555-555555555555', 2, 'Kitten Core Vaccine', 'Essential viral immunization protocol starting from 8 weeks of age.', 42.00, 20),
  ('0c5999f8-4a11-414d-8778-6a649f01b1de', 'c5555555-5555-4555-8555-555555555555', 3, 'Orthopedic Bone Surgery', 'Advanced internal plate-and-screw fixation for bone fracture reconstruction.', 120.00, 120),
  ('78641049-d98b-43b7-a00b-8ee8176bf912', 'c5555555-5555-4555-8555-555555555555', 4, 'Hydrotherapy Bubble Spa', 'Warm jacuzzi whirlpool bath infused with soothing chamomile herbal extract.', 42.00, 75),
  ('253e26a4-3532-4803-ae67-cd4cace9ced2', 'c6666666-6666-4666-8666-666666666666', 1, 'General Health Checkup', 'Comprehensive physical exam of heart, lungs, eyes, and ears.', 20.00, 30),
  ('190def4d-6026-4f72-815f-da3ae7dc2c0a', 'c6666666-6666-4666-8666-666666666666', 1, 'General Wellness Exam', 'Clinical exam, heart and lung auscultation, eye and ear checks.', 20.00, 30),
  ('d886a0de-4299-4338-88a2-4e188fd1bb0e', 'c6666666-6666-4666-8666-666666666666', 1, 'Digital X-Ray Imaging', 'High-resolution digital radiography for bones and chest.', 45.00, 30),
  ('5b375b5f-0530-400b-9b15-3e10f40edb70', 'c6666666-6666-4666-8666-666666666666', 2, 'Rabies Booster Shot', 'Annual rabies vaccination with official health certificate.', 18.00, 15),
  ('c90d745c-eca7-4703-8445-7563256e5c81', 'c6666666-6666-4666-8666-666666666666', 2, 'Parasite & Deworming Care', 'Broad-spectrum internal deworming and topical flea treatment.', 22.00, 20),
  ('c3acc818-5517-408c-8f16-4698f5be143e', 'c6666666-6666-4666-8666-666666666666', 3, 'Dental Scaling & Polishing', 'Ultrasonic tartar removal and gentle enamel polishing.', 65.00, 45),
  ('1398b598-6ad7-4cfc-b844-11da7b4382ea', 'c7777777-7777-4777-8777-777777777777', 1, 'Clinical Diagnostics Exam', 'Holistic physical exam and preventive lifestyle recommendations.', 20.00, 30),
  ('0ce24f97-e079-4323-a528-1f23f237ceb9', 'c7777777-7777-4777-8777-777777777777', 1, 'General Health Checkup', 'Comprehensive physical exam of heart, lungs, eyes, and ears.', 20.00, 30),
  ('ab362cca-7191-4c98-9eb0-ddb669c980b9', 'c7777777-7777-4777-8777-777777777777', 1, 'Digital X-Ray Imaging', 'High-resolution digital radiography for bones and chest.', 45.00, 30),
  ('6ecf45d9-6e6b-428a-988a-19a6bf6763a7', 'c7777777-7777-4777-8777-777777777777', 2, 'Rabies Booster Shot', 'Annual rabies vaccination with official health certificate.', 18.00, 15),
  ('f37f575b-2f12-4efd-8e3a-2ff0fe1f4cb5', 'c7777777-7777-4777-8777-777777777777', 2, 'Parasite & Deworming Care', 'Broad-spectrum internal deworming and topical flea treatment.', 22.00, 20),
  ('510a64ae-5cff-4ec7-934d-72a12b5a67b1', 'c7777777-7777-4777-8777-777777777777', 3, 'Dental Scaling & Polishing', 'Ultrasonic tartar removal and gentle enamel polishing.', 65.00, 45),
  ('61a075a6-3b15-4915-b7ba-b466ea39a8b5', 'c8888888-8888-4888-8888-888888888888', 1, 'General Health Checkup', 'Comprehensive physical exam of heart, lungs, eyes, and ears.', 20.00, 30),
  ('3a68a45d-6bca-4b29-bc28-c095213a1323', 'c8888888-8888-4888-8888-888888888888', 1, 'Student Discount Checkup', 'Comprehensive general health checkup with university community discount.', 20.00, 30),
  ('5027e4d8-dcc4-46be-a300-e9130b16a228', 'c8888888-8888-4888-8888-888888888888', 1, 'Digital X-Ray Imaging', 'High-resolution digital radiography for bones and chest.', 45.00, 30),
  ('a23486c8-63a0-4d88-84c4-acebe926a742', 'c8888888-8888-4888-8888-888888888888', 2, 'Rabies Booster Shot', 'Annual rabies vaccination with official health certificate.', 18.00, 15),
  ('b0a28ee9-e0da-46f0-ac61-75794872ef77', 'c8888888-8888-4888-8888-888888888888', 2, 'Parasite & Deworming Care', 'Broad-spectrum internal deworming and topical flea treatment.', 22.00, 20),
  ('f062a783-ab58-4ced-918d-2e784901194d', 'c8888888-8888-4888-8888-888888888888', 3, 'Dental Scaling & Polishing', 'Ultrasonic tartar removal and gentle enamel polishing.', 65.00, 45),
  ('1ea0627a-f7fd-49b8-9be3-4e55ed21c875', 'c9999999-9999-4999-8999-999999999999', 1, 'General Health Checkup', 'Comprehensive physical exam of heart, lungs, eyes, and ears.', 20.00, 30),
  ('f25c0982-d010-4297-9a45-237857000e14', 'c9999999-9999-4999-8999-999999999999', 1, 'Digital X-Ray Imaging', 'High-resolution digital radiography for bones and chest.', 45.00, 30),
  ('2d4281c0-6beb-4d8c-9851-51cb03447abd', 'c9999999-9999-4999-8999-999999999999', 2, 'Rabies Booster Shot', 'Annual rabies vaccination with official health certificate.', 18.00, 15),
  ('7f3561e6-60a0-48e7-a45c-6a9b62485e85', 'c9999999-9999-4999-8999-999999999999', 2, 'Parasite & Deworming Care', 'Broad-spectrum internal deworming and topical flea treatment.', 22.00, 20),
  ('ff83cef4-b526-4af2-b805-87ff519b3bfd', 'c9999999-9999-4999-8999-999999999999', 3, 'Dental Scaling & Polishing', 'Ultrasonic tartar removal and gentle enamel polishing.', 65.00, 45),
  ('213b2700-3e5e-4510-95e8-58d4ed79e651', 'c9999999-9999-4999-8999-999999999999', 4, 'Full Pet Grooming', 'Bath, blow dry, ear cleaning, nail trim, and coat styling.', 32.00, 60),
  ('5eaf3c9b-7c89-4385-84ff-1f3bc83c1cfc', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 1, 'General Health Checkup', 'Comprehensive physical exam of heart, lungs, eyes, and ears.', 20.00, 30),
  ('03d0425b-2851-4e7e-bd73-519087f166cc', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 1, 'Digital X-Ray Imaging', 'High-resolution digital radiography for bones and chest.', 45.00, 30),
  ('73becef2-fe85-4dc7-a5c2-d848ef5a2481', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 2, 'Rabies Booster Shot', 'Annual rabies vaccination with official health certificate.', 18.00, 15),
  ('85766d65-e6f2-4a7b-b3a1-49d1abf06ad8', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 2, 'Parasite & Deworming Care', 'Broad-spectrum internal deworming and topical flea treatment.', 22.00, 20),
  ('0d62b2f0-29ad-4ef3-9541-c8c0f8f02c2e', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 3, 'Dental Scaling & Polishing', 'Ultrasonic tartar removal and gentle enamel polishing.', 65.00, 45),
  ('81cc0f0e-4983-481c-860d-8cc1bb814b15', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 4, 'Full Pet Grooming', 'Bath, blow dry, ear cleaning, nail trim, and coat styling.', 32.00, 60)
ON CONFLICT (id) DO UPDATE SET
  category_id = EXCLUDED.category_id,
  name = EXCLUDED.name,
  description = EXCLUDED.description,
  price = EXCLUDED.price,
  duration_minutes = EXCLUDED.duration_minutes;

-- ====================================================================
-- MỤC 5: ĐẶT LỊCH HẸN & QUẢN LÝ LỊCH HẸN (APPOINTMENTS)
-- ====================================================================

-- 1. Bổ sung cột giờ nghỉ trưa cho clinic_opening_hours
ALTER TABLE clinic_opening_hours ADD COLUMN IF NOT EXISTS break_start TIME;
ALTER TABLE clinic_opening_hours ADD COLUMN IF NOT EXISTS break_end TIME;

-- Cập nhật giờ nghỉ trưa ngày thường và giờ mở cửa Thứ 7 cho phòng khám mẫu
UPDATE clinic_opening_hours
SET break_start = '12:00:00', break_end = '13:30:00'
WHERE clinic_id = 'c1111111-1111-4111-8111-111111111111' AND day_of_week BETWEEN 1 AND 5;

UPDATE clinic_opening_hours
SET open_time = '08:30:00', close_time = '17:00:00', break_start = '12:00:00', break_end = '13:00:00', is_closed = false
WHERE clinic_id = 'c1111111-1111-4111-8111-111111111111' AND day_of_week = 6;

UPDATE clinic_opening_hours
SET break_start = '12:00:00', break_end = '13:00:00'
WHERE clinic_id = 'c2222222-2222-4222-8222-222222222222' AND day_of_week BETWEEN 1 AND 5;

UPDATE clinic_opening_hours
SET open_time = '08:30:00', close_time = '18:00:00', break_start = '12:00:00', break_end = '13:00:00', is_closed = false
WHERE clinic_id = 'c2222222-2222-4222-8222-222222222222' AND day_of_week = 6;

UPDATE clinic_opening_hours
SET break_start = '12:00:00', break_end = '13:30:00'
WHERE clinic_id = 'c4444444-4444-4444-8444-444444444444' AND day_of_week BETWEEN 1 AND 5;

UPDATE clinic_opening_hours
SET open_time = '08:00:00', close_time = '16:30:00', break_start = '12:00:00', break_end = '13:00:00', is_closed = false
WHERE clinic_id = 'c4444444-4444-4444-8444-444444444444' AND day_of_week = 6;

UPDATE clinic_opening_hours
SET break_start = '12:00:00', break_end = '13:30:00'
WHERE clinic_id = 'c5555555-5555-4555-8555-555555555555' AND day_of_week BETWEEN 1 AND 5;

UPDATE clinic_opening_hours
SET open_time = '08:30:00', close_time = '17:00:00', break_start = '12:00:00', break_end = '13:00:00', is_closed = false
WHERE clinic_id = 'c5555555-5555-4555-8555-555555555555' AND day_of_week = 6;

-- 2. Bảng appointments
CREATE TABLE IF NOT EXISTS appointments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_code VARCHAR(30) NOT NULL UNIQUE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    pet_id UUID NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    clinic_id UUID NOT NULL REFERENCES clinics(id) ON DELETE CASCADE,
    service_id UUID NOT NULL REFERENCES clinic_services(id) ON DELETE CASCADE,
    appointment_date DATE NOT NULL,
    appointment_time VARCHAR(10) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED')),
    total_price NUMERIC(12, 2) NOT NULL DEFAULT 0,
    payment_method VARCHAR(50) NOT NULL DEFAULT 'MoMo Wallet',
    payment_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    transaction_id VARCHAR(100),
    refund_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    refund_method VARCHAR(50),
    cancel_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Chỉ mục tối ưu cho appointments
CREATE INDEX IF NOT EXISTS idx_appointments_user_date ON appointments (user_id, appointment_date, appointment_time);
CREATE INDEX IF NOT EXISTS idx_appointments_clinic_date ON appointments (clinic_id, appointment_date);
CREATE INDEX IF NOT EXISTS idx_appointments_status ON appointments (user_id, status);

-- 3. Seed Appointments mẫu cho user test (pvnhathuy202@gmail.com)
INSERT INTO appointments (
  id, booking_code, user_id, pet_id, clinic_id, service_id,
  appointment_date, appointment_time, status, total_price, payment_method, cancel_reason, created_at
)
SELECT
  'b1111111-1111-4111-8111-111111111111',
  '#PT-8832',
  u.id,
  'd1111111-1111-4111-8111-111111111111',
  'c1111111-1111-4111-8111-111111111111',
  'a6ed6544-4e5c-44e1-b41e-3adad7fce8fe',
  (CURRENT_DATE + INTERVAL '3 days')::date,
  '10:00',
  'CONFIRMED',
  150000.00,
  'MoMo Wallet',
  NULL,
  NOW()
FROM users u WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO appointments (
  id, booking_code, user_id, pet_id, clinic_id, service_id,
  appointment_date, appointment_time, status, total_price, payment_method, cancel_reason, created_at
)
SELECT
  'b2222222-2222-4222-8222-222222222222',
  '#PT-5419',
  u.id,
  'd2222222-2222-4222-8222-222222222222',
  'c2222222-2222-4222-8222-222222222222',
  '8582f64e-5615-4f09-ab63-f97b16ef2fa1',
  (CURRENT_DATE - INTERVAL '10 days')::date,
  '14:30',
  'COMPLETED',
  350000.00,
  'ZaloPay',
  NULL,
  NOW() - INTERVAL '10 days'
FROM users u WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO appointments (
  id, booking_code, user_id, pet_id, clinic_id, service_id,
  appointment_date, appointment_time, status, total_price, payment_method, cancel_reason, created_at
)
SELECT
  'b3333333-3333-4333-8333-333333333333',
  '#PT-2104',
  u.id,
  'd1111111-1111-4111-8111-111111111111',
  'c1111111-1111-4111-8111-111111111111',
  '3f35f432-6ced-4cf1-a2eb-69c39338121e',
  (CURRENT_DATE - INTERVAL '20 days')::date,
  '09:00',
  'CANCELLED',
  220000.00,
  'MoMo Wallet',
  'Bận việc đột xuất không thể đưa thú cưng đi khám đúng hẹn',
  NOW() - INTERVAL '20 days'
FROM users u WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

-- 3b. Ba lịch COMPLETED của Buddy - khớp chính xác 3 medical_records (OFFSET 0/1/2)
INSERT INTO appointments (
  id, booking_code, user_id, pet_id, clinic_id, service_id,
  appointment_date, appointment_time, status, total_price, payment_method, payment_status, created_at
)
SELECT
  'b4444444-4444-4444-8444-444444444444', '#PT-7701', u.id,
  'd1111111-1111-4111-8111-111111111111', 'c1111111-1111-4111-8111-111111111111',
  'a6ed6544-4e5c-44e1-b41e-3adad7fce8fe',
  (CURRENT_DATE - INTERVAL '12 days')::date, '10:00', 'COMPLETED', 150000.00, 'MoMo Wallet', 'PAID',
  NOW() - INTERVAL '12 days'
FROM users u WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO appointments (
  id, booking_code, user_id, pet_id, clinic_id, service_id,
  appointment_date, appointment_time, status, total_price, payment_method, payment_status, created_at
)
SELECT
  'b5555555-5555-4555-8555-555555555555', '#PT-7702', u.id,
  'd1111111-1111-4111-8111-111111111111', 'c4444444-4444-4444-8444-444444444444',
  'f0584736-1280-4bcf-a5fa-c89a1829b4b4',
  (CURRENT_DATE - INTERVAL '30 days')::date, '11:00', 'COMPLETED', 200000.00, 'ZaloPay', 'PAID',
  NOW() - INTERVAL '30 days'
FROM users u WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO appointments (
  id, booking_code, user_id, pet_id, clinic_id, service_id,
  appointment_date, appointment_time, status, total_price, payment_method, payment_status, created_at
)
SELECT
  'b6666666-6666-4666-8666-666666666666', '#PT-7703', u.id,
  'd1111111-1111-4111-8111-111111111111', 'c6666666-6666-4666-8666-666666666666',
  '253e26a4-3532-4803-ae67-cd4cace9ced2',
  (CURRENT_DATE - INTERVAL '55 days')::date, '09:30', 'COMPLETED', 180000.00, 'MoMo Wallet', 'PAID',
  NOW() - INTERVAL '55 days'
FROM users u WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

-- 3c. 30 lịch COMPLETED tương ứng với 30 clinic_reviews (mỗi review 1 appointment)
INSERT INTO appointments (
  id, booking_code, user_id, pet_id, clinic_id, service_id,
  appointment_date, appointment_time, status, total_price, payment_method, payment_status, created_at
)
SELECT
  v.appt_id,
  v.code,
  v.user_id,
  CASE WHEN v.user_id = '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid
       THEN 'e1111111-1111-4111-8111-111111111111'::uuid
       ELSE 'e2222222-2222-4222-8222-222222222222'::uuid END,
  v.clinic_id,
  (SELECT cs.id FROM clinic_services cs WHERE cs.clinic_id = v.clinic_id ORDER BY cs.id LIMIT 1),
  (CURRENT_DATE - v.days_ago)::date,
  '09:00',
  'COMPLETED',
  20.00,
  'MoMo Wallet',
  'PAID',
  NOW() - (v.days_ago::text || ' days')::interval
FROM (VALUES
  ('1156ccb5-4d13-47b3-9578-9a29129c560d'::uuid, 'BKR0001', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c1111111-1111-4111-8111-111111111111'::uuid, 6),
  ('93985158-f4b8-426b-8cd5-a7d2757e32e7'::uuid, 'BKR0002', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c1111111-1111-4111-8111-111111111111'::uuid, 7),
  ('3b8c8953-6596-4b85-8c85-5bb9e31f482e'::uuid, 'BKR0003', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c1111111-1111-4111-8111-111111111111'::uuid, 8),
  ('d36eacbf-e01d-497c-8941-635246115a2e'::uuid, 'BKR0004', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c2222222-2222-4222-8222-222222222222'::uuid, 9),
  ('a06cc318-402e-4117-944f-d0aaeee3a143'::uuid, 'BKR0005', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c2222222-2222-4222-8222-222222222222'::uuid, 10),
  ('e42d8244-bb59-4543-a418-87eabed2a666'::uuid, 'BKR0006', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c2222222-2222-4222-8222-222222222222'::uuid, 11),
  ('d44966a3-dbff-496f-b11b-2909c22ae43f'::uuid, 'BKR0007', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c3333333-3333-4333-8333-333333333333'::uuid, 12),
  ('b7a22c24-f291-4e18-8686-887e986005b8'::uuid, 'BKR0008', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c3333333-3333-4333-8333-333333333333'::uuid, 13),
  ('eae81ffe-cea1-4544-a931-a694548e0211'::uuid, 'BKR0009', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c3333333-3333-4333-8333-333333333333'::uuid, 14),
  ('038881c8-03c0-4b6d-816b-44ad7ae8f105'::uuid, 'BKR0010', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c4444444-4444-4444-8444-444444444444'::uuid, 15),
  ('dc91865a-b306-4d63-8681-3c674e8e41a7'::uuid, 'BKR0011', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c4444444-4444-4444-8444-444444444444'::uuid, 16),
  ('91e3753c-1401-46d1-98cc-771f0614a811'::uuid, 'BKR0012', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c4444444-4444-4444-8444-444444444444'::uuid, 17),
  ('f88603a1-0884-4fed-a72c-30862a6ee68f'::uuid, 'BKR0013', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c5555555-5555-4555-8555-555555555555'::uuid, 18),
  ('cec18f0b-7144-4e60-8237-85b99871404e'::uuid, 'BKR0014', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c5555555-5555-4555-8555-555555555555'::uuid, 19),
  ('cfe087df-5711-4036-954f-7f676b432e19'::uuid, 'BKR0015', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c5555555-5555-4555-8555-555555555555'::uuid, 20),
  ('9a1d5b15-1d37-42d0-9a6e-076defc567a3'::uuid, 'BKR0016', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c6666666-6666-4666-8666-666666666666'::uuid, 21),
  ('435b9f58-c7c1-43b0-865e-3c4b2f1f0cfb'::uuid, 'BKR0017', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c6666666-6666-4666-8666-666666666666'::uuid, 22),
  ('69cb1d00-14e5-4225-8b2d-b7753c30c63f'::uuid, 'BKR0018', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c6666666-6666-4666-8666-666666666666'::uuid, 23),
  ('a8e6feea-faa2-42b2-9b40-b28c6396e9ff'::uuid, 'BKR0019', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c7777777-7777-4777-8777-777777777777'::uuid, 24),
  ('ce7e1dd0-a0e7-4a30-981d-83dbd313b0b0'::uuid, 'BKR0020', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c7777777-7777-4777-8777-777777777777'::uuid, 25),
  ('5d804b08-8b55-400b-ab8e-ecfd1772d541'::uuid, 'BKR0021', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c7777777-7777-4777-8777-777777777777'::uuid, 26),
  ('b6e37943-ca73-4544-8847-790c56dfbb27'::uuid, 'BKR0022', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c8888888-8888-4888-8888-888888888888'::uuid, 27),
  ('c6837729-9602-4d49-af38-a692e217cc7d'::uuid, 'BKR0023', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c8888888-8888-4888-8888-888888888888'::uuid, 28),
  ('daadc687-63eb-4f34-970b-0bb0fa5f5d75'::uuid, 'BKR0024', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c8888888-8888-4888-8888-888888888888'::uuid, 29),
  ('929f4b59-0ce1-416d-b61c-39127a95eac6'::uuid, 'BKR0025', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c9999999-9999-4999-8999-999999999999'::uuid, 30),
  ('2eada2b3-95f8-4781-a567-76bbc5908f83'::uuid, 'BKR0026', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'c9999999-9999-4999-8999-999999999999'::uuid, 31),
  ('6e060de3-d0b8-400f-bb5d-55f687b918ba'::uuid, 'BKR0027', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'c9999999-9999-4999-8999-999999999999'::uuid, 32),
  ('c5879015-db30-49e7-a0ed-3eba9ab32b78'::uuid, 'BKR0028', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'::uuid, 33),
  ('c6f7cc31-0535-4b42-aa2c-eac3e0b2a94b'::uuid, 'BKR0029', '9bbb5e27-64a3-4285-8792-dd20e79adbdc'::uuid, 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'::uuid, 34),
  ('6820148f-fb35-40c8-8d23-14ff6551c406'::uuid, 'BKR0030', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d'::uuid, 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'::uuid, 35)
) AS v(appt_id, code, user_id, clinic_id, days_ago)
ON CONFLICT (id) DO NOTHING;

-- 4. Bảng clinic_reviews (Đánh giá phòng khám)
CREATE TABLE IF NOT EXISTS clinic_reviews (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    appointment_id UUID NOT NULL UNIQUE REFERENCES appointments(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    clinic_id UUID NOT NULL REFERENCES clinics(id) ON DELETE CASCADE,
    rating INT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment TEXT,
    tags JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Chỉ mục tối ưu cho clinic_reviews
CREATE INDEX IF NOT EXISTS idx_clinic_reviews_clinic ON clinic_reviews (clinic_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_clinic_reviews_user ON clinic_reviews (user_id);
CREATE INDEX IF NOT EXISTS idx_clinic_reviews_appointment ON clinic_reviews (appointment_id);

-- Seed data: Clinic Reviews (English, synced with clinics.rating & clinics.review_count)
INSERT INTO clinic_reviews (id, appointment_id, user_id, clinic_id, rating, comment, tags) VALUES
  ('f28fd6e3-bfd9-40bf-8c22-eaa3f3efecab', '1156ccb5-4d13-47b3-9578-9a29129c560d', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c1111111-1111-4111-8111-111111111111', 2, 'A bit disappointed with the wait time.', '[]'::jsonb),
  ('d90abe84-03e3-4bd9-abf9-c9ec1cc72ebb', '93985158-f4b8-426b-8cd5-a7d2757e32e7', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c1111111-1111-4111-8111-111111111111', 5, 'Clean clinic, gentle veterinarians, and clear treatment explanations.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('ecbc6f79-c5d0-4708-94a5-6dedcbb493db', '3b8c8953-6596-4b85-8c85-5bb9e31f482e', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c1111111-1111-4111-8111-111111111111', 5, 'Quick check-in and very attentive care for my dog.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('a1fe0565-5409-4f58-93de-748890309717', 'd36eacbf-e01d-497c-8941-635246115a2e', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c2222222-2222-4222-8222-222222222222', 5, 'The veterinarians were very caring and attentive with my pet! Highly recommended!', '["Expert Vets","Friendly Staff","Clean Facility"]'::jsonb),
  ('f6088076-814a-40e7-95ed-1d9236c93ce6', 'a06cc318-402e-4117-944f-d0aaeee3a143', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c2222222-2222-4222-8222-222222222222', 4, 'Friendly staff and reasonable pricing. Slightly busy on weekends.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('c66d34a5-e101-4461-8c64-e8b2832e0b12', 'e42d8244-bb59-4543-a418-87eabed2a666', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c2222222-2222-4222-8222-222222222222', 5, 'Quick check-in and very attentive care for my dog.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('8cfa5207-d281-4a2c-8a3c-b94cbeabcc26', 'd44966a3-dbff-496f-b11b-2909c22ae43f', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c3333333-3333-4333-8333-333333333333', 4, 'Friendly staff and reasonable pricing. Slightly busy on weekends.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('27b478c7-368b-4c09-a009-659b6b5fbc2f', 'b7a22c24-f291-4e18-8686-887e986005b8', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c3333333-3333-4333-8333-333333333333', 5, 'Modern equipment and smooth online booking experience.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('7ec26bc2-421d-45fe-a072-620ab55c8149', 'eae81ffe-cea1-4544-a931-a694548e0211', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c3333333-3333-4333-8333-333333333333', 5, 'Clean clinic, gentle veterinarians, and clear treatment explanations.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('09005f98-09b7-4f0b-b100-bfb67955cca4', '038881c8-03c0-4b6d-816b-44ad7ae8f105', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c4444444-4444-4444-8444-444444444444', 1, 'Unsatisfactory experience.', '[]'::jsonb),
  ('192b47a3-73db-4d33-a211-2c724af535da', 'dc91865a-b306-4d63-8681-3c674e8e41a7', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c4444444-4444-4444-8444-444444444444', 5, 'Modern equipment and smooth online booking experience.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('57bdc446-e7e7-4ff5-94e5-46992850ad36', '91e3753c-1401-46d1-98cc-771f0614a811', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c4444444-4444-4444-8444-444444444444', 5, 'Clean clinic, gentle veterinarians, and clear treatment explanations.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('f45dd220-c3c3-4502-9dba-faac9790a6be', 'f88603a1-0884-4fed-a72c-30862a6ee68f', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c5555555-5555-4555-8555-555555555555', 4, 'Friendly staff and reasonable pricing. Slightly busy on weekends.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('9bcbbe90-fe92-4d5a-add1-14d36da774e4', 'cec18f0b-7144-4e60-8237-85b99871404e', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c5555555-5555-4555-8555-555555555555', 5, 'Clean clinic, gentle veterinarians, and clear treatment explanations.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('64be4cd8-b535-49cf-b1db-df26bf1e92ee', 'cfe087df-5711-4036-954f-7f676b432e19', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c5555555-5555-4555-8555-555555555555', 5, 'Quick check-in and very attentive care for my dog.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('874cbd43-9d8b-4d56-b3c8-be48ff44a0a0', '9a1d5b15-1d37-42d0-9a6e-076defc567a3', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c6666666-6666-4666-8666-666666666666', 5, 'Quick check-in and very attentive care for my dog.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('a6b48aec-6839-4c14-8853-5960229df00d', '435b9f58-c7c1-43b0-865e-3c4b2f1f0cfb', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c6666666-6666-4666-8666-666666666666', 4, 'Friendly staff and reasonable pricing. Slightly busy on weekends.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('43eec8ff-2ab8-41ac-8d0c-21c8f44aa272', '69cb1d00-14e5-4225-8b2d-b7753c30c63f', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c6666666-6666-4666-8666-666666666666', 5, 'Modern equipment and smooth online booking experience.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('f7f6993c-9189-426e-84f2-e46096c6fe1c', 'a8e6feea-faa2-42b2-9b40-b28c6396e9ff', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c7777777-7777-4777-8777-777777777777', 4, 'Friendly staff and reasonable pricing. Slightly busy on weekends.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('4cad9254-d669-48dd-bea8-cf9630ba3215', 'ce7e1dd0-a0e7-4a30-981d-83dbd313b0b0', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c7777777-7777-4777-8777-777777777777', 5, 'Modern equipment and smooth online booking experience.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('f28b96b6-09d1-4d26-a488-a983282e4688', '5d804b08-8b55-400b-ab8e-ecfd1772d541', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c7777777-7777-4777-8777-777777777777', 5, 'Clean clinic, gentle veterinarians, and clear treatment explanations.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('aa6ec168-36a6-479c-8300-2d929002d2c8', 'b6e37943-ca73-4544-8847-790c56dfbb27', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c8888888-8888-4888-8888-888888888888', 5, 'Modern equipment and smooth online booking experience.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('0081b4a2-1034-454b-8408-8149eb43b990', 'c6837729-9602-4d49-af38-a692e217cc7d', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c8888888-8888-4888-8888-888888888888', 5, 'Clean clinic, gentle veterinarians, and clear treatment explanations.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('78ab3e67-d296-4a76-b56b-ae4908396e0a', 'daadc687-63eb-4f34-970b-0bb0fa5f5d75', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c8888888-8888-4888-8888-888888888888', 5, 'Quick check-in and very attentive care for my dog.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('44d834a2-562d-42ec-bfd5-f99d53f1c0b6', '929f4b59-0ce1-416d-b61c-39127a95eac6', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c9999999-9999-4999-8999-999999999999', 5, 'Clean clinic, gentle veterinarians, and clear treatment explanations.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('be01e163-35ac-4ff0-bf45-63f62026b077', '2eada2b3-95f8-4781-a567-76bbc5908f83', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'c9999999-9999-4999-8999-999999999999', 5, 'Quick check-in and very attentive care for my dog.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('f145ae95-7249-4ccc-a071-1de8481874af', '6e060de3-d0b8-400f-bb5d-55f687b918ba', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'c9999999-9999-4999-8999-999999999999', 4, 'Friendly staff and reasonable pricing. Slightly busy on weekends.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('a7905bef-8dad-42dc-a2f4-9e71f9ff6b53', 'c5879015-db30-49e7-a0ed-3eba9ab32b78', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 5, 'Quick check-in and very attentive care for my dog.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('a8f82c0a-9080-4052-9da9-1d9b3c0b25f7', 'c6f7cc31-0535-4b42-aa2c-eac3e0b2a94b', '9bbb5e27-64a3-4285-8792-dd20e79adbdc', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 4, 'Friendly staff and reasonable pricing. Slightly busy on weekends.', '["Friendly Staff","Clean Facility"]'::jsonb),
  ('d552bd3d-73be-46a5-af9e-6e13472f84b6', '6820148f-fb35-40c8-8d23-14ff6551c406', '23ebf768-c2ca-4493-bdc5-5e3ab09a9b0d', 'caaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa', 5, 'Modern equipment and smooth online booking experience.', '["Friendly Staff","Clean Facility"]'::jsonb)
ON CONFLICT (id) DO UPDATE SET
  rating = EXCLUDED.rating,
  comment = EXCLUDED.comment,
  tags = EXCLUDED.tags;

-- ==========================================================
-- MỤC 6: HEALTH MODULE - Medical history, examinations,
-- diagnoses, medications, attachments and vaccination records.
-- This section is idempotent and safe to rerun on an initialized database.
-- ==========================================================

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'health_record_type_enum') THEN
    CREATE TYPE health_record_type_enum AS ENUM ('CHECKUP', 'VACCINATION', 'TREATMENT', 'EMERGENCY');
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'vaccination_status_enum') THEN
    CREATE TYPE vaccination_status_enum AS ENUM ('Completed', 'Upcoming', 'Overdue');
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'attachment_owner_enum') THEN
    CREATE TYPE attachment_owner_enum AS ENUM ('EXAMINATION', 'MEDICATION', 'DIAGNOSIS');
  END IF;
END $$;

CREATE TABLE IF NOT EXISTS medical_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pet_id UUID NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    appointment_id UUID UNIQUE REFERENCES appointments(id) ON DELETE SET NULL,
    clinic_id UUID REFERENCES clinics(id) ON DELETE SET NULL,
    record_type health_record_type_enum NOT NULL DEFAULT 'CHECKUP',
    visit_date DATE NOT NULL,
    treatment TEXT NOT NULL,
    notes TEXT,
    attending_vet VARCHAR(100),
    diagnosis VARCHAR(255) NULL,
    condition_status VARCHAR(50) NULL,
    test_notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Web Admin columns (idempotent for databases created before this change)
ALTER TABLE medical_records ADD COLUMN IF NOT EXISTS diagnosis VARCHAR(255) NULL;
ALTER TABLE medical_records ADD COLUMN IF NOT EXISTS condition_status VARCHAR(50) NULL;
ALTER TABLE medical_records ADD COLUMN IF NOT EXISTS test_notes TEXT;

CREATE INDEX IF NOT EXISTS idx_medical_records_pet_date ON medical_records (pet_id, visit_date DESC);
CREATE INDEX IF NOT EXISTS idx_medical_records_clinic ON medical_records (clinic_id);

CREATE TABLE IF NOT EXISTS examinations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    record_id UUID NOT NULL REFERENCES medical_records(id) ON DELETE CASCADE,
    test_name VARCHAR(150) NOT NULL,
    test_type VARCHAR(100),
    test_date DATE NOT NULL,
    result_summary TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_examinations_record ON examinations (record_id, test_date);

CREATE TABLE IF NOT EXISTS final_diagnoses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    record_id UUID NOT NULL UNIQUE REFERENCES medical_records(id) ON DELETE CASCADE,
    diagnosis TEXT NOT NULL,
    notes TEXT,
    doctor_name VARCHAR(100),
    diagnosis_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS medications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    record_id UUID NOT NULL REFERENCES medical_records(id) ON DELETE CASCADE,
    medication_name VARCHAR(150) NOT NULL,
    dosage VARCHAR(100),
    frequency VARCHAR(100),
    duration_days INT,
    instructions TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_medications_record ON medications (record_id);

CREATE TABLE IF NOT EXISTS attachments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    record_id UUID NOT NULL REFERENCES medical_records(id) ON DELETE CASCADE,
    owner_type attachment_owner_enum NOT NULL,
    owner_id UUID NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_url TEXT NOT NULL,
    file_type VARCHAR(10) NOT NULL CHECK (file_type IN ('pdf', 'jpg', 'jpeg', 'png')),
    mime_type VARCHAR(100),
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_attachments_owner ON attachments (record_id, owner_type, owner_id);

CREATE TABLE IF NOT EXISTS vaccinations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pet_id UUID NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    vaccine_name VARCHAR(150) NOT NULL,
    vaccination_date DATE NOT NULL,
    next_due_date DATE,
    status vaccination_status_enum NOT NULL,
    dose_number VARCHAR(20),
    clinic_id UUID REFERENCES clinics(id) ON DELETE SET NULL,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_vaccinations_pet_date ON vaccinations (pet_id, vaccination_date DESC);

-- Seed medical history from completed appointments of the test account (English content)
INSERT INTO medical_records (id, pet_id, appointment_id, clinic_id, record_type, visit_date, treatment, notes, attending_vet)
SELECT '10000000-0000-4000-8000-000000000001'::uuid, p.id, a.id, a.clinic_id, 'CHECKUP'::health_record_type_enum,
       a.appointment_date,
       'Oral antibiotics for 7 days, daily wound cleaning, and a follow-up review',
       'Mild skin irritation on the back; the owner reported scratching for three days. The condition improved after treatment.',
       'Dr. Sophie Nguyen'
FROM users u
JOIN pets p ON p.user_id = u.id AND p.name = 'Buddy' AND p.deleted_at IS NULL
JOIN appointments a ON a.pet_id = p.id AND a.status = 'COMPLETED'
WHERE u.email = 'pvnhathuy202@gmail.com'
ORDER BY a.appointment_date DESC, a.id
OFFSET 0 LIMIT 1
ON CONFLICT (id) DO NOTHING;

INSERT INTO medical_records (id, pet_id, appointment_id, clinic_id, record_type, visit_date, treatment, notes, attending_vet)
SELECT '10000000-0000-4000-8000-000000000002'::uuid, p.id, a.id, a.clinic_id, 'TREATMENT'::health_record_type_enum,
       a.appointment_date,
       'Dietary adjustment with omega-3 supplements and a medicated shampoo twice a week',
       'Seasonal dermatitis was diagnosed. No fever and appetite remained normal.',
       'Dr. Michael Tran'
FROM users u
JOIN pets p ON p.user_id = u.id AND p.name = 'Buddy' AND p.deleted_at IS NULL
JOIN appointments a ON a.pet_id = p.id AND a.status = 'COMPLETED'
WHERE u.email = 'pvnhathuy202@gmail.com'
ORDER BY a.appointment_date DESC, a.id
OFFSET 1 LIMIT 1
ON CONFLICT (id) DO NOTHING;

INSERT INTO medical_records (id, pet_id, appointment_id, clinic_id, record_type, visit_date, treatment, notes, attending_vet)
SELECT '10000000-0000-4000-8000-000000000003'::uuid, p.id, a.id, a.clinic_id, 'CHECKUP'::health_record_type_enum,
       a.appointment_date,
       'Rest, joint supplements, and a recheck in two weeks',
       'Routine senior wellness examination. Mild stiffness observed in the hind legs.',
       'Dr. Emily Pham'
FROM users u
JOIN pets p ON p.user_id = u.id AND p.name = 'Buddy' AND p.deleted_at IS NULL
JOIN appointments a ON a.pet_id = p.id AND a.status = 'COMPLETED'
WHERE u.email = 'pvnhathuy202@gmail.com'
ORDER BY a.appointment_date DESC, a.id
OFFSET 2 LIMIT 1
ON CONFLICT (id) DO NOTHING;

INSERT INTO medical_records (id, pet_id, appointment_id, clinic_id, record_type, visit_date, treatment, notes, attending_vet)
SELECT '10000000-0000-4000-8000-000000000004'::uuid, p.id, NULL::uuid,
       (SELECT id FROM clinics WHERE name = 'PetPro Clinic Phu Nhuan' LIMIT 1),
       'CHECKUP'::health_record_type_enum, (CURRENT_DATE - INTERVAL '14 days')::date,
       'Five-day course of metronidazole and a probiotic supplement',
       'Short episode of soft stool. No dehydration and normal energy level.',
       'Dr. Laura Nguyen'
FROM users u
JOIN pets p ON p.user_id = u.id AND p.name = 'Whisker' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO medical_records (id, pet_id, appointment_id, clinic_id, record_type, visit_date, treatment, notes, attending_vet)
SELECT '10000000-0000-4000-8000-000000000005'::uuid, p.id, NULL::uuid,
       (SELECT id FROM clinics WHERE name = 'Saigon Pet Care Center District 7' LIMIT 1),
       'TREATMENT'::health_record_type_enum, (CURRENT_DATE - INTERVAL '45 days')::date,
       'Dental cleaning and daily tooth brushing at home',
       'Mild tartar buildup was found during the annual wellness visit.',
       'Dr. Daniel Vo'
FROM users u
JOIN pets p ON p.user_id = u.id AND p.name = 'Whisker' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

-- Examinations with downloadable test results
INSERT INTO examinations (id, record_id, test_name, test_type, test_date, result_summary) VALUES
  ('20000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000001', 'Complete Blood Count', 'Laboratory', CURRENT_DATE - INTERVAL '12 days', 'All values within the normal reference range.'),
  ('20000000-0000-4000-8000-000000000002', '10000000-0000-4000-8000-000000000001', 'Skin Cytology', 'Microscopy', CURRENT_DATE - INTERVAL '12 days', 'Small number of cocci; no signs of fungal infection.'),
  ('20000000-0000-4000-8000-000000000003', '10000000-0000-4000-8000-000000000002', 'Biochemistry Panel', 'Laboratory', CURRENT_DATE - INTERVAL '30 days', 'Liver and kidney values are normal.'),
  ('20000000-0000-4000-8000-000000000004', '10000000-0000-4000-8000-000000000003', 'Digital Radiography', 'Imaging', CURRENT_DATE - INTERVAL '55 days', 'No fractures; mild age-related joint changes.'),
  ('20000000-0000-4000-8000-000000000005', '10000000-0000-4000-8000-000000000004', 'Feline Leukemia Virus Test', 'Laboratory', CURRENT_DATE - INTERVAL '14 days', 'Negative.'),
  ('20000000-0000-4000-8000-000000000006', '10000000-0000-4000-8000-000000000005', 'Urinalysis', 'Laboratory', CURRENT_DATE - INTERVAL '45 days', 'Specific gravity and pH are within normal limits.')
ON CONFLICT (id) DO NOTHING;

-- Final diagnoses
INSERT INTO final_diagnoses (id, record_id, diagnosis, notes, doctor_name, diagnosis_date) VALUES
  ('30000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000001', 'Mild bacterial skin infection', 'Lesion localized to the dorsal area; full recovery expected.', 'Dr. Sophie Nguyen', CURRENT_DATE - INTERVAL '12 days'),
  ('30000000-0000-4000-8000-000000000002', '10000000-0000-4000-8000-000000000002', 'Seasonal allergic dermatitis', 'Avoid known triggers and continue the medicated shampoo during humid weeks.', 'Dr. Michael Tran', CURRENT_DATE - INTERVAL '30 days'),
  ('30000000-0000-4000-8000-000000000003', '10000000-0000-4000-8000-000000000003', 'Age-related joint stiffness', 'Maintain a healthy weight and use joint supplements daily.', 'Dr. Emily Pham', CURRENT_DATE - INTERVAL '55 days'),
  ('30000000-0000-4000-8000-000000000004', '10000000-0000-4000-8000-000000000004', 'Mild gastrointestinal upset', 'Symptoms resolved after treatment; no further action needed.', 'Dr. Laura Nguyen', CURRENT_DATE - INTERVAL '14 days'),
  ('30000000-0000-4000-8000-000000000005', '10000000-0000-4000-8000-000000000005', 'Mild dental tartar accumulation', 'Annual dental cleaning recommended.', 'Dr. Daniel Vo', CURRENT_DATE - INTERVAL '45 days')
ON CONFLICT (id) DO NOTHING;

-- Medications with prescription files
INSERT INTO medications (id, record_id, medication_name, dosage, frequency, duration_days, instructions) VALUES
  ('40000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000001', 'Amoxicillin', '250 mg', 'Twice daily', 7, 'Give with food. Complete the full course.'),
  ('40000000-0000-4000-8000-000000000002', '10000000-0000-4000-8000-000000000001', 'Chlorhexidine Medicated Shampoo', 'As directed', 'Twice weekly', 14, 'Rinse thoroughly after each bath.'),
  ('40000000-0000-4000-8000-000000000003', '10000000-0000-4000-8000-000000000002', 'Omega-3 Fish Oil', '500 mg', 'Once daily', 30, 'Mix with the regular meal.'),
  ('40000000-0000-4000-8000-000000000004', '10000000-0000-4000-8000-000000000003', 'Carprofen', '75 mg', 'Once daily', 14, 'Give after food. Monitor appetite.'),
  ('40000000-0000-4000-8000-000000000005', '10000000-0000-4000-8000-000000000004', 'Metronidazole', '125 mg', 'Twice daily', 5, 'Give with food.'),
  ('40000000-0000-4000-8000-000000000006', '10000000-0000-4000-8000-000000000005', 'Dental Care Tablets', '1 tablet', 'Once daily', 30, 'Offer as a treat after brushing.')
ON CONFLICT (id) DO NOTHING;

-- Attachments (PDF and JPG files served from backend/uploads/health)
INSERT INTO attachments (id, record_id, owner_type, owner_id, file_name, file_url, file_type, mime_type) VALUES
  ('50000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000001', 'EXAMINATION', '20000000-0000-4000-8000-000000000001', 'buddy-cbc-results.pdf', '/uploads/health/buddy-cbc-results.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000002', '10000000-0000-4000-8000-000000000001', 'EXAMINATION', '20000000-0000-4000-8000-000000000002', 'buddy-skin-cytology.jpg', '/uploads/health/buddy-skin-cytology.jpg', 'jpg', 'image/jpeg'),
  ('50000000-0000-4000-8000-000000000003', '10000000-0000-4000-8000-000000000002', 'EXAMINATION', '20000000-0000-4000-8000-000000000003', 'buddy-biochemistry.pdf', '/uploads/health/buddy-biochemistry.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000004', '10000000-0000-4000-8000-000000000003', 'EXAMINATION', '20000000-0000-4000-8000-000000000004', 'buddy-radiography.jpg', '/uploads/health/buddy-radiography.jpg', 'jpg', 'image/jpeg'),
  ('50000000-0000-4000-8000-000000000005', '10000000-0000-4000-8000-000000000004', 'EXAMINATION', '20000000-0000-4000-8000-000000000005', 'whisker-felv-test.pdf', '/uploads/health/whisker-felv-test.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000006', '10000000-0000-4000-8000-000000000005', 'EXAMINATION', '20000000-0000-4000-8000-000000000006', 'whisker-urinalysis.pdf', '/uploads/health/whisker-urinalysis.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000007', '10000000-0000-4000-8000-000000000001', 'MEDICATION', '40000000-0000-4000-8000-000000000001', 'buddy-prescription.pdf', '/uploads/health/buddy-prescription.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000008', '10000000-0000-4000-8000-000000000002', 'MEDICATION', '40000000-0000-4000-8000-000000000003', 'buddy-followup-prescription.pdf', '/uploads/health/buddy-followup-prescription.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000009', '10000000-0000-4000-8000-000000000003', 'MEDICATION', '40000000-0000-4000-8000-000000000004', 'buddy-pain-relief-prescription.pdf', '/uploads/health/buddy-pain-relief-prescription.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000010', '10000000-0000-4000-8000-000000000004', 'MEDICATION', '40000000-0000-4000-8000-000000000005', 'whisker-prescription.pdf', '/uploads/health/whisker-prescription.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000011', '10000000-0000-4000-8000-000000000005', 'MEDICATION', '40000000-0000-4000-8000-000000000006', 'whisker-dental-prescription.pdf', '/uploads/health/whisker-dental-prescription.pdf', 'pdf', 'application/pdf'),
  ('50000000-0000-4000-8000-000000000012', '10000000-0000-4000-8000-000000000001', 'DIAGNOSIS', '30000000-0000-4000-8000-000000000001', 'buddy-diagnosis-summary.pdf', '/uploads/health/buddy-diagnosis-summary.pdf', 'pdf', 'application/pdf')
ON CONFLICT (id) DO NOTHING;

-- Vaccination records (English status values)
INSERT INTO vaccinations (id, pet_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, clinic_id, notes)
SELECT '60000000-0000-4000-8000-000000000001'::uuid, p.id, 'Rabies', CURRENT_DATE - INTERVAL '200 days', CURRENT_DATE + INTERVAL '165 days', 'Completed'::vaccination_status_enum, '1', (SELECT id FROM clinics WHERE name = 'PetCare Thao Dien Animal Hospital' LIMIT 1), 'Valid for one year.'
FROM users u JOIN pets p ON p.user_id = u.id AND p.name = 'Buddy' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO vaccinations (id, pet_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, clinic_id, notes)
SELECT '60000000-0000-4000-8000-000000000002'::uuid, p.id, 'DHPP (Distemper, Hepatitis, Parvovirus, Parainfluenza)', CURRENT_DATE - INTERVAL '150 days', CURRENT_DATE + INTERVAL '215 days', 'Completed'::vaccination_status_enum, '2', (SELECT id FROM clinics WHERE name = 'Pettie Central Clinic District 1' LIMIT 1), 'Annual booster recommended.'
FROM users u JOIN pets p ON p.user_id = u.id AND p.name = 'Buddy' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO vaccinations (id, pet_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, clinic_id, notes)
SELECT '60000000-0000-4000-8000-000000000003'::uuid, p.id, 'Bordetella', CURRENT_DATE + INTERVAL '20 days', CURRENT_DATE + INTERVAL '385 days', 'Upcoming'::vaccination_status_enum, '1', (SELECT id FROM clinics WHERE name = 'PetCare Thao Dien Animal Hospital' LIMIT 1), 'Scheduled booster dose.'
FROM users u JOIN pets p ON p.user_id = u.id AND p.name = 'Buddy' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO vaccinations (id, pet_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, clinic_id, notes)
SELECT '60000000-0000-4000-8000-000000000004'::uuid, p.id, 'Leptospirosis', CURRENT_DATE - INTERVAL '400 days', CURRENT_DATE - INTERVAL '35 days', 'Overdue'::vaccination_status_enum, '1', (SELECT id FROM clinics WHERE name = 'PetPro Clinic Phu Nhuan' LIMIT 1), 'Booster is overdue; please book an appointment.'
FROM users u JOIN pets p ON p.user_id = u.id AND p.name = 'Buddy' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO vaccinations (id, pet_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, clinic_id, notes)
SELECT '60000000-0000-4000-8000-000000000005'::uuid, p.id, 'FVRCP (Feline Viral Rhinotracheitis, Calicivirus, Panleukopenia)', CURRENT_DATE - INTERVAL '240 days', CURRENT_DATE + INTERVAL '125 days', 'Completed'::vaccination_status_enum, '2', (SELECT id FROM clinics WHERE name = 'PetPro Clinic Phu Nhuan' LIMIT 1), 'Annual booster recommended.'
FROM users u JOIN pets p ON p.user_id = u.id AND p.name = 'Whisker' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO vaccinations (id, pet_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, clinic_id, notes)
SELECT '60000000-0000-4000-8000-000000000006'::uuid, p.id, 'FeLV', CURRENT_DATE + INTERVAL '35 days', CURRENT_DATE + INTERVAL '400 days', 'Upcoming'::vaccination_status_enum, '1', (SELECT id FROM clinics WHERE name = 'Saigon Pet Care Center District 7' LIMIT 1), 'First dose scheduled.'
FROM users u JOIN pets p ON p.user_id = u.id AND p.name = 'Whisker' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

INSERT INTO vaccinations (id, pet_id, vaccine_name, vaccination_date, next_due_date, status, dose_number, clinic_id, notes)
SELECT '60000000-0000-4000-8000-000000000007'::uuid, p.id, 'Rabies', CURRENT_DATE - INTERVAL '420 days', CURRENT_DATE - INTERVAL '55 days', 'Overdue'::vaccination_status_enum, '1', (SELECT id FROM clinics WHERE name = 'Pettie Central Clinic District 1' LIMIT 1), 'Booster is overdue; please book an appointment.'
FROM users u JOIN pets p ON p.user_id = u.id AND p.name = 'Whisker' AND p.deleted_at IS NULL
WHERE u.email = 'pvnhathuy202@gmail.com'
ON CONFLICT (id) DO NOTHING;

-- Health identity format: keep every pet on the public #PT-XXXX format.
ALTER TABLE pets
  ALTER COLUMN health_id SET DEFAULT ('#PT-' || lpad(nextval('pet_health_id_seq')::text, 4, '0'));

UPDATE pets
SET health_id = '#PT-' || lpad((regexp_replace(health_id, '\D', '', 'g'))::int::text, 4, '0'),
    updated_at = NOW()
WHERE health_id ~ '^PHR-[0-9]+$';

SELECT setval(
  'pet_health_id_seq',
  GREATEST(
    (SELECT last_value FROM pet_health_id_seq),
    COALESCE((
      SELECT MAX((regexp_replace(health_id, '\D', '', 'g'))::bigint)
      FROM pets
      WHERE health_id ~ '^#PT-[0-9]+$'
    ), 1)
  ),
  true
);
