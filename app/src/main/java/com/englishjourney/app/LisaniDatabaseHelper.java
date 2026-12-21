package com.englishjourney.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Local SQLite storage for Lisani.
 * User learning data stays on the device; this class does not create cloud accounts
 * or transmit personal information.
 */
public final class LisaniDatabaseHelper extends SQLiteOpenHelper {
    public static final String DATABASE_NAME = "lisani_learning.db";
    public static final int DATABASE_VERSION = 1;

    private static final String TABLE_PROFILES = "profiles";
    private static final String TABLE_PROGRESS = "language_progress";
    private static final String TABLE_QUIZZES = "quiz_attempts";
    private static final String TABLE_MISTAKES = "mistakes";
    private static final String TABLE_REVIEWS = "review_items";
    private static final String TABLE_ACTIVITY = "daily_activity";
    private static final String TABLE_ROLES = "roles";

    public LisaniDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_ROLES + " ("
                + "role_code TEXT PRIMARY KEY NOT NULL,"
                + "display_name TEXT NOT NULL,"
                + "can_manage_users INTEGER NOT NULL DEFAULT 0,"
                + "can_manage_content INTEGER NOT NULL DEFAULT 0,"
                + "can_view_analytics INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("INSERT INTO " + TABLE_ROLES + " VALUES "
                + "('learner','Learner',0,0,0)");
        db.execSQL("INSERT INTO " + TABLE_ROLES + " VALUES "
                + "('admin','Administrator',1,1,1)");

        db.execSQL("CREATE TABLE " + TABLE_PROFILES + " ("
                + "profile_id TEXT PRIMARY KEY NOT NULL,"
                + "display_name TEXT NOT NULL DEFAULT '',"
                + "age TEXT NOT NULL DEFAULT '',"
                + "interface_language TEXT NOT NULL DEFAULT 'ar',"
                + "role_code TEXT NOT NULL DEFAULT 'learner',"
                + "is_active INTEGER NOT NULL DEFAULT 1,"
                + "created_at INTEGER NOT NULL,"
                + "updated_at INTEGER NOT NULL,"
                + "FOREIGN KEY(role_code) REFERENCES " + TABLE_ROLES + "(role_code))");

        db.execSQL("CREATE TABLE " + TABLE_PROGRESS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "profile_id TEXT NOT NULL,"
                + "language_code TEXT NOT NULL,"
                + "xp INTEGER NOT NULL DEFAULT 0,"
                + "quizzes_completed INTEGER NOT NULL DEFAULT 0,"
                + "total_questions INTEGER NOT NULL DEFAULT 0,"
                + "correct_questions INTEGER NOT NULL DEFAULT 0,"
                + "streak_days INTEGER NOT NULL DEFAULT 0,"
                + "last_study_date TEXT NOT NULL DEFAULT '',"
                + "placement_level INTEGER NOT NULL DEFAULT -1,"
                + "adaptive_level INTEGER NOT NULL DEFAULT -1,"
                + "stories_completed INTEGER NOT NULL DEFAULT 0,"
                + "listening_attempts INTEGER NOT NULL DEFAULT 0,"
                + "listening_success INTEGER NOT NULL DEFAULT 0,"
                + "writing_attempts INTEGER NOT NULL DEFAULT 0,"
                + "writing_success INTEGER NOT NULL DEFAULT 0,"
                + "pronunciation_attempts INTEGER NOT NULL DEFAULT 0,"
                + "pronunciation_best INTEGER NOT NULL DEFAULT 0,"
                + "conversation_sessions INTEGER NOT NULL DEFAULT 0,"
                + "journey_stage INTEGER NOT NULL DEFAULT 0,"
                + "updated_at INTEGER NOT NULL,"
                + "FOREIGN KEY(profile_id) REFERENCES " + TABLE_PROFILES + "(profile_id) ON DELETE CASCADE,"
                + "UNIQUE(profile_id, language_code))");

        db.execSQL("CREATE TABLE " + TABLE_QUIZZES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "profile_id TEXT NOT NULL,"
                + "language_code TEXT NOT NULL,"
                + "title TEXT NOT NULL,"
                + "score INTEGER NOT NULL,"
                + "total_questions INTEGER NOT NULL,"
                + "passed INTEGER NOT NULL,"
                + "placement_mode INTEGER NOT NULL DEFAULT 0,"
                + "created_at INTEGER NOT NULL,"
                + "FOREIGN KEY(profile_id) REFERENCES " + TABLE_PROFILES + "(profile_id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + TABLE_MISTAKES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "profile_id TEXT NOT NULL,"
                + "language_code TEXT NOT NULL,"
                + "item_key TEXT NOT NULL,"
                + "meaning TEXT NOT NULL DEFAULT '',"
                + "options_json TEXT NOT NULL DEFAULT '[]',"
                + "last_answer TEXT NOT NULL DEFAULT '',"
                + "mistakes_count INTEGER NOT NULL DEFAULT 0,"
                + "resolved INTEGER NOT NULL DEFAULT 0,"
                + "correct_after_mistake INTEGER NOT NULL DEFAULT 0,"
                + "last_wrong_date TEXT NOT NULL DEFAULT '',"
                + "last_seen INTEGER NOT NULL DEFAULT 0,"
                + "updated_at INTEGER NOT NULL,"
                + "FOREIGN KEY(profile_id) REFERENCES " + TABLE_PROFILES + "(profile_id) ON DELETE CASCADE,"
                + "UNIQUE(profile_id, language_code, item_key))");

        db.execSQL("CREATE TABLE " + TABLE_REVIEWS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "profile_id TEXT NOT NULL,"
                + "language_code TEXT NOT NULL,"
                + "term TEXT NOT NULL,"
                + "meaning TEXT NOT NULL DEFAULT '',"
                + "due_date TEXT NOT NULL DEFAULT '',"
                + "interval_days INTEGER NOT NULL DEFAULT 1,"
                + "review_streak INTEGER NOT NULL DEFAULT 0,"
                + "last_result TEXT NOT NULL DEFAULT '',"
                + "updated_at INTEGER NOT NULL,"
                + "FOREIGN KEY(profile_id) REFERENCES " + TABLE_PROFILES + "(profile_id) ON DELETE CASCADE,"
                + "UNIQUE(profile_id, language_code, term))");

        db.execSQL("CREATE TABLE " + TABLE_ACTIVITY + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "profile_id TEXT NOT NULL,"
                + "language_code TEXT NOT NULL,"
                + "activity_date TEXT NOT NULL,"
                + "quiz_count INTEGER NOT NULL DEFAULT 0,"
                + "story_count INTEGER NOT NULL DEFAULT 0,"
                + "listening_count INTEGER NOT NULL DEFAULT 0,"
                + "writing_count INTEGER NOT NULL DEFAULT 0,"
                + "pronunciation_count INTEGER NOT NULL DEFAULT 0,"
                + "conversation_count INTEGER NOT NULL DEFAULT 0,"
                + "xp_earned INTEGER NOT NULL DEFAULT 0,"
                + "FOREIGN KEY(profile_id) REFERENCES " + TABLE_PROFILES + "(profile_id) ON DELETE CASCADE,"
                + "UNIQUE(profile_id, language_code, activity_date))");

        db.execSQL("CREATE INDEX idx_quizzes_profile_language ON " + TABLE_QUIZZES
                + "(profile_id, language_code, created_at DESC)");
        db.execSQL("CREATE INDEX idx_mistakes_due ON " + TABLE_MISTAKES
                + "(profile_id, language_code, resolved)");
        db.execSQL("CREATE INDEX idx_reviews_due ON " + TABLE_REVIEWS
                + "(profile_id, language_code, due_date)");
        db.execSQL("CREATE INDEX idx_activity_date ON " + TABLE_ACTIVITY
                + "(profile_id, language_code, activity_date)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Schema changes must be added here with ALTER TABLE / CREATE TABLE migrations.
        // Never drop user learning data during an upgrade.
    }

    public synchronized void saveProfile(String profileId, String name, String age,
                                         String interfaceLanguage, String roleCode) {
        if (isEmpty(profileId)) return;
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("profile_id", profileId);
        values.put("display_name", safe(name));
        values.put("age", safe(age));
        values.put("interface_language", isEmpty(interfaceLanguage) ? "ar" : interfaceLanguage);
        values.put("role_code", "admin".equals(roleCode) ? "admin" : "learner");
        values.put("is_active", 1);
        values.put("updated_at", now);
        values.put("created_at", now);
        db.insertWithOnConflict(TABLE_PROFILES, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        ContentValues update = new ContentValues();
        update.put("display_name", safe(name));
        update.put("age", safe(age));
        update.put("interface_language", isEmpty(interfaceLanguage) ? "ar" : interfaceLanguage);
        update.put("role_code", "admin".equals(roleCode) ? "admin" : "learner");
        update.put("is_active", 1);
        update.put("updated_at", now);
        db.update(TABLE_PROFILES, update, "profile_id=?", new String[]{profileId});
    }

    public synchronized void saveProgress(String profileId, String languageCode,
                                          int xp, int quizzesCompleted, int totalQuestions,
                                          int correctQuestions, int streakDays, String lastStudyDate,
                                          int placementLevel, int adaptiveLevel, int storiesCompleted,
                                          int listeningAttempts, int listeningSuccess,
                                          int writingAttempts, int writingSuccess,
                                          int pronunciationAttempts, int pronunciationBest,
                                          int conversationSessions, int journeyStage) {
        if (isEmpty(profileId) || isEmpty(languageCode)) return;
        ContentValues values = new ContentValues();
        values.put("profile_id", profileId);
        values.put("language_code", languageCode);
        values.put("xp", Math.max(0, xp));
        values.put("quizzes_completed", Math.max(0, quizzesCompleted));
        values.put("total_questions", Math.max(0, totalQuestions));
        values.put("correct_questions", Math.max(0, correctQuestions));
        values.put("streak_days", Math.max(0, streakDays));
        values.put("last_study_date", safe(lastStudyDate));
        values.put("placement_level", placementLevel);
        values.put("adaptive_level", adaptiveLevel);
        values.put("stories_completed", Math.max(0, storiesCompleted));
        values.put("listening_attempts", Math.max(0, listeningAttempts));
        values.put("listening_success", Math.max(0, listeningSuccess));
        values.put("writing_attempts", Math.max(0, writingAttempts));
        values.put("writing_success", Math.max(0, writingSuccess));
        values.put("pronunciation_attempts", Math.max(0, pronunciationAttempts));
        values.put("pronunciation_best", Math.max(0, pronunciationBest));
        values.put("conversation_sessions", Math.max(0, conversationSessions));
        values.put("journey_stage", Math.max(0, journeyStage));
        values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(TABLE_PROGRESS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized void recordQuizAttempt(String profileId, String languageCode,
                                               String title, int score, int total,
                                               boolean passed, boolean placementMode) {
        if (isEmpty(profileId) || isEmpty(languageCode) || total <= 0) return;
        ContentValues values = new ContentValues();
        values.put("profile_id", profileId);
        values.put("language_code", languageCode);
        values.put("title", safe(title));
        values.put("score", Math.max(0, score));
        values.put("total_questions", total);
        values.put("passed", passed ? 1 : 0);
        values.put("placement_mode", placementMode ? 1 : 0);
        values.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insert(TABLE_QUIZZES, null, values);
    }

    public synchronized void syncMistakesFromJson(String profileId, String languageCode, JSONArray items) {
        if (isEmpty(profileId) || isEmpty(languageCode) || items == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_MISTAKES, "profile_id=? AND language_code=?",
                    new String[]{profileId, languageCode});
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null || isEmpty(item.optString("term"))) continue;
                ContentValues values = new ContentValues();
                values.put("profile_id", profileId);
                values.put("language_code", languageCode);
                values.put("item_key", item.optString("term"));
                values.put("meaning", item.optString("meaning"));
                values.put("options_json", item.optJSONArray("options") == null
                        ? "[]" : item.optJSONArray("options").toString());
                values.put("last_answer", item.optString("last_answer"));
                values.put("mistakes_count", item.optInt("mistakes", 0));
                values.put("resolved", item.optBoolean("resolved", false) ? 1 : 0);
                values.put("correct_after_mistake", item.optInt("correct_after_mistake", 0));
                values.put("last_wrong_date", item.optString("last_wrong_date"));
                values.put("last_seen", item.optLong("last_seen", 0L));
                values.put("updated_at", System.currentTimeMillis());
                db.insertWithOnConflict(TABLE_MISTAKES, null, values, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized void syncReviewItemsFromJson(String profileId, String languageCode, JSONArray items) {
        if (isEmpty(profileId) || isEmpty(languageCode) || items == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_REVIEWS, "profile_id=? AND language_code=?",
                    new String[]{profileId, languageCode});
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null || isEmpty(item.optString("term"))) continue;
                ContentValues values = new ContentValues();
                values.put("profile_id", profileId);
                values.put("language_code", languageCode);
                values.put("term", item.optString("term"));
                values.put("meaning", item.optString("meaning"));
                values.put("due_date", item.optString("due"));
                values.put("interval_days", item.optInt("interval", 1));
                values.put("review_streak", item.optInt("streak", 0));
                values.put("last_result", item.optString("last_result"));
                values.put("updated_at", System.currentTimeMillis());
                db.insertWithOnConflict(TABLE_REVIEWS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized void incrementDailyActivity(String profileId, String languageCode,
                                                    String date, String activityType, int xpEarned) {
        if (isEmpty(profileId) || isEmpty(languageCode) || isEmpty(date)) return;
        String column;
        switch (activityType == null ? "" : activityType) {
            case "quiz": column = "quiz_count"; break;
            case "story": column = "story_count"; break;
            case "listening": column = "listening_count"; break;
            case "writing": column = "writing_count"; break;
            case "pronunciation": column = "pronunciation_count"; break;
            case "conversation": column = "conversation_count"; break;
            default: return;
        }
        SQLiteDatabase db = getWritableDatabase();
        Cursor cursor = db.query(TABLE_ACTIVITY, new String[]{"id", column, "xp_earned"},
                "profile_id=? AND language_code=? AND activity_date=?",
                new String[]{profileId, languageCode, date}, null, null, null, "1");
        try {
            if (cursor.moveToFirst()) {
                ContentValues update = new ContentValues();
                update.put(column, cursor.getInt(1) + 1);
                update.put("xp_earned", cursor.getInt(2) + Math.max(0, xpEarned));
                db.update(TABLE_ACTIVITY, update, "id=?", new String[]{String.valueOf(cursor.getLong(0))});
            } else {
                ContentValues insert = new ContentValues();
                insert.put("profile_id", profileId);
                insert.put("language_code", languageCode);
                insert.put("activity_date", date);
                insert.put(column, 1);
                insert.put("xp_earned", Math.max(0, xpEarned));
                db.insert(TABLE_ACTIVITY, null, insert);
            }
        } finally {
            cursor.close();
        }
    }

    public synchronized void setDailyQuizCount(String profileId, String languageCode,
                                               String date, int quizCount) {
        if (isEmpty(profileId) || isEmpty(languageCode) || isEmpty(date)) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("profile_id", profileId);
        values.put("language_code", languageCode);
        values.put("activity_date", date);
        values.put("quiz_count", Math.max(0, quizCount));
        Cursor cursor = db.query(TABLE_ACTIVITY, new String[]{"id"},
                "profile_id=? AND language_code=? AND activity_date=?",
                new String[]{profileId, languageCode, date}, null, null, null, "1");
        try {
            if (cursor.moveToFirst()) {
                db.update(TABLE_ACTIVITY, values, "id=?", new String[]{String.valueOf(cursor.getLong(0))});
            } else {
                db.insert(TABLE_ACTIVITY, null, values);
            }
        } finally {
            cursor.close();
        }
    }

    public synchronized int countRows(String table) {
        if (!TABLE_PROFILES.equals(table) && !TABLE_PROGRESS.equals(table)
                && !TABLE_QUIZZES.equals(table) && !TABLE_MISTAKES.equals(table)
                && !TABLE_REVIEWS.equals(table) && !TABLE_ACTIVITY.equals(table)
                && !TABLE_ROLES.equals(table)) return 0;
        Cursor cursor = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + table, null);
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }

    public String getDatabasePathLabel(Context context) {
        return context.getDatabasePath(DATABASE_NAME).getAbsolutePath();
    }

    public int getSchemaVersion() {
        return DATABASE_VERSION;
    }

    public long getDatabaseSizeBytes(Context context) {
        java.io.File file = context.getDatabasePath(DATABASE_NAME);
        return file.exists() ? file.length() : 0L;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }
}
