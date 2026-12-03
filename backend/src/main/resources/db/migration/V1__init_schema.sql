CREATE TABLE universities (
 id BIGSERIAL PRIMARY KEY, name VARCHAR(180) NOT NULL UNIQUE, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE admins (
 id BIGSERIAL PRIMARY KEY, university_id BIGINT REFERENCES universities(id) ON DELETE CASCADE,
 name VARCHAR(120) NOT NULL, email VARCHAR(254) NOT NULL UNIQUE, contact_number VARCHAR(40),
 password_hash VARCHAR(100) NOT NULL, role VARCHAR(24) NOT NULL DEFAULT 'UNIVERSITY_ADMIN',
 status VARCHAR(20) NOT NULL DEFAULT 'PENDING', created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE buildings (
 id BIGSERIAL PRIMARY KEY, university_id BIGINT NOT NULL REFERENCES universities(id) ON DELETE CASCADE,
 name VARCHAR(120) NOT NULL, address VARCHAR(240), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(), UNIQUE(university_id,name)
);
CREATE TABLE classrooms (
 id BIGSERIAL PRIMARY KEY, building_id BIGINT NOT NULL REFERENCES buildings(id) ON DELETE CASCADE,
 room_number VARCHAR(40) NOT NULL, floor INTEGER NOT NULL CHECK(floor >= 0), capacity INTEGER NOT NULL CHECK(capacity > 0), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 UNIQUE(building_id,room_number)
);
CREATE TABLE time_slots (
 id BIGSERIAL PRIMARY KEY, university_id BIGINT NOT NULL REFERENCES universities(id) ON DELETE CASCADE,
 name VARCHAR(80) NOT NULL, start_time TIME NOT NULL, end_time TIME NOT NULL CHECK(end_time > start_time), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 UNIQUE(university_id,name), UNIQUE(university_id,start_time,end_time)
);
CREATE TABLE weekly_schedules (
 id BIGSERIAL PRIMARY KEY, classroom_id BIGINT NOT NULL REFERENCES classrooms(id) ON DELETE CASCADE,
 time_slot_id BIGINT NOT NULL REFERENCES time_slots(id) ON DELETE CASCADE,
 day_of_week VARCHAR(10) NOT NULL CHECK(day_of_week IN ('MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY')),
 subject VARCHAR(140), is_available BOOLEAN NOT NULL DEFAULT false, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 UNIQUE(classroom_id,day_of_week,time_slot_id)
);
CREATE TABLE date_overrides (
 id BIGSERIAL PRIMARY KEY, classroom_id BIGINT NOT NULL REFERENCES classrooms(id) ON DELETE CASCADE,
 time_slot_id BIGINT NOT NULL REFERENCES time_slots(id) ON DELETE CASCADE, date DATE NOT NULL,
 reason VARCHAR(240), is_available BOOLEAN NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 UNIQUE(classroom_id,date,time_slot_id)
);
CREATE INDEX idx_building_university ON buildings(university_id);
CREATE INDEX idx_classroom_building ON classrooms(building_id);
CREATE INDEX idx_weekly_lookup ON weekly_schedules(classroom_id,day_of_week,time_slot_id);
CREATE INDEX idx_override_lookup ON date_overrides(classroom_id,date,time_slot_id);
CREATE UNIQUE INDEX uq_university_name_ci ON universities (lower(name));
