
package com.englishjourney.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SentenceRepository {

    private SentenceRepository() {
    }

    // بيانات الجملة
    public static final class LibrarySentence {
        public final int id;
        public final String sentence;
        public final String meaning;
        public final String pronunciation;
        public final String level;

        public LibrarySentence(
                int id,
                String sentence,
                String meaning,
                String pronunciation,
                String level
        ) {
            this.id = id;
            this.sentence = sentence;
            this.meaning = meaning;
            this.pronunciation = pronunciation;
            this.level = level;
        }
    }

    // بيانات مجموعة الجمل
    public static final class SentenceCategory {
        public final String id;
        public final String title;
        public final String emoji;
        public final List<LibrarySentence> sentences;

        public SentenceCategory(
                String id,
                String title,
                String emoji,
                List<LibrarySentence> sentences
        ) {
            this.id = id;
            this.title = title;
            this.emoji = emoji;
            this.sentences = sentences;
        }
    }

    // تجميع الجمل أثناء القراءة
    private static final class CategoryBuilder {
        final String id;
        final String title;
        final String emoji;
        final List<LibrarySentence> sentences =
                new ArrayList<>();

        CategoryBuilder(
                String id,
                String title,
                String emoji
        ) {
            this.id = id;
            this.title = title;
            this.emoji = emoji;
        }
    }

    // تحديد مجلد اللغة
    private static String getLanguageFolder(
            String languageId
    ) {
        if (languageId == null) {
            throw new IllegalArgumentException(
                    "يجب اختيار اللغة"
            );
        }

        if (languageId.equalsIgnoreCase("en")
                || languageId.equalsIgnoreCase("english")) {
            return "english";
        }

        if (languageId.equalsIgnoreCase("fr")
                || languageId.equalsIgnoreCase("french")) {
            return "french";
        }
        if (languageId.equalsIgnoreCase("de")
                || languageId.equalsIgnoreCase("german")) {
            return "german";
        }
        if (languageId.equalsIgnoreCase("it")
                || languageId.equalsIgnoreCase("italian")) {
            return "italian";
        }

        throw new IllegalArgumentException(
                "اللغة غير مدعومة"
        );
    }

    // قراءة ملف من assets
    private static String readAsset(
            Context context,
            String path
    ) throws IOException {

        InputStream input = null;

        try {
            input = context.getAssets().open(path);

            ByteArrayOutputStream output =
                    new ByteArrayOutputStream();

            byte[] buffer = new byte[4096];

            int count;

            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }

            return new String(
                    output.toByteArray(),
                    "UTF-8"
            );

        } finally {
            if (input != null) {
                input.close();
            }
        }
    }

    // تحميل الجمل حسب اللغة
    public static List<SentenceCategory> loadCategories(
            Context context,
            String languageId
    ) {

        String folder = getLanguageFolder(languageId);

        String expectedLanguage;
        if (folder.equals("english")) expectedLanguage = "en";
        else if (folder.equals("french")) expectedLanguage = "fr";
        else if (folder.equals("german")) expectedLanguage = "de";
        else expectedLanguage = "it";

        String path =
                "content/" + folder + "/sentences.json";

        String content;

        try {
            content = readAsset(context, path);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "تعذر قراءة ملف الجمل: " + path,
                    exception
            );
        }

        Map<String, CategoryBuilder> categoryMap =
                new LinkedHashMap<>();

        Set<String> seenSentences = new HashSet<>();

        try {
            JSONObject root = new JSONObject(content);

            // التأكد من لغة الملف
            String fileLanguage = root.optString(
                    "language",
                    expectedLanguage
            );

            if (!expectedLanguage.equalsIgnoreCase(fileLanguage)) {
                throw new IllegalArgumentException(
                        "لغة ملف الجمل لا تطابق اللغة المختارة"
                );
            }

            JSONArray categories =
                    root.optJSONArray("categories");

            if (categories == null) {
                return new ArrayList<>();
            }

            for (int i = 0; i < categories.length(); i++) {

                JSONObject categoryJson =
                        categories.optJSONObject(i);

                if (categoryJson == null) {
                    continue;
                }

                String id = categoryJson
                        .optString("id", "")
                        .trim();

                String title = categoryJson
                        .optString("title", "")
                        .trim();

                String emoji = categoryJson.optString(
                        "emoji",
                        "💬"
                );

                if (id.isEmpty() || title.isEmpty()) {
                    continue;
                }

                CategoryBuilder category =
                        categoryMap.get(id);

                if (category == null) {
                    category = new CategoryBuilder(
                            id,
                            title,
                            emoji
                    );

                    categoryMap.put(id, category);
                }

                JSONArray sentences =
                        categoryJson.optJSONArray("sentences");

                if (sentences == null) {
                    continue;
                }

                for (int j = 0; j < sentences.length(); j++) {

                    JSONObject sentenceJson =
                            sentences.optJSONObject(j);

                    if (sentenceJson == null) {
                        continue;
                    }

                    int sentenceId =
                            sentenceJson.optInt("id", j + 1);

                    String sentence = sentenceJson
                            .optString("sentence", "")
                            .trim();

                    String meaning = sentenceJson
                            .optString("meaning", "")
                            .trim();

                    String pronunciation = sentenceJson
                            .optString("pronunciation", "")
                            .trim();

                    String level = sentenceJson
                            .optString("level", "A1")
                            .trim();

                    if (sentence.isEmpty()
                            || meaning.isEmpty()) {
                        continue;
                    }

                    // منع تكرار الجملة بنفس الترجمة
                    String uniqueKey =
                            sentence.toLowerCase(Locale.ROOT)
                                    + "|"
                                    + meaning.toLowerCase(Locale.ROOT);

                    if (seenSentences.add(uniqueKey)) {

                        category.sentences.add(
                                new LibrarySentence(
                                        sentenceId,
                                        sentence,
                                        meaning,
                                        pronunciation,
                                        level
                                )
                        );
                    }
                }
            }

        } catch (JSONException exception) {

            throw new IllegalArgumentException(
                    "ملف الجمل JSON غير صحيح",
                    exception
            );
        }

        // تجهيز النتيجة النهائية
        List<SentenceCategory> result =
                new ArrayList<>();

        for (CategoryBuilder category :
                categoryMap.values()) {

            if (!category.sentences.isEmpty()) {

                result.add(
                        new SentenceCategory(
                                category.id,
                                category.title,
                                category.emoji,
                                new ArrayList<>(category.sentences)
                        )
                );
            }
        }

        return result;
    }

    // الحصول على مجموعة معينة
    public static SentenceCategory getCategory(
            Context context,
            String languageId,
            String categoryId
    ) {

        List<SentenceCategory> categories =
                loadCategories(context, languageId);

        for (SentenceCategory category : categories) {

            if (category.id.equals(categoryId)) {
                return category;
            }
        }

        return null;
    }

    // حساب إجمالي الجمل
    public static int getTotalSentences(
            Context context,
            String languageId
    ) {

        List<SentenceCategory> categories =
                loadCategories(context, languageId);

        int total = 0;

        for (SentenceCategory category : categories) {
            total += category.sentences.size();
        }

        return total;
    }
}
