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
-- Password for both kept accounts remains the existing bcrypt hash (test password: 123456)
INSERT INTO users (id, full_name, email, password_hash, auth_provider, phone_number, gender, date_of_birth, email_verified_at, role, clinic_id)
VALUES
  ('a0000000-0000-4000-8000-000000000001', 'Phan Vu Nhat Huy', 'pvnhathuy202@gmail.com',
   '$2b$10$WpoGDLTTZJ5KXzTpqB33JugNCDX5dBEhnY4NeKEmJzp1oLS3s0/OG', 'email', '0901234567', 'male', '2004-01-20', NOW(), 'user', NULL),
  ('3fc163be-4f09-4141-bcef-bb5c464f6abb', 'Nong Lam Vet Hospital', '24520696@gm.uit.edu.vn',
   '$2b$10$ihENM2T7qGLymOJFmsHeRuoLoSU.B47yO5VVChP0eF58jrwpvjOq6', 'email', NULL, NULL, NULL, NOW(), 'clinic_admin', 'c1000000-0000-4000-8000-000000000001')
ON CONFLICT (id) DO UPDATE SET
  full_name = EXCLUDED.full_name,
  email = EXCLUDED.email,
  password_hash = EXCLUDED.password_hash,
  auth_provider = EXCLUDED.auth_provider,
  email_verified_at = EXCLUDED.email_verified_at,
  role = EXCLUDED.role,
  clinic_id = EXCLUDED.clinic_id;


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
-- SEED PETS (kept for pvnhathuy202@gmail.com)
INSERT INTO pets (id, user_id, species_id, name, breed, gender, date_of_birth, weight_kg, avatar_url, last_vet_visit_date)
VALUES
  ('d1111111-1111-4111-8111-111111111111', 'a0000000-0000-4000-8000-000000000001',
   (SELECT id FROM pet_species WHERE code = 'dog'), 'Buddy', 'Corgi', 'male', '2023-05-10', 10.50, NULL, NULL),
  ('d2222222-2222-4222-8222-222222222222', 'a0000000-0000-4000-8000-000000000001',
   (SELECT id FROM pet_species WHERE code = 'cat'), 'Whisker', 'Munchkin', 'female', '2024-09-12', 3.00, NULL, NULL)
ON CONFLICT (id) DO UPDATE SET
  name = EXCLUDED.name,
  breed = EXCLUDED.breed,
  gender = EXCLUDED.gender,
  date_of_birth = EXCLUDED.date_of_birth,
  weight_kg = EXCLUDED.weight_kg,
  avatar_url = EXCLUDED.avatar_url,
  last_vet_visit_date = EXCLUDED.last_vet_visit_date;

-- ====================================================================
-- SEED PET ALLERGIES (kept)
INSERT INTO pet_allergies (pet_id, allergen) VALUES
  ('d1111111-1111-4111-8111-111111111111', 'Chicken'),
  ('d1111111-1111-4111-8111-111111111111', 'Pollen'),
  ('d2222222-2222-4222-8222-222222222222', 'Seafood')
ON CONFLICT (pet_id, allergen) DO NOTHING;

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
-- No task/task_pets/task_completions seed data (clean dataset).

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
    latitude NUMERIC(10, 7),
    longitude NUMERIC(10, 7),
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

-- Seed data: 15 Veterinary Clinics in Ho Chi Minh City (6 Thu Duc, 9 other districts)
INSERT INTO clinics (id, name, address, phone_number, email, avatar_url, description, rating, review_count, latitude, longitude) VALUES
  ('c1000000-0000-4000-8000-000000000001', 'Nong Lam Vet Hospital', 'Quarter 6, Linh Trung Ward, Thu Duc City, Ho Chi Minh City', '028 3896 6781', NULL, '/uploads/clinics/nong_lam.jpg', 'University-affiliated veterinary hospital in Thu Duc providing evidence-based diagnostics, surgery, and compassionate inpatient care.', 5.0, 0, 10.8715000, 106.7923000),
  ('c1000000-0000-4000-8000-000000000002', 'PetCare Thao Dien', '124 Xuan Thuy Street, Thao Dien Ward, Thu Duc City, Ho Chi Minh City', '028 3744 2505', NULL, '/uploads/clinics/petcare_thao_dien.jpg', 'Modern pet clinic in Thao Dien offering preventive wellness, diagnostics, grooming, and responsive emergency support.', 5.0, 0, 10.8038500, 106.7351200),
  ('c1000000-0000-4000-8000-000000000003', 'Thu Duc Pet Clinic', '252 Hoang Dieu 2 Street, Linh Chieu Ward, Thu Duc City, Ho Chi Minh City', '028 3722 8369', NULL, '/uploads/clinics/thu_duc_pet.jpg', 'Friendly neighborhood clinic in Thu Duc focused on routine checkups, vaccinations, and practical grooming care for pets.', 5.0, 0, 10.8542875, 106.7692292),
  ('c1000000-0000-4000-8000-000000000004', 'Saigon East Vet Center', '88 Song Hanh Street, An Phu Ward, Thu Duc City, Ho Chi Minh City', '028 3740 5566', NULL, '/uploads/clinics/saigon_east.jpg', 'Full-service veterinary center in An Phu with cardiac screening, surgery, grooming, and oxygen-supported recovery care.', 5.0, 0, 10.7998200, 106.7484500),
  ('c1000000-0000-4000-8000-000000000005', 'Hiep Binh Pet Hospital', '415 Pham Van Dong Street, Hiep Binh Chanh Ward, Thu Duc City, Ho Chi Minh City', '028 3726 9988', NULL, '/uploads/clinics/hiep_binh.jpg', 'Busy Thu Duc pet hospital providing extended-hour diagnostics, minor surgery, and emergency wound care for dogs and cats.', 5.0, 0, 10.8316400, 106.7219800),
  ('c1000000-0000-4000-8000-000000000006', 'Paws & Claws Thu Duc', '185 Vo Van Ngan Street, Binh Tho Ward, Thu Duc City, Ho Chi Minh City', '028 3724 1199', NULL, '/uploads/clinics/paws_and_claws.jpg', 'Modern veterinary clinic in central Thu Duc offering general checkups, vaccinations, parasite control, and gentle grooming.', 5.0, 0, 10.8501200, 106.7628500),
  ('c1000000-0000-4000-8000-000000000007', 'Ben Nghe Animal Clinic', '45 Le Thanh Ton Street, Ben Nghe Ward, District 1, Ho Chi Minh City', '028 3822 6789', NULL, '/uploads/clinics/ben_nghe.jpg', 'Central District 1 clinic combining preventive medicine, skin care, and premium grooming services in a calm setting.', 5.0, 0, 10.7765300, 106.7009800),
  ('c1000000-0000-4000-8000-000000000008', 'Tan Dinh Vet Hospital', '53 Dang Dung Street, Tan Dinh Ward, District 1, Ho Chi Minh City', '028 6269 3939', NULL, '/uploads/clinics/tan_dinh.jpg', '24/7 veterinary hospital in District 1 equipped for emergency response, ICU monitoring, advanced imaging, and surgery.', 5.0, 0, 10.7912400, 106.6896200),
  ('c1000000-0000-4000-8000-000000000009', 'PetCare Hospital District 3', '146 Nguyen Dinh Chieu Street, Vo Thi Sau Ward, District 3, Ho Chi Minh City', '028 3824 4567', NULL, '/uploads/clinics/petcare_d3.jpg', 'Trusted District 3 hospital specializing in surgical care, diagnostics, dental treatment, and safe inpatient recovery.', 5.0, 0, 10.7794200, 106.6913500),
  ('c1000000-0000-4000-8000-000000000010', 'Blue Cross Vet District 5', '288 Tran Hung Dao B Street, Ward 11, District 5, Ho Chi Minh City', '028 3855 9988', NULL, '/uploads/clinics/blue_cross.jpg', 'Reliable District 5 veterinary clinic offering family-friendly consultations, imaging, surgery, and emergency treatment.', 5.0, 0, 10.7540200, 106.6634100),
  ('c1000000-0000-4000-8000-000000000011', 'Phu My Hung Vet Care', '124 Tran Trong Cung Street, Tan Thuan Dong Ward, District 7, Ho Chi Minh City', '028 3773 1122', NULL, '/uploads/clinics/phu_my_hung.jpg', 'Premium District 7 pet care center with wellness programs, dental services, grooming spa, and comfortable pet boarding.', 5.0, 0, 10.7423500, 106.7269100),
  ('c1000000-0000-4000-8000-000000000012', 'PetZone Clinic Binh Thanh', '235 Dinh Bo Linh Street, Ward 26, Binh Thanh District, Ho Chi Minh City', '028 3511 8899', NULL, '/uploads/clinics/binh_thanh.jpg', 'Practical Binh Thanh clinic for routine exams, lab tests, vaccinations, and gentle basic grooming services.', 5.0, 0, 10.8123000, 106.7112000),
  ('c1000000-0000-4000-8000-000000000013', 'PetPro Clinic Phu Nhuan', '111 Phan Xich Long Street, Ward 2, Phu Nhuan District, Ho Chi Minh City', '028 3995 1234', NULL, '/uploads/clinics/phu_nhuan.jpg', 'Phu Nhuan clinic focused on dermatology, allergy care, parasite prevention, and stress-minimized grooming for sensitive pets.', 5.0, 0, 10.7984100, 106.6908500),
  ('c1000000-0000-4000-8000-000000000014', 'Happy Paws Tan Binh', '152 Cong Hoa Street, Ward 12, Tan Binh District, Ho Chi Minh City', '028 3811 2233', NULL, '/uploads/clinics/happy_paws.jpg', 'Warm Tan Binh clinic near the airport corridor, known for wellness exams, dental care, and friendly grooming services.', 5.0, 0, 10.8015400, 106.6528300),
  ('c1000000-0000-4000-8000-000000000015', 'Gia Dinh Vet Clinic', '368 Phan Van Tri Street, Ward 5, Go Vap District, Ho Chi Minh City', '028 3894 7788', NULL, '/uploads/clinics/gia_dinh.jpg', 'Go Vap neighborhood veterinary clinic providing dependable checkups, vaccinations, minor surgery, and basic grooming.', 5.0, 0, 10.8261500, 106.6934200)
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

-- Seed data: Clinic Opening Hours (105 rows, 7 days per clinic, day_of_week 0=Sun..6=Sat)
INSERT INTO clinic_opening_hours (clinic_id, day_of_week, open_time, close_time, is_closed, break_start, break_end) VALUES
  ('c1000000-0000-4000-8000-000000000001', 0, '08:00:00', '17:00:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000001', 1, '07:30:00', '19:30:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000001', 2, '07:30:00', '19:30:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000001', 3, '07:30:00', '19:30:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000001', 4, '07:30:00', '19:30:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000001', 5, '07:30:00', '19:30:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000001', 6, '07:30:00', '19:30:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000002', 0, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000002', 1, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000002', 2, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000002', 3, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000002', 4, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000002', 5, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000002', 6, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000003', 0, '08:30:00', '17:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000003', 1, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000003', 2, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000003', 3, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000003', 4, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000003', 5, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000003', 6, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000004', 0, '08:00:00', '19:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000004', 1, '08:00:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000004', 2, '08:00:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000004', 3, '08:00:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000004', 4, '08:00:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000004', 5, '08:00:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000004', 6, '08:00:00', '19:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000005', 0, '07:30:00', '21:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000005', 1, '07:30:00', '21:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000005', 2, '07:30:00', '21:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000005', 3, '07:30:00', '21:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000005', 4, '07:30:00', '21:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000005', 5, '07:30:00', '21:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000005', 6, '07:30:00', '21:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000006', 0, '00:00:00', '00:00:00', TRUE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000006', 1, '08:00:00', '18:00:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000006', 2, '08:00:00', '18:00:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000006', 3, '08:00:00', '18:00:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000006', 4, '08:00:00', '18:00:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000006', 5, '08:00:00', '18:00:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000006', 6, '08:00:00', '16:00:00', FALSE, '11:30:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000007', 0, '08:30:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000007', 1, '08:30:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000007', 2, '08:30:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000007', 3, '08:30:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000007', 4, '08:30:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000007', 5, '08:30:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000007', 6, '08:30:00', '20:30:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000008', 0, '00:00:00', '23:59:59', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000008', 1, '00:00:00', '23:59:59', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000008', 2, '00:00:00', '23:59:59', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000008', 3, '00:00:00', '23:59:59', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000008', 4, '00:00:00', '23:59:59', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000008', 5, '00:00:00', '23:59:59', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000008', 6, '00:00:00', '23:59:59', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000009', 0, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000009', 1, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000009', 2, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000009', 3, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000009', 4, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000009', 5, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000009', 6, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000010', 0, '08:00:00', '18:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000010', 1, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000010', 2, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000010', 3, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000010', 4, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000010', 5, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000010', 6, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000011', 0, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000011', 1, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000011', 2, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000011', 3, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000011', 4, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000011', 5, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000011', 6, '08:00:00', '20:00:00', FALSE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000012', 0, '08:30:00', '17:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000012', 1, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000012', 2, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000012', 3, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000012', 4, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000012', 5, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000012', 6, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000013', 0, '08:00:00', '17:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000013', 1, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000013', 2, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000013', 3, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000013', 4, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000013', 5, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000013', 6, '08:00:00', '19:30:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000014', 0, '08:30:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000014', 1, '08:30:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000014', 2, '08:30:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000014', 3, '08:30:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000014', 4, '08:30:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000014', 5, '08:30:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000014', 6, '08:30:00', '20:00:00', FALSE, '12:00:00', '13:00:00'),
  ('c1000000-0000-4000-8000-000000000015', 0, '00:00:00', '00:00:00', TRUE, NULL, NULL),
  ('c1000000-0000-4000-8000-000000000015', 1, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000015', 2, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000015', 3, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000015', 4, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000015', 5, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00'),
  ('c1000000-0000-4000-8000-000000000015', 6, '08:00:00', '20:00:00', FALSE, '12:00:00', '13:30:00')
ON CONFLICT (clinic_id, day_of_week) DO UPDATE SET
  open_time = EXCLUDED.open_time,
  close_time = EXCLUDED.close_time,
  is_closed = EXCLUDED.is_closed,
  break_start = EXCLUDED.break_start,
  break_end = EXCLUDED.break_end;

-- Seed data: Clinic Services (163 rows, USD pricing, English)
INSERT INTO clinic_services (clinic_id, category_id, name, description, price, duration_minutes, status) VALUES
  ('c1000000-0000-4000-8000-000000000001', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 1, 'Complete Bloodwork', 'Detailed blood panel evaluating organ function and key health markers.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 1, 'Digital X-Ray', 'High-resolution digital radiography for bones and chest assessment.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 1, 'Ultrasound Scan', 'Soft-tissue ultrasound for abdominal and organ evaluation.', 50.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 2, 'DHPP Vaccine', 'Core canine vaccine protecting against distemper, hepatitis, parvovirus, and parainfluenza.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 2, 'FVRCP Vaccine', 'Core feline vaccine protecting against rhinotracheitis, calicivirus, and panleukopenia.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 3, 'Neuter Surgery', 'Safe neutering procedure with pre-op assessment and post-op guidance.', 70.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 3, 'Spay Surgery', 'Safe spay procedure with anesthesia monitoring and recovery instructions.', 90.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 3, 'Dental Scaling', 'Professional dental scaling and polishing under safe handling.', 55.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 5, 'Emergency Care', 'Urgent assessment and stabilization for emergency cases.', 60.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000001', 5, 'Inpatient Care', 'Inpatient monitoring and daily veterinary care during recovery.', 50.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 1, 'Wellness Exam', 'Preventive wellness exam with lifestyle and nutrition guidance.', 25.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 1, 'Complete Bloodwork', 'Detailed blood panel evaluating organ function and key health markers.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 1, 'Digital X-Ray', 'High-resolution digital radiography for bones and chest assessment.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 1, 'Ultrasound Scan', 'Soft-tissue ultrasound for abdominal and organ evaluation.', 50.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 1, 'Allergy Test', 'Targeted allergy screening to identify common environmental and food triggers.', 55.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 2, 'Annual Booster', 'Annual booster vaccination to maintain essential protection.', 30.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 2, 'Tick Prevention', 'Preventive treatment against ticks, fleas, and external parasites.', 20.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 3, 'Spay Surgery', 'Safe spay procedure with anesthesia monitoring and recovery instructions.', 90.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 3, 'Dental Scaling', 'Professional dental scaling and polishing under safe handling.', 55.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 4, 'Full Grooming', 'Complete grooming package including bath, dry, trim, and hygiene care.', 35.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 4, 'Medicated Bath', 'Therapeutic bath using vet-approved products for sensitive skin.', 30.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 4, 'Ear Cleaning', 'Gentle ear cleaning to remove wax and reduce irritation.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000002', 5, 'Emergency Care', 'Urgent assessment and stabilization for emergency cases.', 60.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 2, 'DHPP Vaccine', 'Core canine vaccine protecting against distemper, hepatitis, parvovirus, and parainfluenza.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 2, 'FVRCP Vaccine', 'Core feline vaccine protecting against rhinotracheitis, calicivirus, and panleukopenia.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 3, 'Minor Surgery', 'Minor surgical procedure for small lumps, wounds, or routine interventions.', 60.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 4, 'Basic Bath', 'Basic bath and blow-dry for routine coat cleanliness.', 18.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 4, 'Hair Trimming', 'Neat coat trimming and styling for comfort and hygiene.', 20.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000003', 4, 'Nail Clipping', 'Safe nail trimming to maintain paw comfort and posture.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 1, 'Wellness Exam', 'Preventive wellness exam with lifestyle and nutrition guidance.', 25.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 1, 'Ultrasound Scan', 'Soft-tissue ultrasound for abdominal and organ evaluation.', 50.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 1, 'Cardiac Exam', 'Heart health assessment including auscultation and cardiac screening.', 55.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 2, 'Annual Booster', 'Annual booster vaccination to maintain essential protection.', 30.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 2, 'Heartworm Care', 'Heartworm prevention consultation and protective treatment.', 28.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 3, 'Neuter Surgery', 'Safe neutering procedure with pre-op assessment and post-op guidance.', 70.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 3, 'Dental Scaling', 'Professional dental scaling and polishing under safe handling.', 55.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 4, 'Full Grooming', 'Complete grooming package including bath, dry, trim, and hygiene care.', 35.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 4, 'Medicated Bath', 'Therapeutic bath using vet-approved products for sensitive skin.', 30.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 5, 'Oxygen Therapy', 'Oxygen support for pets with respiratory distress or recovery needs.', 45.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000004', 5, 'Inpatient Care', 'Inpatient monitoring and daily veterinary care during recovery.', 50.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 1, 'Digital X-Ray', 'High-resolution digital radiography for bones and chest assessment.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 3, 'Minor Surgery', 'Minor surgical procedure for small lumps, wounds, or routine interventions.', 60.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 3, 'Wound Suturing', 'Cleaning and suturing of minor wounds under sterile conditions.', 45.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 4, 'Basic Bath', 'Basic bath and blow-dry for routine coat cleanliness.', 18.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 5, 'Emergency Care', 'Urgent assessment and stabilization for emergency cases.', 60.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000005', 5, 'Wound Dressing', 'Professional wound cleaning and dressing change.', 20.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 2, 'DHPP Vaccine', 'Core canine vaccine protecting against distemper, hepatitis, parvovirus, and parainfluenza.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 4, 'Basic Bath', 'Basic bath and blow-dry for routine coat cleanliness.', 18.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 4, 'Nail Clipping', 'Safe nail trimming to maintain paw comfort and posture.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000006', 4, 'Ear Cleaning', 'Gentle ear cleaning to remove wax and reduce irritation.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 1, 'Wellness Exam', 'Preventive wellness exam with lifestyle and nutrition guidance.', 25.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 1, 'Skin Exam', 'Focused dermatology exam for itching, rashes, and skin irritation.', 18.00, 25, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 2, 'Annual Booster', 'Annual booster vaccination to maintain essential protection.', 30.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 2, 'Tick Prevention', 'Preventive treatment against ticks, fleas, and external parasites.', 20.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 3, 'Dental Scaling', 'Professional dental scaling and polishing under safe handling.', 55.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 4, 'Full Grooming', 'Complete grooming package including bath, dry, trim, and hygiene care.', 35.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 4, 'Hair Trimming', 'Neat coat trimming and styling for comfort and hygiene.', 20.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 4, 'Herbal Dyeing', 'Pet-safe herbal color accents for ears or tail.', 28.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 4, 'Medicated Bath', 'Therapeutic bath using vet-approved products for sensitive skin.', 30.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 4, 'Ear Cleaning', 'Gentle ear cleaning to remove wax and reduce irritation.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000007', 4, 'Nail Clipping', 'Safe nail trimming to maintain paw comfort and posture.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 1, 'Complete Bloodwork', 'Detailed blood panel evaluating organ function and key health markers.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 1, 'Digital X-Ray', 'High-resolution digital radiography for bones and chest assessment.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 1, 'Ultrasound Scan', 'Soft-tissue ultrasound for abdominal and organ evaluation.', 50.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 1, 'Cardiac Exam', 'Heart health assessment including auscultation and cardiac screening.', 55.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 3, 'Orthopedic Surgery', 'Orthopedic surgical treatment for fractures and musculoskeletal injuries.', 120.00, 120, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 3, 'Spay Surgery', 'Safe spay procedure with anesthesia monitoring and recovery instructions.', 90.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 3, 'Neuter Surgery', 'Safe neutering procedure with pre-op assessment and post-op guidance.', 70.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 5, 'Emergency Care', 'Urgent assessment and stabilization for emergency cases.', 60.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 5, 'ICU Monitoring', 'Continuous ICU monitoring for critical patients.', 80.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 5, 'Inpatient Care', 'Inpatient monitoring and daily veterinary care during recovery.', 50.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 5, 'Oxygen Therapy', 'Oxygen support for pets with respiratory distress or recovery needs.', 45.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000008', 5, 'Wound Dressing', 'Professional wound cleaning and dressing change.', 20.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 1, 'Wellness Exam', 'Preventive wellness exam with lifestyle and nutrition guidance.', 25.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 1, 'Complete Bloodwork', 'Detailed blood panel evaluating organ function and key health markers.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 1, 'Digital X-Ray', 'High-resolution digital radiography for bones and chest assessment.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 2, 'Annual Booster', 'Annual booster vaccination to maintain essential protection.', 30.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 2, 'Tick Prevention', 'Preventive treatment against ticks, fleas, and external parasites.', 20.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 3, 'Orthopedic Surgery', 'Orthopedic surgical treatment for fractures and musculoskeletal injuries.', 120.00, 120, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 3, 'Neuter Surgery', 'Safe neutering procedure with pre-op assessment and post-op guidance.', 70.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 3, 'Dental Scaling', 'Professional dental scaling and polishing under safe handling.', 55.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 4, 'Full Grooming', 'Complete grooming package including bath, dry, trim, and hygiene care.', 35.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 5, 'Inpatient Care', 'Inpatient monitoring and daily veterinary care during recovery.', 50.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 5, 'Emergency Care', 'Urgent assessment and stabilization for emergency cases.', 60.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000009', 5, 'Wound Dressing', 'Professional wound cleaning and dressing change.', 20.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 1, 'Digital X-Ray', 'High-resolution digital radiography for bones and chest assessment.', 45.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 1, 'Ultrasound Scan', 'Soft-tissue ultrasound for abdominal and organ evaluation.', 50.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 3, 'Minor Surgery', 'Minor surgical procedure for small lumps, wounds, or routine interventions.', 60.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 3, 'Spay Surgery', 'Safe spay procedure with anesthesia monitoring and recovery instructions.', 90.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 4, 'Basic Bath', 'Basic bath and blow-dry for routine coat cleanliness.', 18.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 5, 'Emergency Care', 'Urgent assessment and stabilization for emergency cases.', 60.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000010', 5, 'Inpatient Care', 'Inpatient monitoring and daily veterinary care during recovery.', 50.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 1, 'Wellness Exam', 'Preventive wellness exam with lifestyle and nutrition guidance.', 25.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 1, 'Cardiac Exam', 'Heart health assessment including auscultation and cardiac screening.', 55.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 2, 'Annual Booster', 'Annual booster vaccination to maintain essential protection.', 30.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 2, 'Heartworm Care', 'Heartworm prevention consultation and protective treatment.', 28.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 3, 'Spay Surgery', 'Safe spay procedure with anesthesia monitoring and recovery instructions.', 90.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 3, 'Dental Scaling', 'Professional dental scaling and polishing under safe handling.', 55.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 4, 'Full Grooming', 'Complete grooming package including bath, dry, trim, and hygiene care.', 35.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 4, 'Hair Trimming', 'Neat coat trimming and styling for comfort and hygiene.', 20.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 4, 'Medicated Bath', 'Therapeutic bath using vet-approved products for sensitive skin.', 30.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 4, 'Pet Boarding', 'Day boarding with supervised care in a clean, comfortable space.', 35.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000011', 4, 'Ear Cleaning', 'Gentle ear cleaning to remove wax and reduce irritation.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 1, 'Skin Exam', 'Focused dermatology exam for itching, rashes, and skin irritation.', 18.00, 25, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 2, 'FVRCP Vaccine', 'Core feline vaccine protecting against rhinotracheitis, calicivirus, and panleukopenia.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 4, 'Basic Bath', 'Basic bath and blow-dry for routine coat cleanliness.', 18.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 4, 'Ear Cleaning', 'Gentle ear cleaning to remove wax and reduce irritation.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000012', 4, 'Nail Clipping', 'Safe nail trimming to maintain paw comfort and posture.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 1, 'Skin Exam', 'Focused dermatology exam for itching, rashes, and skin irritation.', 18.00, 25, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 1, 'Allergy Test', 'Targeted allergy screening to identify common environmental and food triggers.', 55.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 2, 'DHPP Vaccine', 'Core canine vaccine protecting against distemper, hepatitis, parvovirus, and parainfluenza.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 2, 'FVRCP Vaccine', 'Core feline vaccine protecting against rhinotracheitis, calicivirus, and panleukopenia.', 35.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 2, 'Tick Prevention', 'Preventive treatment against ticks, fleas, and external parasites.', 20.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 2, 'Heartworm Care', 'Heartworm prevention consultation and protective treatment.', 28.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 3, 'Neuter Surgery', 'Safe neutering procedure with pre-op assessment and post-op guidance.', 70.00, 60, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 4, 'Medicated Bath', 'Therapeutic bath using vet-approved products for sensitive skin.', 30.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000013', 4, 'Full Grooming', 'Complete grooming package including bath, dry, trim, and hygiene care.', 35.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 1, 'Wellness Exam', 'Preventive wellness exam with lifestyle and nutrition guidance.', 25.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 1, 'Ultrasound Scan', 'Soft-tissue ultrasound for abdominal and organ evaluation.', 50.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 1, 'Dental Checkup', 'Oral health exam to assess teeth, gums, and tartar buildup.', 18.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 2, 'Annual Booster', 'Annual booster vaccination to maintain essential protection.', 30.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 3, 'Dental Scaling', 'Professional dental scaling and polishing under safe handling.', 55.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 4, 'Full Grooming', 'Complete grooming package including bath, dry, trim, and hygiene care.', 35.00, 75, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 4, 'Basic Bath', 'Basic bath and blow-dry for routine coat cleanliness.', 18.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000014', 4, 'Nail Clipping', 'Safe nail trimming to maintain paw comfort and posture.', 10.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 1, 'General Checkup', 'Comprehensive physical exam covering vitals, eyes, ears, and overall condition.', 20.00, 30, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 1, 'Blood Test', 'Quick blood screening for common health indicators.', 25.00, 20, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 2, 'Rabies Vaccine', 'Core rabies vaccination with certification record.', 15.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 2, 'Deworming', 'Routine deworming treatment for common internal parasites.', 12.00, 15, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 3, 'Minor Surgery', 'Minor surgical procedure for small lumps, wounds, or routine interventions.', 60.00, 45, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 4, 'Basic Bath', 'Basic bath and blow-dry for routine coat cleanliness.', 18.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 4, 'Hair Trimming', 'Neat coat trimming and styling for comfort and hygiene.', 20.00, 40, 'Active'),
  ('c1000000-0000-4000-8000-000000000015', 5, 'Wound Dressing', 'Professional wound cleaning and dressing change.', 20.00, 20, 'Active');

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
    payment_method VARCHAR(50) NOT NULL DEFAULT 'Pay at Clinic',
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

-- No appointment seed data (clean dataset).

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

-- No clinic review seed data (clean dataset).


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

-- No medical_records/examinations/final_diagnoses/medications/attachments/vaccinations seed data (clean dataset).

-- Keep pet_health_id_seq aligned
SELECT setval('pet_health_id_seq', GREATEST((SELECT COALESCE(MAX((regexp_replace(health_id, '[^0-9]', '', 'g'))::int), 1) FROM pets), 1));
