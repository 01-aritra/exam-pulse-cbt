-- PostgreSQL Production Schema for ExamPulse Local Server
CREATE TABLE IF NOT EXISTS staff_roles (
  id BIGSERIAL PRIMARY KEY,
  name TEXT NOT NULL,
  email TEXT NOT NULL UNIQUE,
  role TEXT NOT NULL DEFAULT 'INVIGILATOR',
  active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS students (
  id BIGSERIAL PRIMARY KEY,
  student_code TEXT NOT NULL UNIQUE,
  full_name TEXT NOT NULL,
  email TEXT NOT NULL,
  cohort_group TEXT NOT NULL DEFAULT 'Cohort A',
  passcode TEXT NOT NULL DEFAULT '1234',
  created_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS questions (
  id BIGSERIAL PRIMARY KEY,
  prompt TEXT NOT NULL,
  type TEXT NOT NULL DEFAULT 'MCQ',
  topic TEXT NOT NULL DEFAULT 'General',
  difficulty TEXT NOT NULL DEFAULT 'MEDIUM',
  options_json JSONB NOT NULL,
  correct_indices_json JSONB NOT NULL,
  marks DOUBLE PRECISION NOT NULL DEFAULT 2.0,
  negative_marks DOUBLE PRECISION NOT NULL DEFAULT 0.5,
  explanation TEXT NOT NULL DEFAULT '',
  created_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS exams (
  id BIGSERIAL PRIMARY KEY,
  title TEXT NOT NULL,
  instructions TEXT NOT NULL,
  duration_minutes INT NOT NULL DEFAULT 30,
  total_marks DOUBLE PRECISION NOT NULL DEFAULT 10.0,
  negative_marking_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  negative_marks_per_wrong DOUBLE PRECISION NOT NULL DEFAULT 0.5,
  passing_percentage INT NOT NULL DEFAULT 50,
  scheduled_start_millis BIGINT NOT NULL,
  scheduled_end_millis BIGINT NOT NULL,
  status TEXT NOT NULL DEFAULT 'LIVE',
  access_code TEXT NOT NULL UNIQUE,
  exam_link TEXT NOT NULL,
  randomize_questions BOOLEAN NOT NULL DEFAULT FALSE,
  randomize_options BOOLEAN NOT NULL DEFAULT FALSE,
  results_visible_to_students BOOLEAN NOT NULL DEFAULT TRUE,
  full_screen_anti_cheat_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS exam_questions (
  exam_id BIGINT NOT NULL REFERENCES exams(id) ON DELETE CASCADE,
  question_id BIGINT NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
  order_index INT NOT NULL DEFAULT 0,
  PRIMARY KEY (exam_id, question_id)
);

CREATE TABLE IF NOT EXISTS exam_sessions (
  id BIGSERIAL PRIMARY KEY,
  exam_id BIGINT NOT NULL REFERENCES exams(id) ON DELETE CASCADE,
  student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
  individual_link_token TEXT NOT NULL UNIQUE,
  status TEXT NOT NULL DEFAULT 'NOT_STARTED',
  login_time_millis BIGINT,
  started_at_millis BIGINT,
  submitted_at_millis BIGINT,
  last_activity_millis BIGINT,
  current_question_index INT NOT NULL DEFAULT 0,
  answered_count INT NOT NULL DEFAULT 0,
  total_questions INT NOT NULL DEFAULT 0,
  score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
  max_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
  passed BOOLEAN NOT NULL DEFAULT FALSE,
  tab_switch_count INT NOT NULL DEFAULT 0,
  inactivity_alerts INT NOT NULL DEFAULT 0,
  connection_status TEXT NOT NULL DEFAULT 'ONLINE',
  time_spent_seconds INT NOT NULL DEFAULT 0,
  auto_submitted BOOLEAN NOT NULL DEFAULT FALSE,
  UNIQUE (exam_id, student_id)
);

CREATE TABLE IF NOT EXISTS student_answers (
  id BIGSERIAL PRIMARY KEY,
  session_id BIGINT NOT NULL REFERENCES exam_sessions(id) ON DELETE CASCADE,
  question_id BIGINT NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
  selected_indices_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  marked_for_review BOOLEAN NOT NULL DEFAULT FALSE,
  is_correct BOOLEAN NOT NULL DEFAULT FALSE,
  marks_awarded DOUBLE PRECISION NOT NULL DEFAULT 0.0,
  saved_at_millis BIGINT NOT NULL,
  UNIQUE (session_id, question_id)
);

CREATE TABLE IF NOT EXISTS audit_logs (
  id BIGSERIAL PRIMARY KEY,
  actor_role TEXT NOT NULL,
  actor_name TEXT NOT NULL,
  action TEXT NOT NULL,
  details TEXT NOT NULL,
  timestamp_millis BIGINT NOT NULL
);
