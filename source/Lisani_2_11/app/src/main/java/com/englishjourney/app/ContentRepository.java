
package com.englishjourney.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ContentRepository {

    private ContentRepository() {
    }

    // بيانات الكلمة
    public static final class LibraryWord {

        public final String word;
        public final String meaning;
        public final String pronunciation;

        public LibraryWord(
                String word,
                String meaning,
                String pronunciation
        ) {
            this.word = word;
            this.meaning = meaning;
            this.pronunciation = pronunciation;
        }
    }

    // بيانات مجموعة الكلمات
    public static final class LibraryCategory {

        public final String id;
        public final String title;
        public final String emoji;
        public final List<LibraryWord> words;

        public LibraryCategory(
                String id,
                String title,
                String emoji,
                List<LibraryWord> words
        ) {
            this.id = id;
            this.title = title;
            this.emoji = emoji;
            this.words = words;
        }
    }

    // تجميع الكلمات مؤقتا
    private static final class CategoryBuilder {

        String id;
        String title;
        String emoji;

        List<LibraryWord> words = new ArrayList<>();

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

    // تحديد اللغة
    private static String getLanguageFolder(
            String languageId
    ) {

        if (languageId == null) {
            throw new IllegalArgumentException(
                    "يجب اختيار لغة"
            );
        }

        String language = languageId.trim();

        if (language.equalsIgnoreCase("en")
                || language.equalsIgnoreCase("english")) {
            return "english";
        }

        if (language.equalsIgnoreCase("fr")
                || language.equalsIgnoreCase("french")) {
            return "french";
        }
        if (language.equalsIgnoreCase("de")
                || language.equalsIgnoreCase("german")) {
            return "german";
        }
        if (language.equalsIgnoreCase("it")
                || language.equalsIgnoreCase("italian")) {
            return "italian";
        }

        throw new IllegalArgumentException(
                "اللغة غير مدعومة"
        );
    }

    // تجهيز أسماء ملفات الكلمات
    private static String[] getFileNames() {

        String[] names = new String[11];

        names[0] = "words.json";

        for (int i = 1; i <= 10; i++) {

            String number;

            if (i < 10) {
                number = "0" + i;
            } else {
                number = String.valueOf(i);
            }

            names[i] = "words_" + number + ".json";
        }

        return names;
    }

    // قراءة ملف من assets
    private static String readAsset(
            Context context,
            String path
    ) {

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
                    StandardCharsets.UTF_8
            );

        } catch (IOException exception) {

            return null;

        } finally {

            if (input != null) {

                try {
                    input.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    // تحميل الكلمات الخاصة باللغة المختارة
    public static List<LibraryCategory> loadWordCategories(
            Context context,
            String languageId
    ) {

        String folder = getLanguageFolder(languageId);

        String expectedLanguage;

        if (folder.equals("english")) {
            expectedLanguage = "en";
        } else if (folder.equals("french")) {
            expectedLanguage = "fr";
        } else if (folder.equals("german")) {
            expectedLanguage = "de";
        } else {
            expectedLanguage = "it";
        }

        LinkedHashMap<String, CategoryBuilder> categoryMap =
                new LinkedHashMap<>();

        Set<String> seenWords = new HashSet<>();

        String[] fileNames = getFileNames();

        for (String fileName : fileNames) {

            String path =
                    "content/" + folder + "/" + fileName;

            String content = readAsset(context, path);

            if (content == null) {
                continue;
            }

            JSONObject json;

            try {

                json = new JSONObject(content);

            } catch (JSONException exception) {

                throw new IllegalArgumentException(
                        "تنسيق JSON غير صحيح في الملف: " + fileName,
                        exception
                );
            }

            // التأكد من اللغة
            String fileLanguage = json.optString(
                    "language",
                    expectedLanguage
            );

            if (!expectedLanguage.equalsIgnoreCase(fileLanguage)) {

                throw new IllegalArgumentException(
                        "اللغة داخل الملف غير مطابقة للمجلد: "
                                + fileName
                );
            }

            JSONArray categories =
                    json.optJSONArray("categories");

            if (categories == null) {
                continue;
            }

            for (
                    int categoryIndex = 0;
                    categoryIndex < categories.length();
                    categoryIndex++
            ) {

                JSONObject categoryJson =
                        categories.optJSONObject(categoryIndex);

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
                        "📚"
                );

                if (id.isEmpty() || title.isEmpty()) {
                    continue;
                }

                // الحصول على المجموعة أو إنشاؤها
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

                JSONArray words =
                        categoryJson.optJSONArray("words");

                if (words == null) {
                    continue;
                }

                for (
                        int wordIndex = 0;
                        wordIndex < words.length();
                        wordIndex++
                ) {

                    JSONObject wordJson =
                            words.optJSONObject(wordIndex);

                    if (wordJson == null) {
                        continue;
                    }

                    String word = wordJson
                            .optString("word", "")
                            .trim();

                    String meaning = wordJson
                            .optString("meaning", "")
                            .trim();

                    String pronunciation = wordJson
                            .optString("pronunciation", "")
                            .trim();

                    if (word.isEmpty() || meaning.isEmpty()) {
                        continue;
                    }

                    // منع تكرار الكلمة بنفس المعنى
                    String uniqueKey =
                            word.toLowerCase(Locale.ROOT)
                                    + "|"
                                    + meaning.toLowerCase(Locale.ROOT);

                    if (seenWords.add(uniqueKey)) {

                        category.words.add(
                                new LibraryWord(
                                        word,
                                        meaning,
                                        pronunciation
                                )
                        );
                    }
                }
            }
        }

        // تحويل البيانات للقائمة النهائية
        List<LibraryCategory> result =
                new ArrayList<>();

        for (CategoryBuilder category :
                categoryMap.values()) {

            if (!category.words.isEmpty()) {

                result.add(
                        new LibraryCategory(
                                category.id,
                                category.title,
                                category.emoji,
                                new ArrayList<>(category.words)
                        )
                );
            }
        }

        return result;
    }

    // الحصول على مجموعة واحدة
    public static LibraryCategory getCategory(
            Context context,
            String languageId,
            String categoryId
    ) {

        List<LibraryCategory> categories =
                loadWordCategories(context, languageId);

        for (LibraryCategory category : categories) {

            if (category.id.equals(categoryId)) {
                return category;
            }
        }

        return null;
    }

    // حساب عدد الكلمات
    public static int getTotalWords(
            Context context,
            String languageId
    ) {

        List<LibraryCategory> categories =
                loadWordCategories(context, languageId);

        int total = 0;

        for (LibraryCategory category : categories) {

            total += category.words.size();
        }

        return total;
    }
}
