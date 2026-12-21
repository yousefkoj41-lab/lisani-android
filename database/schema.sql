PRAGMA foreign_keys = ON;

CREATE TABLE roles (
  role_code TEXT PRIMARY KEY NOT NULL,
  display_name TEXT NOT NULL,
  can_manage_users INTEGER NOT NULL DEFAULT 0,
  can_manage_content INTEGER NOT NULL DEFAULT 0,
  can_view_analytics INTEGER NOT NULL DEFAULT 0
);
INSERT INTO roles VALUES ('learner','Learner',0,0,0);
INSERT INTO roles VALUES ('admin','Administrator',1,1,1);

CREATE TABLE profiles (
  profile_id TEXT PRIMARY KEY NOT NULL,
  display_name TEXT NOT NULL DEFAULT '',
  age TEXT NOT NULL DEFAULT '',
  interface_language TEXT NOT NULL DEFAULT 'ar',
  role_code TEXT NOT NULL DEFAULT 'learner',
  is_active INTEGER NOT NULL DEFAULT 1,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY(role_code) REFERENCES roles(role_code)
);

CREATE TABLE language_progress (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  profile_id TEXT NOT NULL,
  language_code TEXT NOT NULL,
  xp INTEGER NOT NULL DEFAULT 0,
  quizzes_completed INTEGER NOT NULL DEFAULT 0,
  total_questions INTEGER NOT NULL DEFAULT 0,
  correct_questions INTEGER NOT NULL DEFAULT 0,
  streak_days INTEGER NOT NULL DEFAULT 0,
  last_study_date TEXT NOT NULL DEFAULT '',
  placement_level INTEGER NOT NULL DEFAULT -1,
  adaptive_level INTEGER NOT NULL DEFAULT -1,
  stories_completed INTEGER NOT NULL DEFAULT 0,
  listening_attempts INTEGER NOT NULL DEFAULT 0,
  listening_success INTEGER NOT NULL DEFAULT 0,
  writing_attempts INTEGER NOT NULL DEFAULT 0,
  writing_success INTEGER NOT NULL DEFAULT 0,
  pronunciation_attempts INTEGER NOT NULL DEFAULT 0,
  pronunciation_best INTEGER NOT NULL DEFAULT 0,
  conversation_sessions INTEGER NOT NULL DEFAULT 0,
  journey_stage INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY(profile_id) REFERENCES profiles(profile_id) ON DELETE CASCADE,
  UNIQUE(profile_id, language_code)
);

CREATE TABLE quiz_attempts (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  profile_id TEXT NOT NULL,
  language_code TEXT NOT NULL,
  title TEXT NOT NULL,
  score INTEGER NOT NULL,
  total_questions INTEGER NOT NULL,
  passed INTEGER NOT NULL,
  placement_mode INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  FOREIGN KEY(profile_id) REFERENCES profiles(profile_id) ON DELETE CASCADE
);

CREATE TABLE mistakes (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  profile_id TEXT NOT NULL,
  language_code TEXT NOT NULL,
  item_key TEXT NOT NULL,
  meaning TEXT NOT NULL DEFAULT '',
  options_json TEXT NOT NULL DEFAULT '[]',
  last_answer TEXT NOT NULL DEFAULT '',
  mistakes_count INTEGER NOT NULL DEFAULT 0,
  resolved INTEGER NOT NULL DEFAULT 0,
  correct_after_mistake INTEGER NOT NULL DEFAULT 0,
  last_wrong_date TEXT NOT NULL DEFAULT '',
  last_seen INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL,
  FOREIGN KEY(profile_id) REFERENCES profiles(profile_id) ON DELETE CASCADE,
  UNIQUE(profile_id, language_code, item_key)
);

CREATE TABLE review_items (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  profile_id TEXT NOT NULL,
  language_code TEXT NOT NULL,
  term TEXT NOT NULL,
  meaning TEXT NOT NULL DEFAULT '',
  due_date TEXT NOT NULL DEFAULT '',
  interval_days INTEGER NOT NULL DEFAULT 1,
  review_streak INTEGER NOT NULL DEFAULT 0,
  last_result TEXT NOT NULL DEFAULT '',
  updated_at INTEGER NOT NULL,
  FOREIGN KEY(profile_id) REFERENCES profiles(profile_id) ON DELETE CASCADE,
  UNIQUE(profile_id, language_code, term)
);

CREATE TABLE daily_activity (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  profile_id TEXT NOT NULL,
  language_code TEXT NOT NULL,
  activity_date TEXT NOT NULL,
  quiz_count INTEGER NOT NULL DEFAULT 0,
  story_count INTEGER NOT NULL DEFAULT 0,
  listening_count INTEGER NOT NULL DEFAULT 0,
  writing_count INTEGER NOT NULL DEFAULT 0,
  pronunciation_count INTEGER NOT NULL DEFAULT 0,
  conversation_count INTEGER NOT NULL DEFAULT 0,
  xp_earned INTEGER NOT NULL DEFAULT 0,
  FOREIGN KEY(profile_id) REFERENCES profiles(profile_id) ON DELETE CASCADE,
  UNIQUE(profile_id, language_code, activity_date)
);

CREATE INDEX idx_quizzes_profile_language ON quiz_attempts(profile_id, language_code, created_at DESC);
CREATE INDEX idx_mistakes_due ON mistakes(profile_id, language_code, resolved);
CREATE INDEX idx_reviews_due ON review_items(profile_id, language_code, due_date);
CREATE INDEX idx_activity_date ON daily_activity(profile_id, language_code, activity_date);
