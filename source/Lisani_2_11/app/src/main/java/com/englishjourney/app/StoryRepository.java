package com.englishjourney.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Loads short interactive stories kept as editable JSON assets. */
public final class StoryRepository {
    private StoryRepository() { }

    public static final class StoryScene {
        public final String text;
        public final String translation;
        public final String translationEnglish;
        public final String question;
        public final String questionEnglish;
        public final List<String> options;
        public final int answerIndex;
        public final String explanation;
        public final String explanationEnglish;

        StoryScene(String text, String translation, String translationEnglish,
                   String question, String questionEnglish, List<String> options,
                   int answerIndex, String explanation, String explanationEnglish) {
            this.text = text;
            this.translation = translation;
            this.translationEnglish = translationEnglish;
            this.question = question;
            this.questionEnglish = questionEnglish;
            this.options = Collections.unmodifiableList(new ArrayList<>(options));
            this.answerIndex = answerIndex;
            this.explanation = explanation;
            this.explanationEnglish = explanationEnglish;
        }
    }

    public static final class Story {
        public final String id;
        public final String title;
        public final String summary;
        public final String level;
        public final List<StoryScene> scenes;

        Story(String id, String title, String summary, String level, List<StoryScene> scenes) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.level = level;
            this.scenes = Collections.unmodifiableList(new ArrayList<>(scenes));
        }
    }

    public static List<Story> loadStories(Context context, String languageId) throws Exception {
        String folder = folderFor(languageId);
        String expectedLanguage = languageCodeForFolder(folder);
        String path = "content/" + folder + "/stories.json";
        String json = readAsset(context, path);
        JSONObject root = new JSONObject(json);
        String declaredLanguage = root.optString("language", expectedLanguage);
        if (!expectedLanguage.equalsIgnoreCase(declaredLanguage)) {
            throw new IllegalArgumentException("لغة ملف القصص لا تطابق اللغة المختارة: " + path);
        }
        JSONArray sourceStories = root.optJSONArray("stories");
        ArrayList<Story> stories = new ArrayList<>();
        if (sourceStories == null) return stories;

        for (int i = 0; i < sourceStories.length(); i++) {
            JSONObject sourceStory = sourceStories.optJSONObject(i);
            if (sourceStory == null) continue;
            String id = sourceStory.optString("id", "").trim();
            String title = sourceStory.optString("title", "").trim();
            String summary = sourceStory.optString("summary", "").trim();
            String level = sourceStory.optString("level", "A1").trim();
            JSONArray sourceScenes = sourceStory.optJSONArray("scenes");
            if (id.isEmpty() || title.isEmpty() || sourceScenes == null || sourceScenes.length() == 0) continue;

            ArrayList<StoryScene> scenes = new ArrayList<>();
            for (int j = 0; j < sourceScenes.length(); j++) {
                JSONObject sourceScene = sourceScenes.optJSONObject(j);
                if (sourceScene == null) continue;
                String text = sourceScene.optString("text", "").trim();
                String translation = sourceScene.optString("translation", "").trim();
                String translationEnglish = sourceScene.optString("translation_en", translation).trim();
                String question = sourceScene.optString("question", "").trim();
                String questionEnglish = sourceScene.optString("question_en", question).trim();
                String explanation = sourceScene.optString("explanation", "").trim();
                String explanationEnglish = sourceScene.optString("explanation_en", explanation).trim();
                JSONArray sourceOptions = sourceScene.optJSONArray("options");
                int answerIndex = sourceScene.optInt("answer", -1);
                if (text.isEmpty() || question.isEmpty() || sourceOptions == null || sourceOptions.length() < 2) continue;
                ArrayList<String> options = new ArrayList<>();
                for (int k = 0; k < sourceOptions.length(); k++) {
                    String option = sourceOptions.optString(k, "").trim();
                    if (!option.isEmpty()) options.add(option);
                }
                if (answerIndex < 0 || answerIndex >= options.size()) continue;
                String correctOption = options.get(answerIndex);
                Collections.shuffle(options);
                int shuffledAnswerIndex = options.indexOf(correctOption);
                scenes.add(new StoryScene(text, translation, translationEnglish,
                        question, questionEnglish, options, shuffledAnswerIndex, explanation, explanationEnglish));
            }
            if (!scenes.isEmpty()) stories.add(new Story(id, title, summary, level, scenes));
        }
        return stories;
    }

    private static String folderFor(String id) {
        if (id == null) throw new IllegalArgumentException("لم يتم اختيار لغة");
        switch (id.toLowerCase(java.util.Locale.ROOT)) {
            case "en": case "english": return "english";
            case "fr": case "french": return "french";
            case "de": case "german": return "german";
            case "it": case "italian": return "italian";
            default: throw new IllegalArgumentException("اللغة غير مدعومة: " + id);
        }
    }

    private static String languageCodeForFolder(String folder) {
        switch (folder) {
            case "french": return "fr";
            case "german": return "de";
            case "italian": return "it";
            default: return "en";
        }
    }

    private static String readAsset(Context context, String path) throws IOException {
        try (InputStream input = context.getAssets().open(path);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
