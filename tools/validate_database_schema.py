#!/usr/bin/env python3
"""Smoke-test the checked-in SQLite schema using Python's SQLite engine."""
from pathlib import Path
import sqlite3
import tempfile

root = Path(__file__).resolve().parents[1]
schema = (root / 'database/schema.sql').read_text(encoding='utf-8')
with tempfile.NamedTemporaryFile(suffix='.db') as tmp:
    conn = sqlite3.connect(tmp.name)
    conn.execute('PRAGMA foreign_keys=ON')
    conn.executescript(schema)
    tables = {row[0] for row in conn.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    expected = {'roles','profiles','language_progress','quiz_attempts','mistakes','review_items','daily_activity'}
    assert expected.issubset(tables), f'Missing tables: {expected - tables}'
    progress_columns = {row[1] for row in conn.execute('PRAGMA table_info(language_progress)')}
    activity_columns = {row[1] for row in conn.execute('PRAGMA table_info(daily_activity)')}
    assert {'pronunciation_attempts','pronunciation_best'}.issubset(progress_columns)
    assert 'pronunciation_count' in activity_columns
    roles = {row[0] for row in conn.execute('SELECT role_code FROM roles')}
    assert {'learner','admin'}.issubset(roles)
    conn.execute("INSERT INTO profiles(profile_id,display_name,role_code,created_at,updated_at) VALUES('demo','Demo Learner','learner',1,1)")
    conn.execute("INSERT INTO language_progress(profile_id,language_code,updated_at) VALUES('demo','en',1)")
    conn.execute("INSERT INTO quiz_attempts(profile_id,language_code,title,score,total_questions,passed,created_at) VALUES('demo','en','Sample quiz',8,10,1,1)")
    conn.execute("INSERT INTO mistakes(profile_id,language_code,item_key,updated_at) VALUES('demo','en','hello',1)")
    conn.execute("INSERT INTO review_items(profile_id,language_code,term,updated_at) VALUES('demo','en','hello',1)")
    conn.execute("INSERT INTO daily_activity(profile_id,language_code,activity_date) VALUES('demo','en','2026-12-07')")
    try:
        conn.execute("INSERT INTO language_progress(profile_id,language_code,updated_at) VALUES('demo','en',2)")
        raise AssertionError('Unique(profile_id, language_code) constraint did not reject a duplicate')
    except sqlite3.IntegrityError:
        pass
    conn.execute("DELETE FROM profiles WHERE profile_id='demo'")
    assert conn.execute("SELECT COUNT(*) FROM quiz_attempts").fetchone()[0] == 0, 'Foreign-key cascade failed'
    conn.close()
print('PASS: SQLite schema, learner/admin roles, foreign keys, unique constraints and cascade delete')
