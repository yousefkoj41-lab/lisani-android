package com.englishjourney.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.InputType;
import java.text.Normalizer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Lisani - native Android implementation.
 * This version deliberately uses Android SDK views only, so it does not need
 * Jetpack Compose, Kotlin plugins, or third-party UI libraries.
 */
public class MainActivity extends Activity {

    // Lisani 2.11 visual identity: deep petrol, fresh teal, warm gold and soft ivory.
    private static final int NAVY = Color.rgb(16, 42, 53);       // #102A35
    private static final int PRIMARY = Color.rgb(13, 143, 132);  // #0D8F84
    private static final int BLUE = Color.rgb(52, 115, 131);    // #347383
    private static final int GOLD = Color.rgb(222, 178, 86);    // #DEB256
    private static final int BACKGROUND = Color.rgb(246, 249, 247); // #F6F9F7
    private static final int MUTED = Color.rgb(97, 117, 120);   // #617578
    private static final int WHITE = Color.WHITE;
    private static final int SUCCESS = Color.rgb(24, 132, 107);
    private static final int RED = Color.rgb(198, 83, 92);
    private static final int SOFT_BORDER = Color.rgb(220, 232, 227);
    private static final int SOFT_SUCCESS = Color.rgb(229, 245, 238);
    private static final int SOFT_ERROR = Color.rgb(252, 237, 237);
    private static final int LAVENDER = Color.rgb(229, 243, 239); // soft mint, kept as a legacy constant name
    private static final int APRICOT = Color.rgb(251, 242, 222);
    private static final Typeface UI_FONT = Typeface.create("sans-serif-rounded", Typeface.NORMAL);
    private static final Typeface UI_FONT_BOLD = Typeface.create("sans-serif-rounded", Typeface.BOLD);
    private static final int PAGE_SIZE = 30;
    private static final int REQUEST_SPEECH_RECOGNITION = 7401;

    private static final String[] LANGUAGE_IDS = {"en", "fr", "de", "it"};
    private static final String[] LANGUAGE_AR = {"الإنجليزية", "الفرنسية", "الألمانية", "الإيطالية"};
    private static final String[] LANGUAGE_NATIVE = {"English", "Français", "Deutsch", "Italiano"};
    private static final String[] LANGUAGE_FLAGS = {"🇬🇧", "🇫🇷", "🇩🇪", "🇮🇹"};

    private SharedPreferences preferences;
    private LisaniDatabaseHelper database;
    private String learnerId = "";
    private LinearLayout page;
    private LinearLayout pageContent;
    private Runnable backAction;
    private String interfaceLanguage = "ar";
    private String learningLanguage = "en";
    private String learnerName = "";
    private String learnerAge = "";
    private String voiceGender = "default";
    private String currentScreen = "";
    private String activeTab = "home";
    private boolean quizSessionActive = false;

    private TextToSpeech textToSpeech;
    private boolean ttsReady = false;
    private SoundPool soundPool;
    private int correctSoundId;
    private int wrongSoundId;
    private boolean correctSoundLoaded;
    private boolean wrongSoundLoaded;
    private int pendingFeedback;

    private List<QuizQuestion> activeQuiz = new ArrayList<>();
    private int quizIndex = 0;
    private int quizScore = 0;
    private String selectedAnswer = null;
    private String activeQuizTitle = "";
    private Runnable quizReturnAction;
    private boolean quizResultSaved = false;
    private boolean placementMode = false;
    private String pendingPronunciationText = "";
    private String pendingPronunciationMeaning = "";
    private JSONObject cachedContentCatalog;

    // Interactive story session state.
    private StoryRepository.Story activeStory;
    private int activeStorySceneIndex = 0;
    private int activeStoryScore = 0;
    private int selectedStoryOption = -1;

    // Listening dictation and writing challenge state.
    private String pendingListeningText = "";
    private String pendingListeningMeaning = "";
    private String pendingWritingText = "";
    private String pendingWritingMeaning = "";
    private EditText listeningAnswerInput;
    private EditText writingAnswerInput;

    private static final class TermEntry {
        final String term;
        final String meaning;
        TermEntry(String term, String meaning) {
            this.term = term;
            this.meaning = meaning;
        }
    }

    private static final class QuizQuestion {
        final String prompt;
        final String correctAnswer;
        final List<String> options;
        final String reviewKey;
        QuizQuestion(String prompt, String correctAnswer, List<String> options) {
            this(prompt, correctAnswer, options, prompt);
        }
        QuizQuestion(String prompt, String correctAnswer, List<String> options, String reviewKey) {
            this.prompt = prompt;
            this.correctAnswer = correctAnswer;
            this.options = options;
            this.reviewKey = reviewKey == null ? prompt : reviewKey;
        }
    }

    private static final class ConversationTurn {
        final String place;
        final String prompt;
        final String meaning;
        final String[] options;
        final int correctIndex;
        final String response;
        ConversationTurn(String place, String prompt, String meaning, String[] options,
                         int correctIndex, String response) {
            this.place = place;
            this.prompt = prompt;
            this.meaning = meaning;
            ArrayList<String> shuffled = new ArrayList<>();
            Collections.addAll(shuffled, options);
            String correctOption = options[correctIndex];
            Collections.shuffle(shuffled);
            this.options = shuffled.toArray(new String[0]);
            this.correctIndex = shuffled.indexOf(correctOption);
            this.response = response;
        }
    }

    private static final class JourneyStop {
        final String city;
        final String country;
        final String place;
        final String prompt;
        final String meaning;
        final String[] options;
        final int correctIndex;
        final String explanation;
        JourneyStop(String city, String country, String place, String prompt, String meaning,
                    String[] options, int correctIndex, String explanation) {
            this.city = city;
            this.country = country;
            this.place = place;
            this.prompt = prompt;
            this.meaning = meaning;
            ArrayList<String> shuffled = new ArrayList<>();
            Collections.addAll(shuffled, options);
            String correctOption = options[correctIndex];
            Collections.shuffle(shuffled);
            this.options = shuffled.toArray(new String[0]);
            this.correctIndex = shuffled.indexOf(correctOption);
            this.explanation = explanation;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences("english_journey_native", MODE_PRIVATE);
        learnerId = preferences.getString("learner_id", "");
        if (learnerId == null || learnerId.trim().isEmpty()) {
            learnerId = UUID.randomUUID().toString();
            preferences.edit().putString("learner_id", learnerId).apply();
        }
        // Arabic is the only application interface language in this release.
        // Override any previous saved English UI preference during upgrade.
        interfaceLanguage = "ar";
        preferences.edit().putString("interface_language", "ar").apply();
        learningLanguage = preferences.getString("learning_language", "");
        learnerName = preferences.getString("learner_name", "");
        learnerAge = preferences.getString("learner_age", "");
        voiceGender = preferences.getString("voice_gender", "default");
        database = new LisaniDatabaseHelper(this);
        syncAllSavedDataToDatabase();
        initSpeech();
        initFeedbackSounds();
        routeToFirstScreen();
    }

    /** Mirrors legacy SharedPreferences learning data into the structured SQLite database.
     * Keeping SharedPreferences during this release preserves compatibility with installed copies.
     */
    private void syncAllSavedDataToDatabase() {
        if (database == null) return;
        database.saveProfile(learnerId, learnerName, learnerAge, interfaceLanguage, "learner");
        for (String language : LANGUAGE_IDS) {
            syncLanguageProgressToDatabase(language);
            try {
                JSONArray mistakes = new JSONArray(preferences.getString("mistake_log_" + language, "[]"));
                database.syncMistakesFromJson(learnerId, language, mistakes);
            } catch (Exception ignored) { }
            try {
                JSONArray reviews = new JSONArray(preferences.getString("smart_review_" + language, "[]"));
                database.syncReviewItemsFromJson(learnerId, language, reviews);
            } catch (Exception ignored) { }
            for (int day = 0; day < 30; day++) {
                LocalDate date = LocalDate.now().minusDays(day);
                int count = preferences.getInt("daily_quizzes_" + language + "_" + date, 0);
                if (count > 0) database.setDailyQuizCount(learnerId, language, date.toString(), count);
            }
        }
    }

    private void syncLanguageProgressToDatabase(String language) {
        if (database == null || preferences == null) return;
        int placement = preferences.getInt("placement_level_" + language, -1);
        int adaptive = preferences.getInt("adaptive_level_" + language, placement);
        database.saveProgress(learnerId, language,
                preferences.getInt("coins_" + language, 0),
                preferences.getInt("completed_" + language, 0),
                preferences.getInt("questions_total_" + language, 0),
                preferences.getInt("questions_correct_" + language, 0),
                preferences.getInt("streak_" + language, 0),
                preferences.getString("last_study_" + language, ""),
                placement, adaptive,
                preferences.getInt("stories_completed_" + language, 0),
                preferences.getInt("listening_attempts_" + language, 0),
                preferences.getInt("listening_success_" + language, 0),
                preferences.getInt("writing_attempts_" + language, 0),
                preferences.getInt("writing_success_" + language, 0),
                preferences.getInt("pronunciation_attempts_" + language, 0),
                preferences.getInt("pronunciation_best_" + language, 0),
                preferences.getInt("conversation_sessions_" + language, 0),
                preferences.getInt("journey_stage_" + language, 0));
    }

    private void persistCurrentProgressToDatabase() {
        if (database != null && learningLanguage != null && !learningLanguage.isEmpty()) {
            syncLanguageProgressToDatabase(learningLanguage);
        }
    }

    private void routeToFirstScreen() {
        // New learners see the Arabic welcome screen first; returning learners resume setup or learning.
        boolean hasLanguage = learningLanguage != null && !learningLanguage.trim().isEmpty();
        boolean hasName = learnerName != null && !learnerName.trim().isEmpty();
        if (!hasLanguage && !hasName) {
            showIntroWelcome();
        } else if (!hasLanguage) {
            showLearningLanguage();
        } else if (!hasName) {
            showProfile();
        } else {
            showWelcome();
        }
    }

    private boolean isEnglishUi() {
        // Kept as a compatibility helper for existing bilingual content fields.
        // Application navigation, labels and layout are Arabic-only.
        return false;
    }

    private String tr(String arabic, String english) {
        return isEnglishUi() ? english : arabic;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, int borderColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(22));
        if (borderColor != 0) drawable.setStroke(dp(1), borderColor);
        return drawable;
    }

    private GradientDrawable gradient(int startColor, int endColor, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{startColor, endColor});
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private TextView makeLabel(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text == null ? "" : text);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setTypeface(bold ? UI_FONT_BOLD : UI_FONT);
        view.setIncludeFontPadding(true);
        return view;
    }
    private RippleDrawable rippleBackground(int baseColor, int borderColor) {
        return new RippleDrawable(
                ColorStateList.valueOf(Color.argb(36, 38, 50, 56)),
                rounded(baseColor, borderColor),
                rounded(Color.WHITE, 0));
    }

    private void animateEntry(View view) {
        if (view == null) return;
        int order = pageContent == null ? 0 : pageContent.getChildCount();
        view.setAlpha(0f);
        view.setTranslationY(dp(10));
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(Math.min(order * 18L, 220L))
                .setDuration(260L)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void attachPressAnimation(View view) {
        view.setOnTouchListener((target, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                target.animate().scaleX(0.985f).scaleY(0.985f)
                        .setDuration(90L).setInterpolator(new DecelerateInterpolator()).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                target.animate().scaleX(1f).scaleY(1f)
                        .setDuration(130L).setInterpolator(new DecelerateInterpolator()).start();
            }
            return false;
        });
    }

    private void initFeedbackSounds() {
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(attributes)
                .build();
        soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status == 0) {
                if (sampleId == correctSoundId) correctSoundLoaded = true;
                if (sampleId == wrongSoundId) wrongSoundLoaded = true;
                if (pendingFeedback == 1 && correctSoundLoaded) {
                    pendingFeedback = 0;
                    playLoadedFeedback(true);
                } else if (pendingFeedback == -1 && wrongSoundLoaded) {
                    pendingFeedback = 0;
                    playLoadedFeedback(false);
                }
            }
        });
        correctSoundId = soundPool.load(this, R.raw.feedback_correct, 1);
        wrongSoundId = soundPool.load(this, R.raw.feedback_wrong, 1);
    }

    private void beginPage(String title, Runnable back) {
        currentScreen = title;
        backAction = back;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(BACKGROUND);
        scrollView.setClipToPadding(false);
        scrollView.setVerticalScrollBarEnabled(false);

        pageContent = new LinearLayout(this);
        pageContent.setOrientation(LinearLayout.VERTICAL);
        pageContent.setPadding(dp(18), dp(14), dp(18), dp(30));
        pageContent.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scrollView.addView(pageContent, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (shouldShowBottomNavigation(title)) {
            LinearLayout navHolder = new LinearLayout(this);
            navHolder.setOrientation(LinearLayout.VERTICAL);
            navHolder.setPadding(dp(14), dp(5), dp(14), dp(9));
            navHolder.setBackgroundColor(BACKGROUND);
            navHolder.addView(createBottomNavigation(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(navHolder);
        }
        setContentView(root);

        scrollView.setAlpha(0f);
        scrollView.setTranslationY(dp(8));
        scrollView.animate().alpha(1f).translationY(0f)
                .setDuration(260L).setInterpolator(new DecelerateInterpolator()).start();

        if (back != null) {
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            TextView backChip = makeLabel("‹", 28, PRIMARY, true);
            backChip.setGravity(Gravity.CENTER);
            backChip.setBackground(rounded(WHITE, SOFT_BORDER));
            backChip.setClickable(true);
            backChip.setFocusable(true);
            header.addView(backChip, new LinearLayout.LayoutParams(dp(42), dp(42)));
            backChip.setOnClickListener(v -> back.run());
            TextView heading = makeLabel(title, 21, NAVY, true);
            heading.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
            titleParams.setMargins(dp(12), 0, 0, 0);
            header.addView(heading, titleParams);
            addContainer(header);
            addSpace(7);
        } else if (title != null && !title.trim().isEmpty() && !"الرئيسية".equals(title)) {
            addText(title, 22, NAVY, true, Gravity.START);
            addSpace(4);
        }
    }

    private boolean shouldShowBottomNavigation(String title) {
        if (learnerName == null || learnerName.trim().isEmpty()) return false;
        String value = title == null ? "" : title.toLowerCase(Locale.ROOT);
        return !quizSessionActive
                && !value.contains("lisani") && !value.contains("لِساني")
                && !value.contains("اختر اللغة") && !value.contains("اختار اللغة")
                && !value.contains("choose the language")
                && !value.contains("اختبار") && !value.contains("quiz")
                && !value.contains("نتيجة") && !value.contains("result");
    }

    private LinearLayout createBottomNavigation() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(8), dp(7), dp(8), dp(7));
        bar.setBackground(rounded(NAVY, 0));
        bar.setElevation(dp(10));
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        addNavigationItem(bar, "home", "⌂", "الرئيسية", this::showHome);
        addNavigationItem(bar, "learn", "▤", "التعلّم", this::showLearningHub);
        addNavigationItem(bar, "progress", "◈", "تقدمي", this::showProgress);
        addNavigationItem(bar, "settings", "⚙", "الإعدادات", this::showSettings);
        return bar;
    }

    private void addNavigationItem(LinearLayout bar, String tab, String symbol, String label, Runnable action) {
        boolean selected = tab.equals(activeTab);
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(2), dp(5), dp(2), dp(5));
        item.setBackground(selected ? rounded(PRIMARY, 0) : rippleBackground(NAVY, 0));
        item.setClickable(true);
        item.setFocusable(true);

        TextView icon = makeLabel(symbol, 19, selected ? WHITE : Color.rgb(190, 211, 207), true);
        icon.setGravity(Gravity.CENTER);
        TextView caption = makeLabel(label, 10, selected ? WHITE : Color.rgb(190, 211, 207), selected);
        caption.setGravity(Gravity.CENTER);
        item.addView(icon);
        item.addView(caption);
        attachPressAnimation(item);
        item.setOnClickListener(v -> { if (!selected) action.run(); });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(56), 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        bar.addView(item, params);
    }

    private void addText(String text, int size, int color, boolean bold, int gravity) {
        TextView view = new TextView(this);
        view.setTypeface(UI_FONT);
        view.setText(text == null ? "" : text);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setGravity(gravity);
        view.setIncludeFontPadding(true);
        view.setTypeface(bold ? UI_FONT_BOLD : UI_FONT);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(6);
        pageContent.addView(view, params);
        animateEntry(view);
    }

    private void addSpace(int heightDp) {
        View spacer = new View(this);
        pageContent.addView(spacer, new LinearLayout.LayoutParams(1, dp(heightDp)));
    }

    private void addButton(String text, int color, Runnable action) {
        Button button = new Button(this);
        button.setTypeface(UI_FONT_BOLD);
        button.setText(text);
        button.setTextColor(color == GOLD ? NAVY : WHITE);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setBackground(rounded(color, 0));
        button.setPadding(dp(16), dp(11), dp(16), dp(11));
        button.setMinHeight(dp(52));
        button.setElevation(dp(2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(11);
        pageContent.addView(button, params);
        animateEntry(button);
        attachPressAnimation(button);
        button.setOnClickListener(v -> action.run());
    }

    private void addCard(String emoji, String title, String subtitle, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(rippleBackground(WHITE, SOFT_BORDER));
        card.setElevation(dp(2));
        card.setClickable(action != null);
        card.setFocusable(action != null);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView icon = makeLabel(emoji, 24, NAVY, false);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(rounded(LAVENDER, 0));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        iconParams.setMargins(0, 0, 0, 0);
        card.addView(icon, iconParams);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        texts.setPadding(dp(12), 0, dp(8), 0);
        TextView titleView = makeLabel(title, 15, NAVY, true);
        TextView subtitleView = makeLabel(subtitle, 11, MUTED, false);
        texts.addView(titleView);
        if (subtitle != null && !subtitle.isEmpty()) {
            LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subParams.topMargin = dp(3);
            texts.addView(subtitleView, subParams);
        }
        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView arrow = makeLabel("‹", 25, Color.rgb(137, 163, 160), true);
        arrow.setGravity(Gravity.CENTER);
        card.addView(arrow, new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(11);
        pageContent.addView(card, params);
        animateEntry(card);
        if (action != null) {
            attachPressAnimation(card);
            card.setOnClickListener(v -> action.run());
        }
    }

    private EditText addEditText(String hint, String value, boolean numeric) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setText(value == null ? "" : value);
        edit.setHint(hint);
        edit.setTextSize(16);
        edit.setTypeface(UI_FONT);
        edit.setPadding(dp(12), dp(10), dp(12), dp(10));
        edit.setBackground(rounded(WHITE, SOFT_BORDER));
        if (numeric) edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        else edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        pageContent.addView(edit, params);
        animateEntry(edit);
        return edit;
    }

    private EditText addMultilineEditText(String hint) {
        EditText edit = new EditText(this);
        edit.setHint(hint);
        edit.setTextSize(16);
        edit.setTypeface(UI_FONT);
        edit.setMinLines(3);
        edit.setMaxLines(5);
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setPadding(dp(13), dp(12), dp(13), dp(12));
        edit.setBackground(rounded(WHITE, SOFT_BORDER));
        edit.setLayoutDirection(isEnglishUi() ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(12);
        pageContent.addView(edit, params);
        animateEntry(edit);
        return edit;
    }

    private void showLearningLanguage() {
        activeTab = "";
        beginPage("اختار اللغة اللي عايز تتعلمها", null);
        addText("ابدأ رحلتك واختار اللغة المناسبة ليك. تقدر تغيّرها في أي وقت.",
                13, MUTED, false, Gravity.START);
        addSpace(8);
        for (int i = 0; i < LANGUAGE_IDS.length; i++) {
            final String id = LANGUAGE_IDS[i];
            final String name = LANGUAGE_AR[i];
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), dp(15), dp(16), dp(15));
            card.setBackground(rippleBackground(WHITE, SOFT_BORDER));
            card.setElevation(dp(2));
            card.setClickable(true);
            card.setFocusable(true);

            TextView flag = makeLabel(LANGUAGE_FLAGS[i], 30, NAVY, false);
            flag.setGravity(Gravity.CENTER);
            flag.setBackground(rounded(LAVENDER, 0));
            card.addView(flag, new LinearLayout.LayoutParams(dp(54), dp(54)));

            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.setPadding(0, 0, dp(13), 0);
            TextView arabic = makeLabel(name, 17, NAVY, true);
            TextView nativeName = makeLabel(LANGUAGE_NATIVE[i], 12, MUTED, false);
            labels.addView(arabic);
            LinearLayout.LayoutParams nativeParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nativeParams.topMargin = dp(3);
            labels.addView(nativeName, nativeParams);
            card.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView arrow = makeLabel("ابدأ  ‹", 12, PRIMARY, true);
            card.addView(arrow);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = dp(12);
            pageContent.addView(card, cardParams);
            animateEntry(card);
            attachPressAnimation(card);
            card.setOnClickListener(v -> {
                learningLanguage = id;
                preferences.edit().putString("learning_language", id).apply();
                if (learnerName == null || learnerName.trim().isEmpty()) showProfile();
                else showWelcome();
            });
        }
        addSpace(8);
        addText("واجهة لِساني عربية بالكامل، واختيار اللغة هنا خاص باللغة التي ستتعلمها فقط.",
                11, MUTED, false, Gravity.CENTER);
    }

    private void showProfile() {
        beginPage(tr("ملف المتعلم", "Learner profile"), null);
        addText(tr("اكتب اسمك لبدء رحلتك التعليمية.", "Enter your name to begin your learning journey."), 14, MUTED, false, Gravity.START);
        final EditText name = addEditText(tr("الاسم", "Name"), learnerName, false);
        final EditText age = addEditText(tr("العمر (اختياري)", "Age (optional)"), learnerAge, true);
        addButton(tr("ابدأ التعلم", "Start learning"), PRIMARY, () -> {
            String enteredName = name.getText().toString().trim();
            if (enteredName.isEmpty()) {
                Toast.makeText(this, tr("اكتب اسمك أولًا", "Please enter your name"), Toast.LENGTH_SHORT).show();
                return;
            }
            learnerName = enteredName;
            learnerAge = age.getText().toString().trim();
            preferences.edit().putString("learner_name", learnerName)
                    .putString("learner_age", learnerAge).apply();
            if (database != null) database.saveProfile(learnerId, learnerName, learnerAge, interfaceLanguage, "learner");
            showWelcome();
        });
    }

    private String languageName() {
        int index = languageIndex(learningLanguage);
        return isEnglishUi() ? LANGUAGE_NATIVE[index] : LANGUAGE_AR[index];
    }

    private int languageIndex(String id) {
        for (int i = 0; i < LANGUAGE_IDS.length; i++) if (LANGUAGE_IDS[i].equals(id)) return i;
        return 0;
    }

    private String languageFlag() {
        return LANGUAGE_FLAGS[languageIndex(learningLanguage)];
    }

    private String languageFolder() {
        switch (learningLanguage) {
            case "fr": return "french";
            case "de": return "german";
            case "it": return "italian";
            default: return "english";
        }
    }

    /** First screen shown to a new learner before choosing the language to study. */
    private void showIntroWelcome() {
        activeTab = "";
        beginPage("", null);
        addSpace(10);

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        brandRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        logo.setPadding(dp(7), dp(7), dp(7), dp(7));
        logo.setBackground(rounded(WHITE, SOFT_BORDER));
        brandRow.addView(logo, new LinearLayout.LayoutParams(dp(58), dp(58)));

        LinearLayout brandCopy = new LinearLayout(this);
        brandCopy.setOrientation(LinearLayout.VERTICAL);
        brandCopy.setPadding(0, 0, dp(12), 0);
        brandCopy.addView(makeLabel("لِساني", 23, NAVY, true));
        brandCopy.addView(makeLabel("رحلتك اليومية نحو لغة جديدة", 11, MUTED, false));
        brandRow.addView(brandCopy, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addContainer(brandRow);
        addSpace(15);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(22), dp(24), dp(22), dp(23));
        hero.setBackground(gradient(NAVY, BLUE, 30));
        hero.setElevation(dp(3));

        TextView badge = makeLabel("✦  تعلّم • تطوّر • انطلق", 11, GOLD, true);
        badge.setGravity(Gravity.CENTER_VERTICAL);
        hero.addView(badge);

        TextView title = makeLabel("كل لغة جديدة...\nتبدأ بخطوة", 29, WHITE, true);
        title.setGravity(Gravity.START);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(16);
        hero.addView(title, titleParams);

        TextView description = makeLabel(
                "ابدأ من الأساس، وتعلّم على مهلك، وتابع تقدّمك يومًا بعد يوم مع لِساني.",
                14, Color.rgb(226, 241, 237), false);
        description.setGravity(Gravity.START);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descriptionParams.topMargin = dp(10);
        hero.addView(description, descriptionParams);

        LinearLayout languageRow = new LinearLayout(this);
        languageRow.setOrientation(LinearLayout.HORIZONTAL);
        languageRow.setGravity(Gravity.CENTER);
        languageRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams languageRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        languageRowParams.topMargin = dp(21);
        hero.addView(languageRow, languageRowParams);
        String[] shortNames = {"إنجليزي", "فرنسي", "ألماني", "إيطالي"};
        for (int i = 0; i < LANGUAGE_IDS.length; i++) {
            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.VERTICAL);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(2), dp(8), dp(2), dp(8));
            chip.setBackground(rounded(Color.rgb(42, 91, 98), 0));
            TextView flag = makeLabel(LANGUAGE_FLAGS[i], 20, WHITE, false);
            flag.setGravity(Gravity.CENTER);
            chip.addView(flag);
            TextView languageName = makeLabel(shortNames[i], 9, WHITE, true);
            languageName.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nameParams.topMargin = dp(3);
            chip.addView(languageName, nameParams);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            chipParams.setMargins(dp(3), 0, dp(3), 0);
            languageRow.addView(chip, chipParams);
        }
        addContainer(hero);

        addSectionTitle("تعلّم بطريقة تناسبك", "كل اللي تحتاجه عشان تبدأ وتستمر في مكان واحد.");
        addCard("📚", "دروس واضحة وقصيرة", "ابدأ بالحروف والكلمات والجمل خطوة بخطوة", nullAction());
        addCard("🎧", "استمع وتمرّن", "اسمع النطق وجرّب بنفسك", nullAction());
        addCard("📈", "تابع تقدّمك", "اختبارات ومراجعة تساعدك تعرف مستواك", nullAction());

        addSpace(9);
        addButton("ابدأ رحلتك الآن  ←", PRIMARY, this::showLearningLanguage);
        addText("واجهة عربية بالكامل  •  أربع لغات للتعلّم", 11, MUTED, false, Gravity.CENTER);
    }

    /** Personalized welcome shown after the learner has completed the initial setup. */
    private void showWelcome() {
        activeTab = "";
        beginPage("رحلتك مع لِساني", null);
        addSpace(8);

        LinearLayout welcomePanel = new LinearLayout(this);
        welcomePanel.setOrientation(LinearLayout.VERTICAL);
        welcomePanel.setGravity(Gravity.CENTER);
        welcomePanel.setPadding(dp(22), dp(25), dp(22), dp(23));
        welcomePanel.setBackground(gradient(NAVY, PRIMARY, 28));
        welcomePanel.setElevation(dp(4));

        ImageView mark = new ImageView(this);
        mark.setImageResource(R.mipmap.ic_launcher);
        mark.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        mark.setPadding(dp(5), dp(5), dp(5), dp(5));
        mark.setBackground(rounded(WHITE, 0));
        welcomePanel.addView(mark, new LinearLayout.LayoutParams(dp(76), dp(76)));

        TextView eyebrow = makeLabel("أهلًا بيك في رحلتك الجديدة", 12, GOLD, true);
        eyebrow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams eyebrowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eyebrowParams.topMargin = dp(13);
        welcomePanel.addView(eyebrow, eyebrowParams);

        TextView greeting = makeLabel("أهلًا يا " + learnerName + "! 👋", 25, WHITE, true);
        greeting.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams greetingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        greetingParams.topMargin = dp(7);
        welcomePanel.addView(greeting, greetingParams);

        TextView message = makeLabel("خطوتك القادمة في تعلّم " + languageName()
                + " مستنياك. خصّص دقائق كل يوم، وهتلاحظ تقدّمك.", 13,
                Color.rgb(226, 241, 237), false);
        message.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = dp(9);
        messageParams.bottomMargin = dp(18);
        welcomePanel.addView(message, messageParams);

        Button start = new Button(this);
        start.setTypeface(UI_FONT_BOLD);
        start.setText("يلا نبدأ التعلّم  ←");
        start.setTextColor(NAVY);
        start.setTextSize(15);
        start.setAllCaps(false);
        start.setBackground(rounded(GOLD, 0));
        start.setMinHeight(dp(52));
        welcomePanel.addView(start, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        attachPressAnimation(start);
        start.setOnClickListener(v -> showHome());
        addContainer(welcomePanel);

        addSectionTitle("رحلتك في لِساني", "اتعلّم، جرّب، وارجع راجع اللي فاتك.");
        addCard("📚", "دروس تناسب مستواك", "ابدأ من القسم اللي تحب تتعلمه", nullAction());
        addCard("🎯", "تدريبات واختبارات", "قِس تقدّمك بعد كل خطوة", nullAction());
        addCard("🧠", "مراجعة مستمرة", "ارجع للكلمات اللي محتاجة تدريب", nullAction());
        addButton("اختيار لغة تعلّم أخرى", BLUE, this::showLearningLanguage);
    }

    private void addHomeBrandHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(2), 0, dp(13));
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(46), dp(46));
        header.addView(logo, logoParams);

        LinearLayout brandText = new LinearLayout(this);
        brandText.setOrientation(LinearLayout.VERTICAL);
        brandText.setPadding(0, 0, dp(10), 0);
        TextView brand = makeLabel("لِساني", 19, NAVY, true);
        TextView tagline = makeLabel("خطوتك اليومية نحو لغة جديدة", 10, MUTED, false);
        brandText.addView(brand);
        brandText.addView(tagline);
        header.addView(brandText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView language = makeLabel(languageFlag() + "  " + languageName() + "  ▾", 11, NAVY, true);
        language.setGravity(Gravity.CENTER);
        language.setPadding(dp(11), dp(9), dp(11), dp(9));
        language.setBackground(rounded(WHITE, SOFT_BORDER));
        language.setClickable(true);
        language.setOnClickListener(v -> showLearningLanguage());
        header.addView(language);
        addContainer(header);
    }

    private void addSectionTitle(String title, String subtitle) {
        addSpace(13);
        addText(title, 18, NAVY, true, Gravity.START);
        if (subtitle != null && !subtitle.isEmpty()) {
            addText(subtitle, 11, MUTED, false, Gravity.START);
        }
    }

    private void addLearningHero(String title, String subtitle, String buttonText, Runnable action) {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(19), dp(18), dp(19), dp(17));
        hero.setBackground(gradient(PRIMARY, BLUE, 26));
        hero.setElevation(dp(3));

        TextView eyebrow = makeLabel("✦  مسار التعلّم • درس اليوم", 10, Color.rgb(235, 232, 255), true);
        hero.addView(eyebrow);

        TextView titleView = makeLabel(title + "  ✨", 21, WHITE, true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(11);
        hero.addView(titleView, titleParams);

        TextView subtitleView = makeLabel(subtitle, 12, Color.rgb(242, 240, 255), false);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.topMargin = dp(6);
        subtitleParams.bottomMargin = dp(13);
        hero.addView(subtitleView, subtitleParams);

        Button actionButton = new Button(this);
        actionButton.setTypeface(UI_FONT_BOLD);
        actionButton.setText(buttonText + "   ←");
        actionButton.setTextColor(PRIMARY);
        actionButton.setTextSize(13);
        actionButton.setAllCaps(false);
        actionButton.setMinHeight(dp(46));
        actionButton.setBackground(rounded(WHITE, 0));
        hero.addView(actionButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        actionButton.setOnClickListener(v -> action.run());
        attachPressAnimation(actionButton);
        addContainer(hero);
    }

    private void addDailyGoalCard() {
        String today = LocalDate.now().toString();
        int quizzesToday = preferences.getInt("daily_quizzes_" + learningLanguage + "_" + today, 0);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(rounded(WHITE, SOFT_BORDER));
        card.setElevation(dp(1));

        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView icon = makeLabel("🎯", 20, NAVY, false);
        heading.addView(icon);
        TextView title = makeLabel("هدف اليوم", 14, NAVY, true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.setMargins(dp(8), 0, dp(8), 0);
        heading.addView(title, titleParams);
        TextView status = makeLabel(quizzesToday > 0 ? "مكتمل ✓" : "قيد التنفيذ", 10,
                quizzesToday > 0 ? SUCCESS : PRIMARY, true);
        heading.addView(status);
        card.addView(heading);

        TextView detail = makeLabel(quizzesToday > 0
                ? "أحسنت! أنجزت هدفك اليومي، استمر على نفس الحماس."
                : "أكمل اختبارًا واحدًا اليوم لتحافظ على عادة التعلّم.", 11, MUTED, false);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(8);
        detailParams.bottomMargin = dp(10);
        card.addView(detail, detailParams);

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1);
        progress.setProgress(Math.min(1, quizzesToday));
        progress.setProgressTintList(ColorStateList.valueOf(PRIMARY));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(LAVENDER));
        card.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        addContainer(card);
    }

    private void addStatRow(int streak, int points, int completed) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setWeightSum(3f);
        addStatTile(row, "🔥", String.valueOf(streak), "أيام متتالية");
        addStatTile(row, "⭐", String.valueOf(points), "نقاط الخبرة");
        addStatTile(row, "✓", String.valueOf(completed), "اختبارات");
        addContainer(row);
    }

    private void addStatTile(LinearLayout row, String iconText, String value, String label) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(7), dp(12), dp(7), dp(11));
        tile.setBackground(rounded(WHITE, SOFT_BORDER));
        tile.setElevation(dp(1));

        TextView icon = makeLabel(iconText, 18, PRIMARY, true);
        icon.setGravity(Gravity.CENTER);
        TextView number = makeLabel(value, 19, NAVY, true);
        number.setGravity(Gravity.CENTER);
        TextView caption = makeLabel(label, 9, MUTED, false);
        caption.setGravity(Gravity.CENTER);
        tile.addView(icon);
        tile.addView(number);
        tile.addView(caption);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(4), 0, dp(4), 0);
        row.addView(tile, params);
    }

    private void addHomeShortcutGrid() {
        LinearLayout firstRow = new LinearLayout(this);
        firstRow.setOrientation(LinearLayout.HORIZONTAL);
        firstRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        addHomeShortcut(firstRow, "📚", "الكلمات", "تعلّم مفردات جديدة", LAVENDER, this::showVocabulary);
        addHomeShortcut(firstRow, "💬", "الجمل", "عبارات الحياة اليومية", APRICOT, this::showSentences);
        addContainer(firstRow);

        LinearLayout secondRow = new LinearLayout(this);
        secondRow.setOrientation(LinearLayout.HORIZONTAL);
        secondRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        addHomeShortcut(secondRow, "🎙️", "تحدي النطق", "تدرّب على الكلام", SOFT_SUCCESS, this::showPronunciationChallenge);
        addHomeShortcut(secondRow, "🎯", "اختبر نفسك", "اختبار سريع لمعلوماتك", SOFT_ERROR, this::startMixedQuiz);
        addContainer(secondRow);
    }

    private void addHomeShortcut(LinearLayout row, String iconText, String title, String subtitle,
                                 int tint, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(13), dp(13), dp(12), dp(13));
        tile.setBackground(rippleBackground(WHITE, SOFT_BORDER));
        tile.setElevation(dp(1));
        tile.setClickable(true);
        tile.setFocusable(true);

        TextView icon = makeLabel(iconText, 23, NAVY, false);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(rounded(tint, 0));
        tile.addView(icon, new LinearLayout.LayoutParams(dp(43), dp(43)));

        TextView heading = makeLabel(title, 14, NAVY, true);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.topMargin = dp(9);
        tile.addView(heading, headingParams);

        TextView description = makeLabel(subtitle, 10, MUTED, false);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descriptionParams.topMargin = dp(3);
        tile.addView(description, descriptionParams);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(4), 0, dp(4), dp(8));
        row.addView(tile, params);
        attachPressAnimation(tile);
        tile.setOnClickListener(v -> action.run());
    }

    private void showHome() {
        activeTab = "home";
        beginPage("الرئيسية", null);
        addHomeBrandHeader();

        addText("أهلًا يا " + learnerName + " 👋", 22, NAVY, true, Gravity.START);
        addText("كل يوم خطوة صغيرة تقرّبك من إتقان اللغة.", 12, MUTED, false, Gravity.START);
        addSpace(5);

        String lastSection = preferences.getString("last_section_" + learningLanguage, "alphabet");
        String lastLabel = lessonTitle(lastSection);
        addLearningHero("مستعد تكمل رحلتك؟",
                "آخر درس وصلت له: " + lastLabel + " • " + languageName(),
                "تابع التعلّم", () -> showBasicLesson(lastSection));

        addDailyGoalCard();
        int streak = preferences.getInt("streak_" + learningLanguage, 0);
        int points = preferences.getInt("coins_" + learningLanguage, 0);
        int completed = preferences.getInt("completed_" + learningLanguage, 0);
        addStatRow(streak, points, completed);

        addSectionTitle("ابدأ بسرعة", "اختصارات لأكثر التدريبات استخدامًا.");
        addHomeShortcutGrid();

        addSectionTitle("مسار التعلّم", "ابنِ أساسك خطوة بخطوة.");
        addCard("🔤", "الحروف والأبجدية", "تعرّف على الحروف وأصواتها", () -> showBasicLesson("alphabet"));
        addCard("🔢", "الأرقام والأعداد", "تعلّم العد والأرقام", () -> showBasicLesson("numbers"));
        addCard("📅", "الأيام والتواريخ", "الأيام والشهور ومفردات الوقت", () -> showBasicLesson("dates"));

        addSectionTitle("طوّر مهاراتك", "محتوى وتمارين تساعدك على التقدم.");
        addCard("📖", "قواعد اللغة", "قواعد أساسية مع أمثلة", this::showGrammar);
        addCard("🗣️", "المحادثات", "تدرّب على مواقف الحياة اليومية", this::showConversations);
        addCard("🧠", "المراجعة الذكية", "راجع الكلمات والجمل التي أخطأت فيها", this::showSmartReview);
        addCard("🌍", "رحلة حول العالم", "تدرّب في مواقف واقعية", this::showWorldJourney);
        addCard("📚", "القصص التفاعلية", "اقرأ قصة وأجب عن أسئلتها", this::showStories);
        addCard("📊", "تقرير تقدمي", "تابع نتائجك وإنجازاتك", this::showProgress);
    }

    private String lessonTitle(String sectionId) {
        if ("numbers".equals(sectionId)) return tr("الأرقام والأعداد", "Numbers");
        if ("dates".equals(sectionId)) return tr("الأيام والتواريخ", "Dates and time");
        return tr("الحروف والأبجدية", "Alphabet");
    }

    private void showLearningHub() {
        activeTab = "learn";
        beginPage(tr("مكتبة التعلّم", "Learning library"), this::showHome);
        addText(tr("اختار المهارة اللي تحب تطوّرها النهارده.", "Choose the skill you want to practise today."), 14, MUTED, false, Gravity.START);
        addCard("📚", tr("الكلمات والمفردات", "Vocabulary"), tr("تعلّم كلمات حسب الموضوع واستمع للنطق.", "Learn words by topic and listen to pronunciation."), this::showVocabulary);
        addCard("💬", tr("الجمل والتعبيرات", "Sentences"), tr("تعلّم عبارات تستخدمها في الحياة اليومية.", "Learn useful everyday expressions."), this::showSentences);
        addCard("📖", tr("القواعد", "Grammar"), tr("افهم القواعد من خلال أمثلة قصيرة.", "Understand rules through short examples."), this::showGrammar);
        addCard("🗣️", tr("المحادثات", "Conversations"), tr("تدرّب على مواقف واقعية واستمع لكل جملة.", "Practise real situations and listen to each line."), this::showConversations);
        addCard("🔎", tr("البحث في الكلمات", "Search vocabulary"), tr("ابحث بسرعة في مكتبة اللغة كاملة.", "Search the full vocabulary library."), this::showVocabularySearch);
        addCard("🎯", tr("اختبار مراجعة", "Review quiz"), tr("اختبر معلوماتك من أكثر من قسم.", "Test yourself across different sections."), this::startMixedQuiz);
        addSectionTitle(tr("تدريب ذكي وتجارب", "Smart practice and experiences"), tr("اختبر مستواك، راجع أخطاءك، وتدرّب على الكلام.", "Check your level, review mistakes and practise speaking."));
        addCard("🧭", tr("اختبار تحديد المستوى", "Placement test"), tr("اعرف المستوى الأنسب لك", "Find the right level for you"), this::startPlacementTest);
        addCard("🧠", tr("المراجعة الذكية", "Smart review"), tr("مراجعة متباعدة للكلمات الصعبة", "Spaced review for difficult items"), this::showSmartReview);
        addCard("📝", tr("سجل أخطائي", "My mistakes"), tr("كل إجابة خاطئة تتحول إلى فرصة للتعلم", "Turn every incorrect answer into a learning opportunity"), this::showMistakeLog);
        addCard("🧭", tr("خطة التعلم المتكيف", "Adaptive learning"), tr("تدريبات تتغير حسب احتياجاتك", "Practice adapts to your needs"), this::showAdaptiveLearning);
        addCard("🗺️", tr("خريطة المستويات", "Learning level map"), tr("شاهد طريق تقدمك خطوة بخطوة", "See your learning path step by step"), this::showLevelMap);
        addCard("💬", tr("تحدث مع لِساني", "Talk with Lisani"), tr("تدرّب على اختيار الرد المناسب", "Practise choosing a natural reply"), this::startConversationPractice);
        addCard("🎙️", tr("تحدي النطق", "Pronunciation challenge"), tr("استمع ثم انطق باستخدام التعرف الصوتي", "Listen and speak using speech recognition"), this::showPronunciationChallenge);
        addCard("🌍", tr("رحلة حول العالم", "World journey"), tr("افتح محطات جديدة مع كل إجابة صحيحة", "Unlock new stops with each correct answer"), this::showWorldJourney);
        addSectionTitle(tr("مهارات إضافية", "More skills"), tr("تدرب على القراءة والاستماع والكتابة.", "Practise reading, listening and writing."));
        addCard("📚", tr("القصص التفاعلية", "Interactive stories"), tr("قصص قصيرة مع أسئلة للفهم", "Short stories with comprehension questions"), this::showStories);
        addCard("🎧", tr("اختبار الاستماع", "Listening dictation"), tr("استمع واكتب الجملة التي تسمعها", "Listen and type the sentence you hear"), this::showListeningChallenge);
        addCard("✍️", tr("تحدي الكتابة", "Writing challenge"), tr("حوّل المعنى إلى جملة باللغة الجديدة", "Turn the meaning into a sentence in your new language"), this::showWritingChallenge);
        addCard("🏅", tr("الشارات والشهادات", "Badges and certificates"), tr("إنجازاتك وشهادات التعلم", "Your achievements and learning certificates"), this::showAchievements);
        addCard("📊", tr("تقرير التقدم", "Progress report"), tr("تابع دقتك وتدريبك خلال الأيام الماضية", "Track accuracy and practice over recent days"), this::showProgress);
    }

    // ---------------------------------------------------------------------
    // Interactive stories
    // ---------------------------------------------------------------------
    private void showStories() {
        activeTab = "learn";
        beginPage(tr("القصص التفاعلية", "Interactive stories"), this::showLearningHub);
        addText(tr("اقرأ كل مشهد، استمع إلى الجملة عند الحاجة، ثم أجب عن السؤال.",
                "Read each scene, listen when you need help, then answer the question."),
                13, MUTED, false, Gravity.START);
        try {
            List<StoryRepository.Story> stories = StoryRepository.loadStories(this, learningLanguage);
            if (stories.isEmpty()) {
                addText(tr("لا توجد قصص متاحة لهذه اللغة حتى الآن.", "No stories are available for this language yet."),
                        14, MUTED, false, Gravity.CENTER);
                return;
            }
            int completed = preferences.getInt("stories_completed_" + learningLanguage, 0);
            addCard("📚", tr("تقدم القصص", "Story progress"),
                    completed + " / " + stories.size() + tr(" قصص مكتملة", " stories completed"), nullAction());
            for (StoryRepository.Story story : stories) {
                boolean done = preferences.getBoolean("story_done_" + learningLanguage + "_" + story.id, false);
                String subtitle = story.level + " • " + story.scenes.size() + tr(" مشاهد", " scenes")
                        + (done ? tr(" • مكتملة ✓", " • Completed ✓") : "");
                addCard(done ? "✅" : "📖", story.title, story.summary + "\n" + subtitle,
                        () -> startStory(story));
            }
        } catch (Exception error) {
            showError(tr("تعذر تحميل القصص", "Could not load stories"), error);
        }
    }

    private void startStory(StoryRepository.Story story) {
        activeStory = story;
        activeStorySceneIndex = 0;
        activeStoryScore = 0;
        selectedStoryOption = -1;
        renderStoryScene();
    }

    private void renderStoryScene() {
        if (activeStory == null || activeStory.scenes.isEmpty()) {
            showStories();
            return;
        }
        if (activeStorySceneIndex >= activeStory.scenes.size()) {
            finishStory();
            return;
        }
        StoryRepository.StoryScene scene = activeStory.scenes.get(activeStorySceneIndex);
        beginPage(activeStory.title, this::showStories);
        addText(tr("المشهد ", "Scene ") + (activeStorySceneIndex + 1) + " / " + activeStory.scenes.size(),
                13, PRIMARY, true, Gravity.START);
        addProgressMetric(tr("تقدم القصة", "Story progress"),
                Math.round(100f * (activeStorySceneIndex + 1) / activeStory.scenes.size()), "");
        addCard("📖", scene.text, isEnglishUi() ? scene.translationEnglish : scene.translation, () -> speak(scene.text));
        addButton(tr("استمع إلى المشهد", "Listen to the scene"), BLUE, () -> speak(scene.text));
        addSectionTitle(tr("سؤال الفهم", "Comprehension question"), isEnglishUi() ? scene.questionEnglish : scene.question);
        if (selectedStoryOption < 0) {
            for (int i = 0; i < scene.options.size(); i++) {
                final int optionIndex = i;
                addButton(scene.options.get(i), WHITE, () -> {
                    selectedStoryOption = optionIndex;
                    boolean correct = optionIndex == scene.answerIndex;
                    if (correct) activeStoryScore++;
                    playFeedback(correct);
                    renderStoryScene();
                });
            }
        } else {
            boolean correct = selectedStoryOption == scene.answerIndex;
            addText(correct ? tr("إجابة صحيحة ✓", "Correct answer ✓")
                            : tr("الإجابة الصحيحة: ", "Correct answer: ") + scene.options.get(scene.answerIndex),
                    16, correct ? SUCCESS : RED, true, Gravity.START);
            String explanation = isEnglishUi() ? scene.explanationEnglish : scene.explanation;
            if (explanation != null && !explanation.trim().isEmpty()) {
                addCard("💡", tr("تذكّر", "Remember"), explanation, nullAction());
            }
            addButton(activeStorySceneIndex == activeStory.scenes.size() - 1
                            ? tr("عرض نتيجة القصة", "See story result")
                            : tr("المشهد التالي", "Next scene"), PRIMARY, () -> {
                activeStorySceneIndex++;
                selectedStoryOption = -1;
                renderStoryScene();
            });
        }
    }

    private void finishStory() {
        if (activeStory == null) {
            showStories();
            return;
        }
        int total = activeStory.scenes.size();
        boolean passed = activeStoryScore >= Math.ceil(total * 0.60d);
        String doneKey = "story_done_" + learningLanguage + "_" + activeStory.id;
        boolean firstCompletion = passed && !preferences.getBoolean(doneKey, false);
        if (firstCompletion) {
            preferences.edit()
                    .putBoolean(doneKey, true)
                    .putInt("stories_completed_" + learningLanguage,
                            preferences.getInt("stories_completed_" + learningLanguage, 0) + 1)
                    .putInt("coins_" + learningLanguage,
                            preferences.getInt("coins_" + learningLanguage, 0) + 12)
                    .apply();
            updateStreak(learningLanguage);
            if (database != null) database.incrementDailyActivity(learnerId, learningLanguage,
                    LocalDate.now().toString(), "story", 12);
            persistCurrentProgressToDatabase();
        }
        beginPage(tr("نتيجة القصة", "Story result"), this::showStories);
        addText(passed ? "🏅" : "📘", 44, GOLD, true, Gravity.CENTER);
        addText(passed ? tr("أكملت القصة بنجاح!", "You completed the story!")
                        : tr("جرّب القصة مرة أخرى لتتقنها.", "Try the story again to master it."),
                20, NAVY, true, Gravity.CENTER);
        addText(activeStoryScore + " / " + total, 25, PRIMARY, true, Gravity.CENTER);
        addText(firstCompletion ? tr("حصلت على 12 نقطة خبرة!", "You earned 12 XP!")
                        : (passed ? tr("هذه القصة مسجلة ضمن إنجازاتك.", "This story is already in your achievements.")
                        : tr("تحتاج إلى إجابتين صحيحتين على الأقل لإكمال القصة.", "You need at least two correct answers to complete this story.")),
                13, MUTED, false, Gravity.CENTER);
        addButton(passed ? tr("اختر قصة أخرى", "Choose another story") : tr("أعد القصة", "Try the story again"),
                PRIMARY, () -> {
                    StoryRepository.Story story = activeStory;
                    if (passed) showStories(); else startStory(story);
                });
        addButton(tr("عرض الشارات والشهادات", "View badges and certificates"), BLUE, this::showAchievements);
    }

    // ---------------------------------------------------------------------
    // Listening dictation: play a sentence and type what you hear.
    // ---------------------------------------------------------------------
    private TermEntry pickRandomSentenceEntry() throws Exception {
        ArrayList<TermEntry> entries = new ArrayList<>();
        for (SentenceRepository.SentenceCategory category : SentenceRepository.loadCategories(this, learningLanguage)) {
            for (SentenceRepository.LibrarySentence sentence : category.sentences) {
                if (sentence.sentence != null && !sentence.sentence.trim().isEmpty()
                        && sentence.meaning != null && !sentence.meaning.trim().isEmpty()) {
                    entries.add(new TermEntry(sentence.sentence, sentence.meaning));
                }
            }
        }
        if (entries.isEmpty()) throw new IllegalStateException("لا توجد جمل كافية لهذا التدريب.");
        return entries.get((int) (Math.random() * entries.size()));
    }

    private void showListeningChallenge() {
        activeTab = "learn";
        try {
            TermEntry entry = pickRandomSentenceEntry();
            pendingListeningText = entry.term;
            pendingListeningMeaning = entry.meaning;
            renderListeningChallenge();
        } catch (Exception error) {
            showError(tr("تعذر بدء اختبار الاستماع", "Could not start listening practice"), error);
        }
    }

    private void renderListeningChallenge() {
        beginPage(tr("اختبار الاستماع", "Listening dictation"), this::showLearningHub);
        addText(tr("استمع إلى الجملة أكثر من مرة، ثم اكتبها باللغة التي تتعلمها.",
                "Listen to the sentence as many times as you need, then type it in your learning language."),
                13, MUTED, false, Gravity.START);
        addCard("📝", tr("المعنى بالعربية", "Meaning"), pendingListeningMeaning, nullAction());
        addButton(tr("▶ استمع إلى الجملة", "▶ Play the sentence"), BLUE, () -> speak(pendingListeningText));
        listeningAnswerInput = addMultilineEditText(tr("اكتب الجملة التي سمعتها...", "Type the sentence you heard..."));
        addButton(tr("تحقق من إجابتي", "Check my answer"), PRIMARY, this::submitListeningAnswer);
        addButton(tr("جملة أخرى", "Another sentence"), GOLD, this::showListeningChallenge);
    }

    private void submitListeningAnswer() {
        String answer = listeningAnswerInput == null ? "" : listeningAnswerInput.getText().toString().trim();
        if (answer.isEmpty()) {
            Toast.makeText(this, tr("اكتب ما سمعته أولًا.", "Type what you heard first."), Toast.LENGTH_SHORT).show();
            return;
        }
        int similarity = speechSimilarity(pendingListeningText, answer);
        boolean passed = similarity >= 80;
        int attempts = preferences.getInt("listening_attempts_" + learningLanguage, 0) + 1;
        int successes = preferences.getInt("listening_success_" + learningLanguage, 0) + (passed ? 1 : 0);
        int best = Math.max(preferences.getInt("listening_best_" + learningLanguage, 0), similarity);
        SharedPreferences.Editor editor = preferences.edit()
                .putInt("listening_attempts_" + learningLanguage, attempts)
                .putInt("listening_success_" + learningLanguage, successes)
                .putInt("listening_best_" + learningLanguage, best);
        if (passed) editor.putInt("coins_" + learningLanguage,
                preferences.getInt("coins_" + learningLanguage, 0) + 3);
        editor.apply();
        if (passed) updateStreak(learningLanguage);
        if (database != null) database.incrementDailyActivity(learnerId, learningLanguage,
                LocalDate.now().toString(), "listening", passed ? 3 : 0);
        persistCurrentProgressToDatabase();
        playFeedback(passed);
        showListeningResult(answer, similarity, passed);
    }

    private void showListeningResult(String answer, int similarity, boolean passed) {
        beginPage(tr("نتيجة الاستماع", "Listening result"), this::showLearningHub);
        addText(passed ? "🎧✓" : "🎧", 42, GOLD, true, Gravity.CENTER);
        addText(passed ? tr("ممتاز! سمعت الجملة بشكل جيد.", "Excellent listening!")
                        : tr("تدرّب مرة أخرى وحاول تحسين إجابتك.", "Practise again and improve your answer."),
                19, passed ? SUCCESS : RED, true, Gravity.CENTER);
        addProgressMetric(tr("درجة التطابق التقريبية", "Approximate match"), similarity, similarity + "%");
        addCard("✍️", tr("إجابتك", "Your answer"), answer, nullAction());
        addCard("🔊", tr("الجملة الصحيحة", "Correct sentence"), pendingListeningText, () -> speak(pendingListeningText));
        addText(pendingListeningMeaning, 13, MUTED, false, Gravity.CENTER);
        addButton(tr("استمع إلى جملة جديدة", "Listen to another sentence"), PRIMARY, this::showListeningChallenge);
        addButton(tr("عرض إنجازاتي", "View my achievements"), BLUE, this::showAchievements);
    }

    // ---------------------------------------------------------------------
    // Writing challenge: translate a meaning into the target language.
    // ---------------------------------------------------------------------
    private void showWritingChallenge() {
        activeTab = "learn";
        try {
            TermEntry entry = pickRandomSentenceEntry();
            pendingWritingText = entry.term;
            pendingWritingMeaning = entry.meaning;
            renderWritingChallenge();
        } catch (Exception error) {
            showError(tr("تعذر بدء تحدي الكتابة", "Could not start writing challenge"), error);
        }
    }

    private void renderWritingChallenge() {
        beginPage(tr("تحدي الكتابة", "Writing challenge"), this::showLearningHub);
        addText(tr("اقرأ المعنى، ثم اكتب الجملة باللغة التي تتعلمها.",
                "Read the meaning, then write the sentence in your learning language."),
                13, MUTED, false, Gravity.START);
        addCard("💡", tr("اكتب باللغة الجديدة", "Write in your new language"), pendingWritingMeaning, nullAction());
        writingAnswerInput = addMultilineEditText(tr("اكتب ترجمتك هنا...", "Write your translation here..."));
        addButton(tr("تحقق من الكتابة", "Check my writing"), PRIMARY, this::submitWritingAnswer);
        addButton(tr("موضوع آخر", "Another prompt"), GOLD, this::showWritingChallenge);
    }

    private void submitWritingAnswer() {
        String answer = writingAnswerInput == null ? "" : writingAnswerInput.getText().toString().trim();
        if (answer.isEmpty()) {
            Toast.makeText(this, tr("اكتب إجابتك أولًا.", "Write your answer first."), Toast.LENGTH_SHORT).show();
            return;
        }
        int similarity = speechSimilarity(pendingWritingText, answer);
        boolean passed = similarity >= 80;
        int attempts = preferences.getInt("writing_attempts_" + learningLanguage, 0) + 1;
        int successes = preferences.getInt("writing_success_" + learningLanguage, 0) + (passed ? 1 : 0);
        int best = Math.max(preferences.getInt("writing_best_" + learningLanguage, 0), similarity);
        SharedPreferences.Editor editor = preferences.edit()
                .putInt("writing_attempts_" + learningLanguage, attempts)
                .putInt("writing_success_" + learningLanguage, successes)
                .putInt("writing_best_" + learningLanguage, best);
        if (passed) editor.putInt("coins_" + learningLanguage,
                preferences.getInt("coins_" + learningLanguage, 0) + 3);
        editor.apply();
        if (passed) updateStreak(learningLanguage);
        if (database != null) database.incrementDailyActivity(learnerId, learningLanguage,
                LocalDate.now().toString(), "writing", passed ? 3 : 0);
        persistCurrentProgressToDatabase();
        playFeedback(passed);
        showWritingResult(answer, similarity, passed);
    }

    private void showWritingResult(String answer, int similarity, boolean passed) {
        beginPage(tr("نتيجة الكتابة", "Writing result"), this::showLearningHub);
        addText(passed ? "✍️✓" : "✍️", 42, GOLD, true, Gravity.CENTER);
        addText(passed ? tr("أحسنت! إجابتك قريبة من الجملة المطلوبة.", "Well done! Your answer is close to the target sentence.")
                        : tr("راجع الجملة وحاول مرة أخرى.", "Review the sentence and try again."),
                18, passed ? SUCCESS : RED, true, Gravity.CENTER);
        addProgressMetric(tr("درجة التشابه التقريبية", "Approximate similarity"), similarity, similarity + "%");
        addCard("📝", tr("إجابتك", "Your answer"), answer, nullAction());
        addCard("✅", tr("إجابة مقترحة", "Suggested answer"), pendingWritingText, () -> speak(pendingWritingText));
        addText(pendingWritingMeaning, 13, MUTED, false, Gravity.CENTER);
        addText(tr("التقييم آلي تقريبي؛ قد توجد صياغات صحيحة أخرى.",
                "This is an approximate automatic score; other correct phrasings may exist."), 11, MUTED, false, Gravity.CENTER);
        addButton(tr("تحدي كتابة جديد", "New writing challenge"), PRIMARY, this::showWritingChallenge);
        addButton(tr("عرض إنجازاتي", "View my achievements"), BLUE, this::showAchievements);
    }

    // ---------------------------------------------------------------------
    // Badges and in-app certificates (not formal/accredited qualifications).
    // ---------------------------------------------------------------------
    private void addAchievementCard(String icon, String title, String description, boolean unlocked) {
        addCard(unlocked ? icon : "🔒", title,
                description + (unlocked ? tr(" • تم فتحها", " • Unlocked") : tr(" • لم تُفتح بعد", " • Locked")),
                nullAction());
    }

    private void showAchievements() {
        activeTab = "progress";
        beginPage(tr("الشارات والشهادات", "Badges and certificates"), this::showProgress);
        String suffix = learningLanguage;
        int quizzes = preferences.getInt("completed_" + suffix, 0);
        int stories = preferences.getInt("stories_completed_" + suffix, 0);
        int listeningAttempts = preferences.getInt("listening_attempts_" + suffix, 0);
        int listeningSuccess = preferences.getInt("listening_success_" + suffix, 0);
        int writingAttempts = preferences.getInt("writing_attempts_" + suffix, 0);
        int writingSuccess = preferences.getInt("writing_success_" + suffix, 0);
        int streak = preferences.getInt("streak_" + suffix, 0);
        int total = preferences.getInt("questions_total_" + suffix, 0);
        int correct = preferences.getInt("questions_correct_" + suffix, 0);
        int quizAccuracy = total == 0 ? 0 : Math.round(100f * correct / total);
        int listeningAccuracy = listeningAttempts == 0 ? 0 : Math.round(100f * listeningSuccess / listeningAttempts);
        int writingAccuracy = writingAttempts == 0 ? 0 : Math.round(100f * writingSuccess / writingAttempts);

        addText(tr("كل إنجاز صغير يستحق الاحتفال.", "Every small achievement deserves to be celebrated."),
                13, MUTED, false, Gravity.START);
        addSectionTitle(tr("الشارات", "Badges"), tr("تُفتح الشارات تلقائيًا عند تحقيق شروطها.", "Badges unlock automatically when you meet their goals."));
        addAchievementCard("🎯", tr("أول اختبار", "First quiz"), tr("أكمل اختبارًا واحدًا.", "Complete one quiz."), quizzes >= 1);
        addAchievementCard("🏆", tr("متدرّب مثابر", "Dedicated learner"), tr("أكمل خمسة اختبارات.", "Complete five quizzes."), quizzes >= 5);
        addAchievementCard("📚", tr("قارئ القصص", "Story reader"), tr("أكمل قصة تفاعلية واحدة.", "Complete one interactive story."), stories >= 1);
        addAchievementCard("🌟", tr("محب القصص", "Story explorer"), tr("أكمل قصتين تفاعليتين.", "Complete two interactive stories."), stories >= 2);
        addAchievementCard("🎧", tr("أذن منتبهة", "Good listener"), tr("اجتز تمرين استماع واحدًا.", "Pass one listening exercise."), listeningSuccess >= 1);
        addAchievementCard("🔊", tr("مستمع متميز", "Active listener"), tr("اجتز خمسة تمارين استماع.", "Pass five listening exercises."), listeningSuccess >= 5);
        addAchievementCard("✍️", tr("أول كتابة", "First writing"), tr("اجتز تحدي كتابة واحدًا.", "Pass one writing challenge."), writingSuccess >= 1);
        addAchievementCard("🖋️", tr("كاتب نشيط", "Confident writer"), tr("اجتز خمسة تحديات كتابة.", "Pass five writing challenges."), writingSuccess >= 5);
        addAchievementCard("🔥", tr("ثلاثة أيام متتالية", "Three-day streak"), tr("حافظ على التعلم ثلاثة أيام.", "Study for three consecutive days."), streak >= 3);

        addSectionTitle(tr("شهادات الإنجاز", "Achievement certificates"),
                tr("شهادات تقدير داخل التطبيق وليست مؤهلات دراسية معتمدة.", "In-app achievement certificates, not accredited academic qualifications."));
        boolean foundationReady = quizzes >= 5 && quizAccuracy >= 70;
        boolean storyReady = stories >= 2;
        boolean listeningReady = listeningSuccess >= 5 && listeningAccuracy >= 80;
        boolean writingReady = writingSuccess >= 5 && writingAccuracy >= 80;
        addCard(foundationReady ? "🎓" : "🔒", tr("شهادة أساسيات اللغة", "Language foundations certificate"),
                tr("خمسة اختبارات على الأقل ودقة 70%.", "At least five quizzes and 70% accuracy.")
                        + (foundationReady ? tr(" • مستحقة الآن", " • Earned") : ""),
                foundationReady ? () -> showCertificate(tr("شهادة أساسيات اللغة", "Language foundations certificate"),
                        tr("أتم المتعلم خمسة اختبارات على الأقل وحقق دقة لا تقل عن 70%.",
                                "The learner completed at least five quizzes with at least 70% accuracy.")) : nullAction());
        addCard(storyReady ? "📜" : "🔒", tr("شهادة قارئ القصص", "Story reader certificate"),
                tr("إكمال قصتين تفاعليتين.", "Complete two interactive stories.")
                        + (storyReady ? tr(" • مستحقة الآن", " • Earned") : ""),
                storyReady ? () -> showCertificate(tr("شهادة قارئ القصص", "Story reader certificate"),
                        tr("أكمل المتعلم قصتين تفاعليتين باللغة المختارة.",
                                "The learner completed two interactive stories in the selected language.")) : nullAction());
        addCard(listeningReady ? "🎧" : "🔒", tr("شهادة مهارة الاستماع", "Listening skills certificate"),
                tr("خمسة تمارين ناجحة ودقة نجاح 80%.", "Five successful exercises and an 80% pass rate.")
                        + (listeningReady ? tr(" • مستحقة الآن", " • Earned") : ""),
                listeningReady ? () -> showCertificate(tr("شهادة مهارة الاستماع", "Listening skills certificate"),
                        tr("اجتاز المتعلم خمسة تمارين استماع على الأقل بنسبة نجاح لا تقل عن 80%.",
                                "The learner passed at least five listening exercises with an 80% success rate.")) : nullAction());
        addCard(writingReady ? "✍️" : "🔒", tr("شهادة مهارة الكتابة", "Writing skills certificate"),
                tr("خمسة تحديات ناجحة ودقة نجاح 80%.", "Five successful challenges and an 80% pass rate.")
                        + (writingReady ? tr(" • مستحقة الآن", " • Earned") : ""),
                writingReady ? () -> showCertificate(tr("شهادة مهارة الكتابة", "Writing skills certificate"),
                        tr("اجتاز المتعلم خمسة تحديات كتابة على الأقل بنسبة نجاح لا تقل عن 80%.",
                                "The learner passed at least five writing challenges with an 80% success rate.")) : nullAction());
    }

    private void showCertificate(String certificateTitle, String achievementDescription) {
        beginPage(tr("شهادة إنجاز", "Achievement certificate"), this::showAchievements);
        LinearLayout certificate = new LinearLayout(this);
        certificate.setOrientation(LinearLayout.VERTICAL);
        certificate.setGravity(Gravity.CENTER);
        certificate.setPadding(dp(20), dp(28), dp(20), dp(28));
        certificate.setBackground(rounded(WHITE, GOLD));
        TextView emblem = new TextView(this);
        emblem.setText("🏅");
        emblem.setTextSize(42);
        emblem.setGravity(Gravity.CENTER);
        certificate.addView(emblem);
        TextView brand = new TextView(this);
        brand.setText("LISANI • لِساني");
        brand.setTextColor(PRIMARY);
        brand.setTypeface(UI_FONT_BOLD);
        brand.setTextSize(14);
        brand.setGravity(Gravity.CENTER);
        certificate.addView(brand);
        TextView heading = new TextView(this);
        heading.setText(tr("شهادة إنجاز", "Certificate of Achievement"));
        heading.setTextColor(NAVY);
        heading.setTypeface(UI_FONT_BOLD);
        heading.setTextSize(23);
        heading.setGravity(Gravity.CENTER);
        certificate.addView(heading);
        TextView name = new TextView(this);
        name.setText(learnerName == null ? "" : learnerName);
        name.setTextColor(PRIMARY);
        name.setTypeface(UI_FONT_BOLD);
        name.setTextSize(25);
        name.setGravity(Gravity.CENTER);
        certificate.addView(name);
        TextView title = new TextView(this);
        title.setText(certificateTitle);
        title.setTextColor(NAVY);
        title.setTypeface(UI_FONT_BOLD);
        title.setTextSize(17);
        title.setGravity(Gravity.CENTER);
        certificate.addView(title);
        TextView description = new TextView(this);
        description.setText(achievementDescription);
        description.setTextColor(MUTED);
        description.setTextSize(13);
        description.setGravity(Gravity.CENTER);
        description.setPadding(0, dp(8), 0, dp(8));
        certificate.addView(description);
        TextView date = new TextView(this);
        date.setText(tr("اللغة: ", "Language: ") + languageName() + "\n" + LocalDate.now());
        date.setTextColor(MUTED);
        date.setTextSize(12);
        date.setGravity(Gravity.CENTER);
        certificate.addView(date);
        LinearLayout.LayoutParams certificateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        certificateParams.bottomMargin = dp(15);
        pageContent.addView(certificate, certificateParams);
        animateEntry(certificate);
        String shareText = "LISANI - Certificate of Achievement\n"
                + tr("اسم المتعلم: ", "Learner: ") + learnerName + "\n"
                + certificateTitle + "\n" + achievementDescription + "\n"
                + tr("اللغة: ", "Language: ") + languageName() + "\n" + LocalDate.now()
                + "\n" + tr("شهادة إنجاز داخل تطبيق لِساني، وليست اعتمادًا رسميًا.",
                        "An in-app Lisani achievement certificate; not an official accreditation.");
        addButton(tr("مشاركة الشهادة", "Share certificate"), PRIMARY, () -> {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_SUBJECT, "Lisani - " + certificateTitle);
            intent.putExtra(Intent.EXTRA_TEXT, shareText);
            try {
                startActivity(Intent.createChooser(intent, tr("مشاركة الشهادة", "Share certificate")));
            } catch (ActivityNotFoundException error) {
                Toast.makeText(this, tr("لا يوجد تطبيق لمشاركة الشهادة.", "No app is available to share the certificate."), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private JSONObject contentCatalog() throws Exception {
        if (cachedContentCatalog == null) {
            cachedContentCatalog = readJson("content/content_catalog.json");
        }
        return cachedContentCatalog;
    }

    private int safeCatalogCount(String field) {
        try {
            JSONObject languages = contentCatalog().optJSONObject("languages");
            if (languages == null) return 0;
            JSONObject language = languages.optJSONObject(learningLanguage);
            return language == null ? 0 : language.optInt(field, 0);
        } catch (Exception ignored) {
            return 0;
        }
    }

    private int safeWordCount() {
        return safeCatalogCount("vocabulary_records");
    }

    private int safeSentenceCount() {
        return safeCatalogCount("sentence_records");
    }

    private void showProgress() {
        activeTab = "progress";
        beginPage(tr("تقدمي التعليمي", "My learning progress"), this::showHome);
        int xp = preferences.getInt("coins_" + learningLanguage, 0);
        int streak = preferences.getInt("streak_" + learningLanguage, 0);
        int completed = preferences.getInt("completed_" + learningLanguage, 0);
        addStatRow(streak, xp, completed);

        String today = LocalDate.now().toString();
        int quizzesToday = preferences.getInt("daily_quizzes_" + learningLanguage + "_" + today, 0);
        addSectionTitle(tr("هدف اليوم", "Today's goal"), tr("اختبار واحد يوميًا يساعدك تحافظ على الاستمرارية.", "One quiz a day helps you build consistency."));
        addText(quizzesToday >= 1 ? tr("اكتمل هدف اليوم! أحسنت 👏", "Today's goal completed! Well done 👏")
                : tr("باقي اختبار واحد لإكمال هدف اليوم.", "One quiz left to complete today's goal."), 14, quizzesToday >= 1 ? SUCCESS : MUTED, true, Gravity.START);
        ProgressBar dailyBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        dailyBar.setMax(1);
        dailyBar.setProgress(Math.min(1, quizzesToday));
        dailyBar.setProgressTintList(ColorStateList.valueOf(PRIMARY));
        dailyBar.setProgressBackgroundTintList(ColorStateList.valueOf(SOFT_BORDER));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(12));
        barParams.bottomMargin = dp(14);
        pageContent.addView(dailyBar, barParams);

        String lastQuiz = preferences.getString("last_quiz_title_" + learningLanguage, "");
        String lastScore = preferences.getString("last_quiz_score_" + learningLanguage, "");
        if (!lastQuiz.isEmpty()) {
            addSectionTitle(tr("آخر اختبار", "Latest quiz"), lastQuiz);
            addCard("📝", tr("آخر نتيجة", "Latest result"), lastScore, nullAction());
        }
        addSectionTitle(tr("تحليل أدائك", "Your learning analytics"), tr("مؤشرات تساعدك تعرف نقاط قوتك وما يحتاج إلى مراجعة.", "Indicators that show your strengths and what needs review."));
        int totalQuestions = preferences.getInt("questions_total_" + learningLanguage, 0);
        int correctQuestions = preferences.getInt("questions_correct_" + learningLanguage, 0);
        int accuracy = totalQuestions == 0 ? 0 : Math.round(100f * correctQuestions / totalQuestions);
        addProgressMetric(tr("دقة إجاباتك", "Answer accuracy"), accuracy,
                totalQuestions == 0 ? tr("ابدأ أول اختبار ليظهر تقييمك.", "Complete your first quiz to see your score.")
                        : correctQuestions + tr(" إجابة صحيحة من ", " correct answers out of ") + totalQuestions);
        int reviewCount = loadSmartReviewItems().length();
        addCard("🧠", tr("عناصر المراجعة الذكية", "Smart review items"),
                reviewCount + tr(" عنصر محفوظ للمراجعة", " saved items to review"), this::showSmartReview);
        int unresolvedMistakes = countUnresolvedMistakes();
        addCard("📝", tr("سجل أخطائي", "My mistakes"),
                unresolvedMistakes + tr(" خطأ يحتاج إلى مراجعة", " mistakes waiting for review"), this::showMistakeLog);
        addCard("🧭", tr("خطة التعلم المتكيف", "Adaptive learning plan"),
                tr("مستوى مقترح: ", "Suggested level: ") + adaptiveLevelLabel(), this::showAdaptiveLearning);
        addCard("🗺️", tr("خريطة المستويات", "Learning level map"),
                tr("تابع تقدمك عبر خمس مراحل تعليمية", "Track your progress through five learning stages"), this::showLevelMap);
        int conversationCount = preferences.getInt("conversation_sessions_" + learningLanguage, 0);
        addCard("💬", tr("جلسات المحادثة", "Conversation sessions"),
                conversationCount + tr(" جلسة مكتملة", " completed sessions"), this::startConversationPractice);
        int pronunciationAttempts = preferences.getInt("pronunciation_attempts_" + learningLanguage, 0);
        int bestPronunciation = preferences.getInt("pronunciation_best_" + learningLanguage, 0);
        addProgressMetric(tr("تحدي النطق", "Pronunciation challenge"), bestPronunciation,
                pronunciationAttempts + tr(" محاولة • أفضل تطابق ", " attempts • best match ") + bestPronunciation + "%");
        int journeyStage = preferences.getInt("journey_stage_" + learningLanguage, 0);
        addProgressMetric(tr("رحلة حول العالم", "World journey"), journeyStage * 20,
                journeyStage + tr(" من 5 محطات مفتوحة.", " of 5 stops unlocked."));
        int level = preferences.getInt("placement_level_" + learningLanguage, -1);
        addCard("🧭", tr("مستواك الحالي", "Your current level"), level < 0
                ? tr("لم تحدد مستواك بعد", "Not assessed yet") : levelLabel(level), this::startPlacementTest);
        int storyCount = preferences.getInt("stories_completed_" + learningLanguage, 0);
        int listeningCount = preferences.getInt("listening_success_" + learningLanguage, 0);
        int writingCount = preferences.getInt("writing_success_" + learningLanguage, 0);
        addCard("📚", tr("القصص المكتملة", "Stories completed"), String.valueOf(storyCount), this::showStories);
        addCard("🎧", tr("تمارين الاستماع الناجحة", "Successful listening exercises"), String.valueOf(listeningCount), this::showListeningChallenge);
        addCard("✍️", tr("تمارين الكتابة الناجحة", "Successful writing exercises"), String.valueOf(writingCount), this::showWritingChallenge);
        addCard("🏅", tr("الشارات والشهادات", "Badges and certificates"),
                tr("اعرض إنجازاتك وشهاداتك المتاحة.", "View your achievements and available certificates."), this::showAchievements);

        addSectionTitle(tr("نشاط آخر 7 أيام", "Last 7 days"), tr("عدد الاختبارات التي أنجزتها يوميًا.", "Number of quizzes completed each day."));
        for (int day = 6; day >= 0; day--) {
            LocalDate date = LocalDate.now().minusDays(day);
            String dateKey = "daily_quizzes_" + learningLanguage + "_" + date;
            int count = preferences.getInt(dateKey, 0);
            addDailyActivityRow(date.getDayOfMonth() + "/" + date.getMonthValue(), count);
        }
        addButton(tr("افتح المراجعة الذكية", "Open smart review"), PRIMARY, this::showSmartReview);
        addButton(tr("جرّب تحدي النطق", "Try pronunciation challenge"), BLUE, this::showPronunciationChallenge);
        addText(tr("تجمع نقاط الخبرة عند اجتياز الاختبارات. تقدمك محفوظ على هذا الجهاز.", "Earn XP when you pass quizzes. Your progress is saved on this device."), 13, MUTED, false, Gravity.START);
    }

    private void addProgressMetric(String title, int progress, String subtitle) {
        addText(title, 14, NAVY, true, Gravity.START);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(Math.max(0, Math.min(100, progress)));
        bar.setProgressTintList(ColorStateList.valueOf(PRIMARY));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(SOFT_BORDER));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(9));
        params.bottomMargin = dp(4);
        pageContent.addView(bar, params);
        addText(subtitle, 11, MUTED, false, Gravity.START);
    }

    private void addDailyActivityRow(String date, int count) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = new TextView(this);
        label.setTypeface(UI_FONT_BOLD);
        label.setText(date);
        label.setTextColor(MUTED);
        label.setTextSize(11);
        row.addView(label, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(5);
        bar.setProgress(Math.min(5, count));
        bar.setProgressTintList(ColorStateList.valueOf(BLUE));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(SOFT_BORDER));
        row.addView(bar, new LinearLayout.LayoutParams(0, dp(8), 1f));
        TextView number = new TextView(this);
        number.setTypeface(UI_FONT);
        number.setText(String.valueOf(count));
        number.setTextColor(NAVY);
        number.setTextSize(11);
        number.setGravity(Gravity.END);
        row.addView(number, new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));
        addContainer(row);
    }

    private Runnable nullAction() { return () -> { }; }

    private JSONObject readJson(String path) throws Exception {
        try (InputStream input = getAssets().open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
            return new JSONObject(builder.toString());
        }
    }

    private JSONArray basicSections() throws Exception {
        JSONObject root = readJson("content/" + languageFolder() + "/basics.json");
        if (!learningLanguage.equals(root.optString("language"))) throw new IllegalStateException("Language code mismatch");
        JSONArray sections = root.optJSONArray("sections");
        return sections == null ? new JSONArray() : sections;
    }

    private void showBasicLesson(String sectionId) {
        activeTab = "home";
        preferences.edit().putString("last_section_" + learningLanguage, sectionId).apply();
        try {
            JSONArray sections = basicSections();
            JSONObject selected = null;
            for (int i = 0; i < sections.length(); i++) {
                JSONObject item = sections.optJSONObject(i);
                if (item != null && sectionId.equals(item.optString("id"))) { selected = item; break; }
            }
            if (selected == null) throw new IllegalStateException("Lesson not found");
            final JSONObject section = selected;
            beginPage(section.optString("title"), this::showHome);
            addText(languageFlag() + " " + languageName(), 14, PRIMARY, true, Gravity.START);
            JSONArray items = section.optJSONArray("items");
            ArrayList<TermEntry> quizEntries = new ArrayList<>();
            if (items != null) {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject entry = items.optJSONObject(i);
                    if (entry == null) continue;
                    String term = entry.optString("term");
                    String meaning = entry.optString("meaning");
                    if (term.trim().isEmpty() || meaning.trim().isEmpty()) continue;
                    quizEntries.add(new TermEntry(term, meaning));
                    addCard("🔊", term, meaning + (entry.optString("pronunciation").isEmpty() ? "" : "\n" + tr("النطق: ", "Pronunciation: ") + entry.optString("pronunciation")), () -> speak(term));
                }
            }
            addButton(tr("اختبر نفسك في هذا الدرس", "Take this lesson quiz"), PRIMARY,
                    () -> startQuizFromEntries(section.optString("title"), quizEntries, this::showHome));
        } catch (Exception error) {
            showError(tr("تعذر تحميل الدرس", "Could not load lesson"), error);
        }
    }

    private void showVocabulary() {
        activeTab = "learn";
        beginPage(tr("مكتبة الكلمات", "Vocabulary library"), this::showLearningHub);
        try {
            List<ContentRepository.LibraryCategory> categories = ContentRepository.loadWordCategories(this, learningLanguage);
            addText(tr("اختر موضوعًا لعرض الكلمات والاختبار.", "Choose a topic to view its words and quiz."), 13, MUTED, false, Gravity.START);
            addButton(tr("🔎  ابحث في كل الكلمات", "🔎  Search all vocabulary"), BLUE, this::showVocabularySearch);
            for (ContentRepository.LibraryCategory category : categories) {
                addCard(category.emoji, category.title, category.words.size() + " " + tr("كلمة", "words"), () -> showWordCategory(category));
            }
            if (categories.isEmpty()) addText(tr("لا توجد كلمات في هذه اللغة بعد.", "No vocabulary is available for this language yet."), 14, MUTED, false, Gravity.START);
        } catch (Exception error) {
            showError(tr("تعذر تحميل الكلمات", "Could not load vocabulary"), error);
        }
    }

    private void showVocabularySearch() {
        activeTab = "learn";
        beginPage(tr("البحث في الكلمات", "Search vocabulary"), this::showVocabulary);
        addText(tr("اكتب كلمة أو معناها للبحث في مكتبة اللغة الحالية.", "Enter a word or its meaning to search this language library."), 13, MUTED, false, Gravity.START);
        EditText query = addEditText(tr("ابحث عن كلمة أو معنى...", "Search a word or meaning..."), "", false);
        final int resultStart = pageContent.getChildCount() + 1;
        addButton(tr("بحث", "Search"), PRIMARY, () -> {
            if (pageContent.getChildCount() > resultStart) {
                pageContent.removeViews(resultStart, pageContent.getChildCount() - resultStart);
            }
            String needle = query.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (needle.isEmpty()) {
                Toast.makeText(this, tr("اكتب كلمة للبحث أولًا.", "Enter a search term first."), Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                List<ContentRepository.LibraryCategory> categories = ContentRepository.loadWordCategories(this, learningLanguage);
                ArrayList<ContentRepository.LibraryWord> matches = new ArrayList<>();
                for (ContentRepository.LibraryCategory category : categories) {
                    for (ContentRepository.LibraryWord word : category.words) {
                        if (word.word.toLowerCase(Locale.ROOT).contains(needle)
                                || word.meaning.toLowerCase(Locale.ROOT).contains(needle)) {
                            matches.add(word);
                        }
                    }
                }
                addText(tr("نتائج البحث: ", "Search results: ") + matches.size(), 15, PRIMARY, true, Gravity.START);
                if (matches.isEmpty()) {
                    addText(tr("مفيش نتائج مطابقة. جرّب كلمة تانية.", "No matching results. Try another word."), 14, MUTED, false, Gravity.START);
                    return;
                }
                int limit = Math.min(matches.size(), 60);
                for (int i = 0; i < limit; i++) {
                    ContentRepository.LibraryWord word = matches.get(i);
                    addCard("🔊", word.word, word.meaning, () -> speak(word.word));
                }
                if (matches.size() > limit) {
                    addText(tr("يتم عرض أول 60 نتيجة لتسهيل التصفح.", "Showing the first 60 results for easier browsing."), 12, MUTED, false, Gravity.CENTER);
                }
            } catch (Exception error) {
                showError(tr("تعذر البحث في الكلمات", "Vocabulary search failed"), error);
            }
        });
    }

    private void showWordCategory(ContentRepository.LibraryCategory category) {
        activeTab = "learn";
        showWordPage(category, 0);
    }

    private void showWordPage(ContentRepository.LibraryCategory category, int pageNumber) {
        activeTab = "learn";
        beginPage(category.title, this::showVocabulary);
        int total = category.words.size();
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(pageNumber, pages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(total, start + PAGE_SIZE);
        addText(tr("الكلمات ", "Words ") + (start + 1) + "–" + end + " / " + total, 13, PRIMARY, true, Gravity.START);
        for (int i = start; i < end; i++) {
            ContentRepository.LibraryWord word = category.words.get(i);
            addCard("🔊", word.word, word.meaning + (word.pronunciation.isEmpty() ? "" : "\n" + tr("النطق: ", "Pronunciation: ") + word.pronunciation), () -> speak(word.word));
        }
        if (pages > 1) {
            if (safePage > 0) addButton(tr("السابق", "Previous"), BLUE, () -> showWordPage(category, safePage - 1));
            addText(tr("الصفحة ", "Page ") + (safePage + 1) + " / " + pages, 12, MUTED, false, Gravity.CENTER);
            if (safePage < pages - 1) addButton(tr("التالي", "Next"), PRIMARY, () -> showWordPage(category, safePage + 1));
        }
        addButton(tr("اختبار هذه المجموعة", "Quiz this category"), GOLD, () -> {
            ArrayList<TermEntry> entries = new ArrayList<>();
            for (ContentRepository.LibraryWord word : category.words) entries.add(new TermEntry(word.word, word.meaning));
            startQuizFromEntries(tr("اختبار: ", "Quiz: ") + category.title, entries, this::showVocabulary);
        });
    }

    private void showSentences() {
        activeTab = "learn";
        beginPage(tr("مكتبة الجمل", "Sentence library"), this::showLearningHub);
        try {
            List<SentenceRepository.SentenceCategory> categories = SentenceRepository.loadCategories(this, learningLanguage);
            addText(tr("اختر مجموعة جمل وتدرّب على النطق والمعنى.", "Choose a sentence group and practise meaning and pronunciation."), 13, MUTED, false, Gravity.START);
            addButton(tr("🔎  ابحث في كل الجمل", "🔎  Search all sentences"), BLUE, this::showSentenceSearch);
            for (SentenceRepository.SentenceCategory category : categories) {
                addCard(category.emoji, category.title, category.sentences.size() + " " + tr("جملة", "sentences"), () -> showSentenceCategory(category, 0));
            }
        } catch (Exception error) {
            showError(tr("تعذر تحميل الجمل", "Could not load sentences"), error);
        }
    }

    private void showSentenceSearch() {
        activeTab = "learn";
        beginPage(tr("البحث في الجمل", "Search sentences"), this::showSentences);
        addText(tr("ابحث بكلمة موجودة في الجملة أو في ترجمتها.", "Search by a word in the sentence or its translation."), 13, MUTED, false, Gravity.START);
        EditText query = addEditText(tr("ابحث عن جملة أو معنى...", "Search a sentence or meaning..."), "", false);
        final int resultStart = pageContent.getChildCount() + 1;
        addButton(tr("بحث", "Search"), PRIMARY, () -> {
            if (pageContent.getChildCount() > resultStart) {
                pageContent.removeViews(resultStart, pageContent.getChildCount() - resultStart);
            }
            String needle = query.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (needle.isEmpty()) {
                Toast.makeText(this, tr("اكتب كلمة للبحث أولًا.", "Enter a search term first."), Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                List<SentenceRepository.SentenceCategory> categories = SentenceRepository.loadCategories(this, learningLanguage);
                ArrayList<SentenceRepository.LibrarySentence> matches = new ArrayList<>();
                for (SentenceRepository.SentenceCategory category : categories) {
                    for (SentenceRepository.LibrarySentence sentence : category.sentences) {
                        if (sentence.sentence.toLowerCase(Locale.ROOT).contains(needle)
                                || sentence.meaning.toLowerCase(Locale.ROOT).contains(needle)) {
                            matches.add(sentence);
                        }
                    }
                }
                addText(tr("نتائج البحث: ", "Search results: ") + matches.size(), 15, PRIMARY, true, Gravity.START);
                if (matches.isEmpty()) {
                    addText(tr("مفيش نتائج مطابقة. جرّب كلمة تانية.", "No matching results. Try another word."), 14, MUTED, false, Gravity.START);
                    return;
                }
                int limit = Math.min(matches.size(), 50);
                for (int i = 0; i < limit; i++) {
                    SentenceRepository.LibrarySentence sentence = matches.get(i);
                    addCard("🔊", sentence.sentence, sentence.meaning, () -> speak(sentence.sentence));
                }
                if (matches.size() > limit) {
                    addText(tr("يتم عرض أول 50 نتيجة لتسهيل التصفح.", "Showing the first 50 results for easier browsing."), 12, MUTED, false, Gravity.CENTER);
                }
            } catch (Exception error) {
                showError(tr("تعذر البحث في الجمل", "Sentence search failed"), error);
            }
        });
    }

    private void showSentenceCategory(SentenceRepository.SentenceCategory category, int pageNumber) {
        activeTab = "learn";
        beginPage(category.title, this::showSentences);
        int total = category.sentences.size();
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.max(0, Math.min(pageNumber, pages - 1));
        int start = safePage * PAGE_SIZE;
        int end = Math.min(total, start + PAGE_SIZE);
        addText(tr("الجمل ", "Sentences ") + (start + 1) + "–" + end + " / " + total, 13, PRIMARY, true, Gravity.START);
        for (int i = start; i < end; i++) {
            SentenceRepository.LibrarySentence sentence = category.sentences.get(i);
            addCard("🔊", sentence.sentence, sentence.meaning + (sentence.pronunciation.isEmpty() ? "" : "\n" + tr("النطق: ", "Pronunciation: ") + sentence.pronunciation), () -> speak(sentence.sentence));
        }
        if (pages > 1) {
            if (safePage > 0) addButton(tr("السابق", "Previous"), BLUE, () -> showSentenceCategory(category, safePage - 1));
            addText(tr("الصفحة ", "Page ") + (safePage + 1) + " / " + pages, 12, MUTED, false, Gravity.CENTER);
            if (safePage < pages - 1) addButton(tr("التالي", "Next"), PRIMARY, () -> showSentenceCategory(category, safePage + 1));
        }
        addButton(tr("اختبار هذه المجموعة", "Quiz this group"), GOLD, () -> {
            ArrayList<TermEntry> entries = new ArrayList<>();
            for (SentenceRepository.LibrarySentence sentence : category.sentences) entries.add(new TermEntry(sentence.sentence, sentence.meaning));
            startQuizFromEntries(tr("اختبار الجمل: ", "Sentence quiz: ") + category.title, entries, this::showSentences);
        });
    }

    private void showGrammar() {
        activeTab = "learn";
        try {
            JSONObject root = readJson("content/" + languageFolder() + "/grammar.json");
            if (!learningLanguage.equals(root.optString("language"))) throw new IllegalStateException("Language code mismatch");
            JSONArray lessons = root.optJSONArray("lessons");
            beginPage(tr("قواعد اللغة", "Grammar lessons"), this::showLearningHub);
            addText(tr("دروس مختصرة مع أمثلة واختبار لكل قاعدة.", "Short lessons with examples and a quiz for each rule."), 13, MUTED, false, Gravity.START);
            if (lessons == null) return;
            for (int i = 0; i < lessons.length(); i++) {
                JSONObject lesson = lessons.optJSONObject(i);
                if (lesson == null) continue;
                final JSONObject chosen = lesson;
                String title = isEnglishUi() ? lesson.optString("title_en", lesson.optString("title")) : lesson.optString("title");
                String ruleSummary = isEnglishUi() ? lesson.optString("rule_en", lesson.optString("rule")) : lesson.optString("rule");
                addCard("📖", title, ruleSummary, () -> showGrammarLesson(chosen));
            }
        } catch (Exception error) {
            showError(tr("تعذر تحميل القواعد", "Could not load grammar"), error);
        }
    }

    private void showGrammarLesson(JSONObject lesson) {
        activeTab = "learn";
        String title = isEnglishUi() ? lesson.optString("title_en", lesson.optString("title")) : lesson.optString("title");
        beginPage(title, this::showGrammar);
        String rule = isEnglishUi() ? lesson.optString("rule_en", lesson.optString("rule")) : lesson.optString("rule");
        addCard("📘", tr("القاعدة", "The rule"), rule, nullAction());
        JSONArray examples = lesson.optJSONArray("examples");
        if (examples != null) {
            addText(tr("أمثلة", "Examples"), 18, NAVY, true, Gravity.START);
            for (int i = 0; i < examples.length(); i++) {
                JSONObject example = examples.optJSONObject(i);
                if (example == null) continue;
                String sentence = example.optString("sentence");
                String meaning = isEnglishUi() ? example.optString("meaning_en", example.optString("meaning")) : example.optString("meaning");
                addCard("🔊", sentence, meaning, () -> speak(sentence));
            }
        }
        addButton(tr("اختبر فهمك للقاعدة", "Take the grammar quiz"), PRIMARY, () -> {
            String question = isEnglishUi() ? lesson.optString("question_en", lesson.optString("question")) : lesson.optString("question");
            String answer = lesson.optString("answer");
            JSONArray opts = lesson.optJSONArray("options");
            ArrayList<String> options = new ArrayList<>();
            if (opts != null) for (int i = 0; i < opts.length(); i++) options.add(opts.optString(i));
            ArrayList<QuizQuestion> quiz = new ArrayList<>();
            if (!answer.isEmpty() && options.size() >= 2) quiz.add(new QuizQuestion(question, answer, options));
            startQuiz(quiz, title, this::showGrammar);
        });
    }

    private void showConversations() {
        activeTab = "learn";
        try {
            JSONObject root = readJson("content/" + languageFolder() + "/conversations.json");
            if (!learningLanguage.equals(root.optString("language"))) throw new IllegalStateException("Language code mismatch");
            JSONArray dialogs = root.optJSONArray("dialogs");
            beginPage(tr("المحادثات", "Conversations"), this::showLearningHub);
            addText(tr("استمع إلى كل جملة وكررها بصوتك.", "Listen to each line and repeat it aloud."), 13, MUTED, false, Gravity.START);
            addButton(tr("ابدأ محادثة تفاعلية", "Start interactive conversation"), PRIMARY, this::startConversationPractice);
            if (dialogs == null) return;
            for (int i = 0; i < dialogs.length(); i++) {
                JSONObject dialog = dialogs.optJSONObject(i);
                if (dialog == null) continue;
                JSONArray lines = dialog.optJSONArray("lines");
                LinearLayout card = makeCardContainer();
                TextView title = new TextView(this);
                title.setTypeface(UI_FONT);
                title.setText(dialog.optString("title") + " — " + dialog.optString("meaning"));
                title.setTextColor(NAVY);
                title.setTextSize(17);
                title.setTypeface(UI_FONT_BOLD);
                card.addView(title);
                if (lines != null) {
                    for (int j = 0; j < lines.length(); j++) {
                        JSONObject line = lines.optJSONObject(j);
                        if (line == null) continue;
                        String text = line.optString("text");
                        TextView lineView = new TextView(this);
                        lineView.setTypeface(UI_FONT);
                        lineView.setText(line.optString("speaker") + ": " + text + "   🔊");
                        lineView.setTextColor(BLUE);
                        lineView.setTextSize(14);
                        lineView.setPadding(0, dp(7), 0, dp(7));
                        lineView.setOnClickListener(v -> speak(text));
                        card.addView(lineView);
                    }
                }
                addContainer(card);
            }
        } catch (Exception error) {
            showError(tr("تعذر تحميل المحادثات", "Could not load conversations"), error);
        }
    }

    private LinearLayout makeCardContainer() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(rounded(WHITE, SOFT_BORDER));
        return card;
    }

    private void addContainer(View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        pageContent.addView(view, params);
        animateEntry(view);
    }

    private void startMixedQuiz() {
        ArrayList<TermEntry> entries = new ArrayList<>();
        try {
            for (ContentRepository.LibraryCategory category : ContentRepository.loadWordCategories(this, learningLanguage)) {
                for (ContentRepository.LibraryWord word : category.words) entries.add(new TermEntry(word.word, word.meaning));
            }
            for (SentenceRepository.SentenceCategory category : SentenceRepository.loadCategories(this, learningLanguage)) {
                for (SentenceRepository.LibrarySentence sentence : category.sentences) entries.add(new TermEntry(sentence.sentence, sentence.meaning));
            }
            JSONArray sections = basicSections();
            for (int i = 0; i < sections.length(); i++) {
                JSONObject section = sections.optJSONObject(i);
                if (section == null) continue;
                JSONArray items = section.optJSONArray("items");
                if (items == null) continue;
                for (int j = 0; j < items.length(); j++) {
                    JSONObject item = items.optJSONObject(j);
                    if (item != null) entries.add(new TermEntry(item.optString("term"), item.optString("meaning")));
                }
            }
            startQuizFromEntries(tr("اختبار شامل", "General review"), entries, this::showHome);
        } catch (Exception error) {
            showError(tr("تعذر تجهيز الاختبار", "Could not prepare quiz"), error);
        }
    }

    private void startQuizFromEntries(String title, List<TermEntry> entries, Runnable returnAction) {
        ArrayList<TermEntry> shuffled = new ArrayList<>(entries);
        Collections.shuffle(shuffled);
        ArrayList<QuizQuestion> questions = new ArrayList<>();
        for (TermEntry target : shuffled) {
            if (target.term == null || target.term.trim().isEmpty()
                    || target.meaning == null || target.meaning.trim().isEmpty()) continue;
            ArrayList<String> candidates = new ArrayList<>();
            for (TermEntry other : shuffled) {
                if (other.meaning != null && !other.meaning.trim().isEmpty()
                        && !other.meaning.equals(target.meaning) && !candidates.contains(other.meaning)) {
                    candidates.add(other.meaning);
                    if (candidates.size() >= 3) break;
                }
            }
            ArrayList<String> options = new ArrayList<>(candidates);
            options.add(target.meaning);
            if (options.size() >= 2) {
                Collections.shuffle(options);
                questions.add(new QuizQuestion(target.term, target.meaning, options, target.term));
            }
            if (questions.size() >= 10) break;
        }
        startQuiz(questions, title, returnAction);
    }

    private void startQuiz(List<QuizQuestion> questions, String title, Runnable returnAction) {
        quizSessionActive = true;
        activeQuiz = new ArrayList<>(questions);
        quizIndex = 0;
        quizScore = 0;
        selectedAnswer = null;
        activeQuizTitle = title;
        quizReturnAction = returnAction;
        quizResultSaved = false;
        renderQuizQuestion();
    }

    private void renderQuizQuestion() {
        if (activeQuiz.isEmpty()) {
            beginPage(tr("الاختبار غير متاح", "Quiz unavailable"), this::leaveQuiz);
            addText(tr("لا توجد بيانات كافية لإنشاء أسئلة اختيار من متعدد.", "There is not enough data to create multiple-choice questions."), 14, MUTED, false, Gravity.START);
            return;
        }
        if (quizIndex >= activeQuiz.size()) {
            renderQuizResult();
            return;
        }
        QuizQuestion question = activeQuiz.get(quizIndex);
        beginPage(activeQuizTitle, this::leaveQuiz);
        addText(tr("السؤال ", "Question ") + (quizIndex + 1) + " / " + activeQuiz.size(), 13, PRIMARY, true, Gravity.START);
        ProgressBar quizProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        quizProgress.setMax(Math.max(1, activeQuiz.size()));
        quizProgress.setProgress(quizIndex + 1);
        quizProgress.setProgressTintList(ColorStateList.valueOf(PRIMARY));
        quizProgress.setProgressBackgroundTintList(ColorStateList.valueOf(SOFT_BORDER));
        LinearLayout.LayoutParams quizBarParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(9));
        quizBarParams.bottomMargin = dp(14);
        pageContent.addView(quizProgress, quizBarParams);
        addCard("❓", tr("اختر المعنى الصحيح", "Choose the correct meaning"), question.prompt, nullAction());
        for (String option : question.options) {
            boolean chosen = option.equals(selectedAnswer);
            boolean revealCorrect = selectedAnswer != null && option.equals(question.correctAnswer);
            int color = revealCorrect ? SOFT_SUCCESS : (chosen ? SOFT_ERROR : WHITE);
            LinearLayout optionView = makeCardContainer();
            optionView.setBackground(rippleBackground(color, SOFT_BORDER));
            optionView.setClickable(true);
            optionView.setFocusable(true);
            optionView.setElevation(dp(1));
            TextView text = new TextView(this);
            text.setTypeface(UI_FONT);
            text.setText(option);
            text.setTextColor(NAVY);
            text.setTextSize(15);
            text.setTypeface(chosen || revealCorrect ? UI_FONT_BOLD : UI_FONT);
            optionView.addView(text);
            addContainer(optionView);
            animateEntry(optionView);
            attachPressAnimation(optionView);
            optionView.setOnClickListener(v -> {
                if (selectedAnswer != null) return;
                selectedAnswer = option;
                boolean correct = option.equals(question.correctAnswer);
                updateSmartReviewForAnswer(question, correct);
                updateMistakeLog(question, option, correct);
                playFeedback(correct);
                renderQuizQuestion();
            });
        }
        if (selectedAnswer != null) {
            boolean correct = selectedAnswer.equals(question.correctAnswer);
            addText(correct ? tr("إجابة صحيحة ✓", "Correct answer ✓") : tr("الإجابة الصحيحة: ", "Correct answer: ") + question.correctAnswer,
                    15, correct ? SUCCESS : RED, true, Gravity.START);
            addButton(quizIndex == activeQuiz.size() - 1 ? tr("عرض النتيجة", "Show result") : tr("السؤال التالي", "Next question"), PRIMARY, () -> {
                if (selectedAnswer.equals(question.correctAnswer)) quizScore++;
                quizIndex++;
                selectedAnswer = null;
                renderQuizQuestion();
            });
        }
    }

    private void renderQuizResult() {
        beginPage(tr("نتيجة الاختبار", "Quiz result"), this::leaveQuiz);
        boolean passed = quizScore >= Math.ceil(activeQuiz.size() * 0.6d);
        addText(passed ? "🏆" : "📘", 42, GOLD, true, Gravity.CENTER);
        addText(passed ? tr("أحسنت! اجتزت الاختبار", "Great work! You passed") : tr("واصل التدريب وحاول مرة أخرى", "Keep practising and try again"), 20, NAVY, true, Gravity.CENTER);
        addText(tr("درجتك: ", "Your score: ") + quizScore + " / " + activeQuiz.size(), 18, SUCCESS, true, Gravity.CENTER);
        addText(tr("درجة النجاح 60% أو أكثر.", "The passing score is 60% or higher."), 13, MUTED, false, Gravity.CENTER);
        if (placementMode) {
            int level = calculatePlacementLevel();
            addCard("🧭", tr("مستواك المقترح", "Your suggested level"), levelLabel(level), nullAction());
            addText(placementAdvice(level), 13, MUTED, false, Gravity.CENTER);
        }
        addButton(tr("حفظ النتيجة والعودة", "Save result and return"), PRIMARY, () -> {
            if (!quizResultSaved) {
                recordQuizResult(passed);
                if (placementMode) {
                    int placement = calculatePlacementLevel();
                    preferences.edit().putInt("placement_level_" + learningLanguage, placement)
                            .putInt("adaptive_level_" + learningLanguage, placement)
                            .putString("placement_date_" + learningLanguage, LocalDate.now().toString()).apply();
                    syncLanguageProgressToDatabase(learningLanguage);
                    placementMode = false;
                }
                quizResultSaved = true;
            }
            quizSessionActive = false;
            if (quizReturnAction != null) quizReturnAction.run(); else showHome();
        });
    }

    private void leaveQuiz() {
        quizSessionActive = false;
        placementMode = false;
        if (quizReturnAction != null) quizReturnAction.run();
        else showHome();
    }

    private void recordQuizResult(boolean passed) {
        String suffix = learningLanguage;
        int completed = preferences.getInt("completed_" + suffix, 0) + 1;
        String today = LocalDate.now().toString();
        String dailyKey = "daily_quizzes_" + suffix + "_" + today;
        int dailyCount = preferences.getInt(dailyKey, 0) + 1;
        int totalQuestions = preferences.getInt("questions_total_" + suffix, 0) + activeQuiz.size();
        int correctQuestions = preferences.getInt("questions_correct_" + suffix, 0) + quizScore;
        preferences.edit()
                .putInt("completed_" + suffix, completed)
                .putInt(dailyKey, dailyCount)
                .putInt("questions_total_" + suffix, totalQuestions)
                .putInt("questions_correct_" + suffix, correctQuestions)
                .putString("last_quiz_title_" + suffix, activeQuizTitle)
                .putString("last_quiz_score_" + suffix, quizScore + " / " + activeQuiz.size())
                .apply();
        updateStreak(suffix);
        updateAdaptiveLevelAfterQuiz(suffix);
        if (passed) {
            int coins = preferences.getInt("coins_" + suffix, 0) + 10 + quizScore;
            preferences.edit().putInt("coins_" + suffix, coins).apply();
            Toast.makeText(this, tr("مبروك! حصلت على نقاط خبرة.", "Congratulations! You earned XP."), Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, tr("كل محاولة بتعلّمك حاجة جديدة. جرّب مرة تانية!", "Every attempt teaches you something. Try again!"), Toast.LENGTH_LONG).show();
        }
        if (database != null) {
            database.recordQuizAttempt(learnerId, suffix, activeQuizTitle, quizScore,
                    activeQuiz.size(), passed, placementMode);
            database.incrementDailyActivity(learnerId, suffix, today, "quiz", passed ? 10 + quizScore : 0);
        }
        syncLanguageProgressToDatabase(suffix);
    }

    private void updateStreak(String suffix) {
        String today = LocalDate.now().toString();
        String last = preferences.getString("last_study_" + suffix, "");
        int streak = preferences.getInt("streak_" + suffix, 0);
        if (!today.equals(last)) {
            if (last.isEmpty()) streak = 1;
            else {
                long days = ChronoUnit.DAYS.between(LocalDate.parse(last), LocalDate.now());
                streak = days == 1 ? streak + 1 : 1;
            }
            preferences.edit().putString("last_study_" + suffix, today)
                    .putInt("streak_" + suffix, streak).apply();
        }
        syncLanguageProgressToDatabase(suffix);
    }

    private void playFeedback(boolean correct) {
        if (soundPool == null) return;
        boolean loaded = correct ? correctSoundLoaded : wrongSoundLoaded;
        if (!loaded) {
            pendingFeedback = correct ? 1 : -1;
            return;
        }
        playLoadedFeedback(correct);
    }

    private void playLoadedFeedback(boolean correct) {
        if (soundPool == null) return;
        int soundId = correct ? correctSoundId : wrongSoundId;
        if (soundId == 0) return;
        try {
            soundPool.play(soundId, 1f, 1f, 1, 0, 1f);
        } catch (RuntimeException ignored) { }
    }

    // ---------------------------------------------------------------------
    // Smart learning features: placement, spaced review, conversation,
    // pronunciation feedback, progress analytics and world journey.
    // ---------------------------------------------------------------------

    private ArrayList<TermEntry> collectLearningEntries(boolean includeSentences) throws Exception {
        ArrayList<TermEntry> entries = new ArrayList<>();
        for (ContentRepository.LibraryCategory category : ContentRepository.loadWordCategories(this, learningLanguage)) {
            for (ContentRepository.LibraryWord word : category.words) {
                if (word.word != null && word.meaning != null && !word.word.trim().isEmpty() && !word.meaning.trim().isEmpty()) {
                    entries.add(new TermEntry(word.word, word.meaning));
                }
            }
        }
        if (includeSentences) {
            for (SentenceRepository.SentenceCategory category : SentenceRepository.loadCategories(this, learningLanguage)) {
                for (SentenceRepository.LibrarySentence sentence : category.sentences) {
                    if (sentence.sentence != null && sentence.meaning != null
                            && !sentence.sentence.trim().isEmpty() && !sentence.meaning.trim().isEmpty()) {
                        entries.add(new TermEntry(sentence.sentence, sentence.meaning));
                    }
                }
            }
        }
        return entries;
    }

    private void startPlacementTest() {
        try {
            ArrayList<TermEntry> entries = collectLearningEntries(true);
            if (entries.size() < 10) {
                Toast.makeText(this, tr("المحتوى غير كافٍ لاختبار تحديد المستوى.", "There is not enough content for a placement test."), Toast.LENGTH_LONG).show();
                return;
            }
            placementMode = true;
            startQuizFromEntries(tr("اختبار تحديد المستوى", "Placement test"), entries, this::showHome);
        } catch (Exception error) {
            placementMode = false;
            showError(tr("تعذر بدء اختبار المستوى", "Could not start placement test"), error);
        }
    }

    private int calculatePlacementLevel() {
        if (activeQuiz.isEmpty()) return 0;
        double ratio = (double) quizScore / (double) activeQuiz.size();
        if (ratio < 0.40d) return 0;
        if (ratio < 0.75d) return 1;
        return 2;
    }

    private String levelLabel(int level) {
        if (level <= 0) return tr("مبتدئ", "Beginner");
        if (level == 1) return tr("أساسي", "Elementary");
        return tr("متوسط", "Intermediate");
    }

    private String placementAdvice(int level) {
        if (level <= 0) return tr("ابدأ بالحروف والكلمات الأساسية، وخذ وقتك في بناء الأساس.",
                "Start with letters and essential vocabulary, and build a strong foundation.");
        if (level == 1) return tr("ابدأ بالجمل اليومية والقواعد الأساسية، وراجع الكلمات الصعبة.",
                "Start with everyday sentences and core grammar, and review difficult words.");
        return tr("يمكنك البدء بالمحادثات والقصص والتعبيرات الأكثر تقدمًا.",
                "You can start with conversations, stories and more advanced expressions.");
    }

    private JSONArray loadSmartReviewItems() {
        try {
            return new JSONArray(preferences.getString("smart_review_" + learningLanguage, "[]"));
        } catch (Exception ignored) {
            return new JSONArray();
        }
    }

    private void saveSmartReviewItems(JSONArray items) {
        preferences.edit().putString("smart_review_" + learningLanguage, items.toString()).apply();
        if (database != null) database.syncReviewItemsFromJson(learnerId, learningLanguage, items);
    }

    private void updateSmartReviewForAnswer(QuizQuestion question, boolean correct) {
        if (question == null || question.reviewKey == null || question.reviewKey.trim().isEmpty()) return;
        JSONArray items = loadSmartReviewItems();
        int found = -1;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && question.reviewKey.equals(item.optString("term"))) {
                found = i;
                break;
            }
        }
        if (!correct) {
            JSONObject item = found >= 0 ? items.optJSONObject(found) : new JSONObject();
            if (item == null) item = new JSONObject();
            try {
                item.put("term", question.reviewKey);
                item.put("meaning", question.correctAnswer);
                item.put("due", LocalDate.now().toString());
                item.put("interval", 1);
                item.put("streak", 0);
                item.put("last_result", "again");
                if (found >= 0) items.put(found, item); else items.put(item);
                saveSmartReviewItems(items);
            } catch (Exception ignored) { }
        } else if (found >= 0) {
            JSONObject item = items.optJSONObject(found);
            if (item != null) {
                int streak = item.optInt("streak", 0) + 1;
                if (streak >= 3) {
                    items.remove(found);
                } else {
                    int interval = streak == 1 ? 3 : 7;
                    try {
                        item.put("streak", streak);
                        item.put("interval", interval);
                        item.put("due", LocalDate.now().plusDays(interval).toString());
                        item.put("last_result", "remembered");
                        items.put(found, item);
                    } catch (Exception ignored) { }
                }
                saveSmartReviewItems(items);
            }
        }
    }

    private void showSmartReview() {
        activeTab = "learn";
        beginPage(tr("المراجعة الذكية", "Smart review"), this::showLearningHub);
        JSONArray items = loadSmartReviewItems();
        LocalDate today = LocalDate.now();
        ArrayList<TermEntry> dueEntries = new ArrayList<>();
        int upcoming = 0;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String term = item.optString("term");
            String meaning = item.optString("meaning");
            String due = item.optString("due", today.toString());
            if (term.trim().isEmpty() || meaning.trim().isEmpty()) continue;
            try {
                if (!LocalDate.parse(due).isAfter(today)) dueEntries.add(new TermEntry(term, meaning));
                else upcoming++;
            } catch (Exception ignored) {
                dueEntries.add(new TermEntry(term, meaning));
            }
        }
        addCard("🧠", tr("موعد المراجعة", "Review status"), dueEntries.size()
                + tr(" عنصر جاهز للمراجعة • ", " items due • ") + upcoming
                + tr(" مراجعات لاحقة", " scheduled later"), nullAction());
        addText(tr("العناصر التي تخطئ فيها تعود تلقائيًا. وعندما تتذكرها أكثر من مرة، تزيد المدة بين المراجعات.",
                "Items you miss return automatically. As you remember them repeatedly, the interval between reviews grows."), 13, MUTED, false, Gravity.START);
        if (dueEntries.isEmpty()) {
            addText(tr("ممتاز! لا توجد عناصر مستحقة اليوم.", "Great! Nothing is due today."), 16, SUCCESS, true, Gravity.CENTER);
            if (upcoming > 0) addText(tr("لديك عناصر مجدولة لأيام قادمة.", "You have items scheduled for upcoming days."), 13, MUTED, false, Gravity.CENTER);
        } else {
            int displayLimit = Math.min(15, dueEntries.size());
            for (int i = 0; i < displayLimit; i++) {
                TermEntry entry = dueEntries.get(i);
                addCard("🔁", entry.term, entry.meaning, () -> speak(entry.term));
                addButton(tr("أتذكرها ✓", "I remembered ✓"), PRIMARY, () -> {
                    updateSingleReview(entry.term, true);
                    showSmartReview();
                });
                addButton(tr("ما زالت صعبة – راجعها غدًا", "Still difficult – review tomorrow"), BLUE, () -> {
                    updateSingleReview(entry.term, false);
                    showSmartReview();
                });
            }
            if (dueEntries.size() > displayLimit) {
                addText(tr("يتم عرض أول 15 عنصرًا لتسهيل المراجعة. الاختبار يشمل كل العناصر المستحقة.",
                        "Showing the first 15 items for easier review. The quiz includes every due item."), 11, MUTED, false, Gravity.CENTER);
            }
            addButton(tr("اختبرني في العناصر المستحقة", "Quiz me on due items"), GOLD,
                    () -> startQuizFromEntries(tr("اختبار المراجعة الذكية", "Smart review quiz"), dueEntries, this::showSmartReview));
        }
    }

    private void updateSingleReview(String term, boolean remembered) {
        JSONArray items = loadSmartReviewItems();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null || !term.equals(item.optString("term"))) continue;
            try {
                if (remembered) {
                    int streak = item.optInt("streak", 0) + 1;
                    if (streak >= 3) {
                        items.remove(i);
                    } else {
                        int interval = streak == 1 ? 3 : 7;
                        item.put("streak", streak);
                        item.put("interval", interval);
                        item.put("due", LocalDate.now().plusDays(interval).toString());
                        item.put("last_result", "remembered");
                        items.put(i, item);
                    }
                } else {
                    item.put("streak", 0);
                    item.put("interval", 1);
                    item.put("due", LocalDate.now().plusDays(1).toString());
                    item.put("last_result", "again");
                    items.put(i, item);
                }
            } catch (Exception ignored) { }
            break;
        }
        saveSmartReviewItems(items);
    }

    // ------------------------------------------------------------------
    // Personal learning tools: mistake history, adaptive recommendations
    // and a transparent five-stage learning path.
    // ------------------------------------------------------------------

    private JSONArray loadMistakeLog() {
        try {
            return new JSONArray(preferences.getString("mistake_log_" + learningLanguage, "[]"));
        } catch (Exception ignored) {
            return new JSONArray();
        }
    }

    private void saveMistakeLog(JSONArray items) {
        preferences.edit().putString("mistake_log_" + learningLanguage, items.toString()).apply();
        if (database != null) database.syncMistakesFromJson(learnerId, learningLanguage, items);
    }

    private int findMistakeIndex(JSONArray items, String term) {
        if (items == null || term == null) return -1;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && term.equals(item.optString("term"))) return i;
        }
        return -1;
    }

    private void updateMistakeLog(QuizQuestion question, String chosenAnswer, boolean correct) {
        if (question == null || question.reviewKey == null || question.reviewKey.trim().isEmpty()) return;
        JSONArray items = loadMistakeLog();
        int index = findMistakeIndex(items, question.reviewKey);
        JSONObject item = index >= 0 ? items.optJSONObject(index) : new JSONObject();
        if (item == null) item = new JSONObject();
        try {
            item.put("term", question.reviewKey);
            item.put("meaning", question.correctAnswer == null ? "" : question.correctAnswer);
            JSONArray savedOptions = new JSONArray();
            for (String option : question.options) savedOptions.put(option);
            item.put("options", savedOptions);
            if (correct) {
                if (index >= 0) {
                    item.put("resolved", true);
                    item.put("resolved_date", LocalDate.now().toString());
                    item.put("correct_after_mistake", item.optInt("correct_after_mistake", 0) + 1);
                    item.put("last_answer", chosenAnswer == null ? "" : chosenAnswer);
                    items.put(index, item);
                }
            } else {
                item.put("resolved", false);
                item.put("mistakes", item.optInt("mistakes", 0) + 1);
                item.put("last_answer", chosenAnswer == null ? "" : chosenAnswer);
                item.put("last_wrong_date", LocalDate.now().toString());
                item.put("last_seen", System.currentTimeMillis());
                item.put("correct_after_mistake", 0);
                if (index >= 0) items.put(index, item); else items.put(item);
            }
            saveMistakeLog(items);
        } catch (Exception ignored) {
            // A damaged local record must never stop a quiz from continuing.
        }
    }

    private int countUnresolvedMistakes() {
        JSONArray items = loadMistakeLog();
        int count = 0;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && !item.optBoolean("resolved", false)) count++;
        }
        return count;
    }

    private ArrayList<TermEntry> unresolvedMistakeEntries() {
        JSONArray items = loadMistakeLog();
        ArrayList<TermEntry> entries = new ArrayList<>();
        for (int i = items.length() - 1; i >= 0; i--) {
            JSONObject item = items.optJSONObject(i);
            if (item == null || item.optBoolean("resolved", false)) continue;
            String term = item.optString("term", "").trim();
            String meaning = item.optString("meaning", "").trim();
            if (!term.isEmpty() && !meaning.isEmpty()) entries.add(new TermEntry(term, meaning));
        }
        return entries;
    }

    private void showMistakeLog() {
        activeTab = "learn";
        beginPage(tr("سجل أخطائي", "My mistakes"), this::showLearningHub);
        JSONArray items = loadMistakeLog();
        ArrayList<TermEntry> unresolved = unresolvedMistakeEntries();
        int resolved = Math.max(0, items.length() - unresolved.size());
        addCard("📝", tr("أخطاؤك فرصة للتقدم", "Mistakes are a chance to improve"),
                unresolved.size() + tr(" خطأ مفتوح • ", " open mistakes • ") + resolved
                        + tr(" تمت مراجعته", " reviewed"), nullAction());
        addText(tr("الإجابة الخاطئة لا تُحذف؛ عندما تجيب عن العنصر بشكل صحيح في اختبار لاحق، يتم وضع علامة تمت مراجعته.",
                "Incorrect answers stay here. When you answer an item correctly in a later quiz, it is marked as reviewed."),
                13, MUTED, false, Gravity.START);
        if (!unresolved.isEmpty()) {
            addButton(tr("اختبرني في أخطائي", "Quiz me on my mistakes"), PRIMARY, this::startMistakeQuiz);
            addSectionTitle(tr("تحتاج إلى تدريب", "Needs practice"), tr("العناصر التي لم تُتقنها بعد.", "Items you have not mastered yet."));
            int shown = 0;
            for (int i = items.length() - 1; i >= 0 && shown < 40; i--) {
                JSONObject item = items.optJSONObject(i);
                if (item == null || item.optBoolean("resolved", false)) continue;
                String term = item.optString("term", "");
                String meaning = item.optString("meaning", "");
                int mistakes = item.optInt("mistakes", 1);
                String lastAnswer = item.optString("last_answer", "");
                String detail = meaning + " • " + tr("مرات الخطأ: ", "Mistakes: ") + mistakes;
                if (!lastAnswer.isEmpty()) detail += " • " + tr("إجابتك السابقة: ", "Last answer: ") + lastAnswer;
                addCard("🔁", term, detail, () -> speak(term));
                addButton(tr("اعتبرني أتقنتها", "Mark as learned"), BLUE, () -> {
                    int index = findMistakeIndex(loadMistakeLog(), term);
                    JSONArray refreshed = loadMistakeLog();
                    if (index >= 0) {
                        JSONObject record = refreshed.optJSONObject(index);
                        if (record != null) {
                            try {
                                record.put("resolved", true);
                                record.put("resolved_date", LocalDate.now().toString());
                                refreshed.put(index, record);
                                saveMistakeLog(refreshed);
                            } catch (Exception ignored) { }
                        }
                    }
                    showMistakeLog();
                });
                shown++;
            }
        } else {
            addText(tr("رائع! لا توجد أخطاء مفتوحة الآن. استمر في التعلّم للحفاظ على تقدمك.",
                    "Great! You have no open mistakes right now. Keep learning to maintain your progress."),
                    16, SUCCESS, true, Gravity.CENTER);
        }
        if (resolved > 0) {
            addSectionTitle(tr("أخطاء تمت مراجعتها", "Reviewed mistakes"), tr("آخر العناصر التي أجبت عنها بشكل صحيح.", "Recent items you have answered correctly."));
            int shown = 0;
            for (int i = items.length() - 1; i >= 0 && shown < 10; i--) {
                JSONObject item = items.optJSONObject(i);
                if (item == null || !item.optBoolean("resolved", false)) continue;
                addCard("✅", item.optString("term"), item.optString("meaning"), nullAction());
                shown++;
            }
        }
        if (items.length() > 0) {
            addButton(tr("مسح سجل الأخطاء بالكامل", "Clear all mistake history"), RED, () ->
                    new AlertDialog.Builder(this)
                            .setTitle(tr("مسح السجل؟", "Clear history?"))
                            .setMessage(tr("سيتم حذف سجل الأخطاء لهذه اللغة فقط.", "This will delete the mistake history for this language only."))
                            .setNegativeButton(tr("إلغاء", "Cancel"), null)
                            .setPositiveButton(tr("مسح", "Clear"), (dialog, which) -> {
                                saveMistakeLog(new JSONArray());
                                showMistakeLog();
                            }).show());
        }
    }

    private void startMistakeQuiz() {
        JSONArray items = loadMistakeLog();
        ArrayList<QuizQuestion> questions = new ArrayList<>();
        ArrayList<TermEntry> allEntries = new ArrayList<>();
        try {
            allEntries = collectLearningEntries(true);
        } catch (Exception error) {
            showError(tr("تعذر تحميل المحتوى", "Could not load learning content"), error);
            return;
        }
        for (int i = items.length() - 1; i >= 0; i--) {
            JSONObject item = items.optJSONObject(i);
            if (item == null || item.optBoolean("resolved", false)) continue;
            String term = item.optString("term", "").trim();
            String meaning = item.optString("meaning", "").trim();
            if (term.isEmpty() || meaning.isEmpty()) continue;
            ArrayList<String> options = new ArrayList<>();
            JSONArray savedOptions = item.optJSONArray("options");
            if (savedOptions != null) {
                for (int j = 0; j < savedOptions.length(); j++) {
                    String option = savedOptions.optString(j, "").trim();
                    if (!option.isEmpty() && !options.contains(option)) options.add(option);
                }
            }
            if (!options.contains(meaning)) options.add(meaning);
            if (options.size() < 2) {
                for (TermEntry other : allEntries) {
                    if (other.meaning == null || other.meaning.trim().isEmpty()
                            || other.meaning.equals(meaning) || options.contains(other.meaning)) continue;
                    options.add(other.meaning);
                    if (options.size() >= 3) break;
                }
            }
            if (options.size() >= 2) {
                Collections.shuffle(options);
                questions.add(new QuizQuestion(term, meaning, options, term));
            }
            if (questions.size() >= 10) break;
        }
        if (questions.isEmpty()) {
            Toast.makeText(this, tr("لا توجد أخطاء جاهزة للاختبار الآن.", "There are no mistakes ready for a quiz."), Toast.LENGTH_SHORT).show();
            showMistakeLog();
            return;
        }
        startQuiz(questions, tr("اختبار سجل أخطائي", "Mistake review quiz"), this::showMistakeLog);
    }

    private int overallAccuracy() {
        int total = preferences.getInt("questions_total_" + learningLanguage, 0);
        int correct = preferences.getInt("questions_correct_" + learningLanguage, 0);
        return total <= 0 ? 0 : Math.round(100f * correct / total);
    }

    private int getDueReviewCount() {
        JSONArray items = loadSmartReviewItems();
        LocalDate today = LocalDate.now();
        int due = 0;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            try {
                if (!LocalDate.parse(item.optString("due", today.toString())).isAfter(today)) due++;
            } catch (Exception ignored) {
                due++;
            }
        }
        return due;
    }

    private int adaptiveLevelValue() {
        int saved = preferences.getInt("adaptive_level_" + learningLanguage,
                preferences.getInt("placement_level_" + learningLanguage, 0));
        return Math.max(0, Math.min(2, saved));
    }

    private String adaptiveLevelLabel() {
        return levelLabel(adaptiveLevelValue());
    }

    private void updateAdaptiveLevelAfterQuiz(String language) {
        if (activeQuiz == null || activeQuiz.isEmpty()) return;
        double ratio = (double) quizScore / (double) activeQuiz.size();
        int current = preferences.getInt("adaptive_level_" + language,
                preferences.getInt("placement_level_" + language, 0));
        if (ratio >= 0.85d) current = Math.min(2, current + 1);
        else if (ratio < 0.45d) current = Math.max(0, current - 1);
        preferences.edit().putInt("adaptive_level_" + language, current)
                .putString("adaptive_updated_" + language, LocalDate.now().toString()).apply();
    }

    private void showAdaptiveLearning() {
        activeTab = "learn";
        beginPage(tr("خطة التعلم المتكيف", "Adaptive learning plan"), this::showLearningHub);
        int mistakes = countUnresolvedMistakes();
        int due = getDueReviewCount();
        int accuracy = overallAccuracy();
        int adaptiveLevel = adaptiveLevelValue();
        addCard("🧭", tr("مستواك المقترح حاليًا", "Your suggested level"), adaptiveLevelLabel(), nullAction());
        addText(tr("تتغير التوصيات بعد الاختبارات حسب إجاباتك الصحيحة والأخطاء التي تحتاج إلى تدريب.",
                "Recommendations change after quizzes based on your answers and the items that need practice."), 13, MUTED, false, Gravity.START);

        if (mistakes > 0) {
            addSectionTitle(tr("أهم توصية لك الآن", "Your top recommendation"), tr("ابدأ بالعناصر التي أخطأت فيها أكثر من مرة.", "Start with the items you have missed."));
            addCard("📝", tr("مراجعة أخطائك", "Review your mistakes"), mistakes + tr(" عنصر يحتاج إلى تدريب", " items need practice"), this::showMistakeLog);
            addButton(tr("ابدأ اختبار أخطائي", "Start my mistake quiz"), PRIMARY, this::startMistakeQuiz);
        } else if (due > 0) {
            addSectionTitle(tr("مراجعتك جاهزة", "Your review is ready"), tr("لديك عناصر حان موعد تذكرها.", "Some items are due for review."));
            addCard("🧠", tr("المراجعة الذكية", "Smart review"), due + tr(" عنصر مستحق اليوم", " items due today"), this::showSmartReview);
            addButton(tr("ابدأ المراجعة", "Start review"), PRIMARY, this::showSmartReview);
        } else if (accuracy > 0 && accuracy < 70) {
            addSectionTitle(tr("ثبّت الأساسيات", "Strengthen the foundations"), tr("دقتك الحالية تشير إلى أن اختبارًا قصيرًا سيساعدك.", "Your current accuracy suggests a short practice quiz could help."));
            addCard("🎯", tr("تدريب متنوع", "Mixed practice"), accuracy + "% " + tr("دقة إجاباتك حتى الآن", "overall answer accuracy"), this::startMixedQuiz);
            addButton(tr("ابدأ تدريبًا قصيرًا", "Start a short practice"), PRIMARY, this::startMixedQuiz);
        } else if (preferences.getInt("listening_success_" + learningLanguage, 0) == 0) {
            addSectionTitle(tr("طوّر مهارة الاستماع", "Build your listening skill"), tr("جرّب تمرين الاستماع لتدريب أذنك على اللغة.", "Try a listening exercise to train your ear."));
            addCard("🎧", tr("اختبار الاستماع", "Listening practice"), tr("استمع واكتب ما تسمعه", "Listen and type what you hear"), this::showListeningChallenge);
        } else if (preferences.getInt("writing_success_" + learningLanguage, 0) == 0) {
            addSectionTitle(tr("جرّب الكتابة", "Try writing"), tr("حوّل المعنى إلى جملة باللغة التي تتعلمها.", "Turn a meaning into a sentence in your learning language."));
            addCard("✍️", tr("تحدي الكتابة", "Writing challenge"), tr("تدرب على تكوين الجمل", "Practise building sentences"), this::showWritingChallenge);
        } else {
            addSectionTitle(tr("أنت تتقدم بشكل جيد", "You are making good progress"), tr("حافظ على التوازن بين القراءة والاستماع والمحادثة.", "Keep a balance between reading, listening and speaking."));
            addCard("📚", tr("قصة جديدة", "A new story"), tr("تدرّب على الفهم من خلال السياق", "Practise comprehension in context"), this::showStories);
        }

        addSectionTitle(tr("توصياتك", "Your learning recommendations"), tr("يمكنك تغيير ترتيب التعلم حسب هدفك.", "Choose another skill whenever it suits your goal."));
        addCard("🗺️", tr("خريطة المستويات", "Learning level map"), tr("اعرف المرحلة التالية في رحلتك", "See the next stage in your journey"), this::showLevelMap);
        addCard("🧠", tr("المراجعة الذكية", "Smart review"), tr("العناصر التي حان موعد مراجعتها", "Items scheduled for review"), this::showSmartReview);
        addCard("🎙️", tr("تحدي النطق", "Pronunciation challenge"), tr("حسّن قدرتك على نطق العبارات", "Improve your spoken practice"), this::showPronunciationChallenge);
    }

    private void showLevelMap() {
        activeTab = "learn";
        beginPage(tr("خريطة المستويات", "Learning level map"), this::showLearningHub);
        int quizzes = preferences.getInt("completed_" + learningLanguage, 0);
        int accuracy = overallAccuracy();
        int stories = preferences.getInt("stories_completed_" + learningLanguage, 0);
        int listening = preferences.getInt("listening_success_" + learningLanguage, 0);
        int writing = preferences.getInt("writing_success_" + learningLanguage, 0);

        String[] codes = {"A1", "A2", "B1", "B2", "C1"};
        String[] names = {
                tr("البداية", "Starter"),
                tr("الأساسيات اليومية", "Everyday basics"),
                tr("التواصل المستقل", "Independent communication"),
                tr("التواصل بثقة", "Confident communication"),
                tr("التعبير المتقدم", "Advanced expression")
        };
        String[] descriptions = {
                tr("الحروف والكلمات والجمل القصيرة.", "Letters, words and short sentences."),
                tr("مواقف يومية وتعبيرات أساسية.", "Everyday situations and essential expressions."),
                tr("فهم النصوص والمحادثات المعتادة.", "Understand familiar texts and conversations."),
                tr("توسيع المفردات والاستماع والكتابة.", "Expand vocabulary, listening and writing."),
                tr("قراءة القصص والتعبير بتنوع أكبر.", "Read stories and express ideas with more variety.")
        };
        boolean[] unlocked = new boolean[5];
        unlocked[0] = true;
        unlocked[1] = quizzes >= 2 && accuracy >= 50;
        unlocked[2] = unlocked[1] && quizzes >= 4 && accuracy >= 60 && stories >= 1;
        unlocked[3] = unlocked[2] && quizzes >= 7 && accuracy >= 65 && listening >= 1;
        unlocked[4] = unlocked[3] && quizzes >= 10 && accuracy >= 70 && writing >= 1;

        addCard("🗺️", tr("رحلتك التعليمية", "Your learning path"),
                tr("الاختبارات المكتملة: ", "Completed quizzes: ") + quizzes + " • "
                        + tr("الدقة: ", "Accuracy: ") + accuracy + "%", nullAction());
        addText(tr("هذه مراحل تعلم داخل لِساني مستوحاة من تسميات CEFR، وليست شهادة أو اختبارًا رسميًا معتمدًا.",
                "These are in-app learning stages inspired by CEFR labels, not an official accredited assessment or certificate."),
                12, MUTED, false, Gravity.START);

        int current = 0;
        for (int i = 0; i < unlocked.length; i++) if (unlocked[i]) current = i;
        addSectionTitle(tr("مرحلتك الحالية", "Your current stage"), codes[current] + " • " + names[current]);
        for (int i = 0; i < codes.length; i++) {
            final int index = i;
            String status = unlocked[i]
                    ? (i == current ? tr("متاح الآن • مرحلتك الحالية", "Available now • Current stage") : tr("مفتوح", "Unlocked"))
                    : tr("مغلق – أكمل المتطلبات أولًا", "Locked – complete the requirements first");
            String requirement;
            switch (i) {
                case 0: requirement = tr("متاح للبدء", "Available to start"); break;
                case 1: requirement = tr("اختباران على الأقل ودقة 50%", "At least 2 quizzes and 50% accuracy"); break;
                case 2: requirement = tr("4 اختبارات + دقة 60% + قصة مكتملة", "4 quizzes + 60% accuracy + 1 completed story"); break;
                case 3: requirement = tr("7 اختبارات + دقة 65% + تمرين استماع ناجح", "7 quizzes + 65% accuracy + 1 successful listening task"); break;
                default: requirement = tr("10 اختبارات + دقة 70% + تمرين كتابة ناجح", "10 quizzes + 70% accuracy + 1 successful writing task"); break;
            }
            addCard(unlocked[i] ? "🔓" : "🔒", codes[i] + " • " + names[i], descriptions[i] + "\n" + status + "\n" + requirement,
                    () -> {
                        if (!unlocked[index]) {
                            new AlertDialog.Builder(this)
                                    .setTitle(codes[index] + " • " + names[index])
                                    .setMessage(requirement)
                                    .setPositiveButton(tr("حسنًا", "OK"), null).show();
                            return;
                        }
                        openLearningStage(index);
                    });
        }
    }

    private void openLearningStage(int index) {
        switch (index) {
            case 0: showBasicLesson("alphabet"); break;
            case 1: showVocabulary(); break;
            case 2: showSentences(); break;
            case 3: showGrammar(); break;
            default: showStories(); break;
        }
    }

    private void startConversationPractice() {
        ArrayList<ConversationTurn> turns = createConversationTurns();
        renderConversationPractice(turns, 0, 0);
    }

    private ArrayList<ConversationTurn> createConversationTurns() {
        ArrayList<ConversationTurn> turns = new ArrayList<>();
        switch (learningLanguage) {
            case "fr":
                turns.add(new ConversationTurn("☕ Paris • Café", "Que désirez-vous ?", "ماذا ترغب؟",
                        new String[]{"Je voudrais un café, s'il vous plaît.", "Où est la gare ?", "Je suis arrivé hier."}, 0, "Très bien ! Le serveur prépare votre café."));
                turns.add(new ConversationTurn("🏨 Lyon • Hôtel", "Avez-vous une réservation ?", "هل لديك حجز؟",
                        new String[]{"Oui, au nom de Karim.", "Il fait beau aujourd'hui.", "Je prends le métro."}, 0, "Parfait ! Voici votre clé."));
                turns.add(new ConversationTurn("🚉 Marseille • Gare", "Où allez-vous ?", "إلى أين تذهب؟",
                        new String[]{"Je voudrais un billet pour Nice.", "Je voudrais une table.", "Je cherche ma chambre."}, 0, "Très bien ! Le train part à dix heures."));
                turns.add(new ConversationTurn("🛍️ Nice • Magasin", "Quelle taille faites-vous ?", "ما مقاسك؟",
                        new String[]{"Je fais du M.", "Je viens de Londres.", "Il est huit heures."}, 0, "Très bien ! Voici cette taille."));
                break;
            case "de":
                turns.add(new ConversationTurn("☕ Berlin • Café", "Was möchten Sie trinken?", "ماذا تريد أن تشرب؟",
                        new String[]{"Ich möchte einen Kaffee, bitte.", "Wo ist der Bahnhof?", "Ich bin gestern angekommen."}, 0, "Sehr gut! Ihr Kaffee kommt sofort."));
                turns.add(new ConversationTurn("🏨 München • Hotel", "Haben Sie eine Reservierung?", "هل لديك حجز؟",
                        new String[]{"Ja, auf den Namen Karim.", "Das Wetter ist heute schön.", "Ich nehme die U-Bahn."}, 0, "Ausgezeichnet! Hier ist Ihr Schlüssel."));
                turns.add(new ConversationTurn("🚉 Hamburg • Bahnhof", "Wohin möchten Sie fahren?", "إلى أين تريد الذهاب؟",
                        new String[]{"Ich möchte eine Fahrkarte nach Köln.", "Ich hätte gern einen Tisch.", "Ich suche mein Zimmer."}, 0, "Richtig! Der Zug fährt um zehn Uhr."));
                turns.add(new ConversationTurn("🛍️ Köln • Geschäft", "Welche Größe brauchen Sie?", "ما المقاس الذي تحتاجه؟",
                        new String[]{"Ich brauche Größe M.", "Ich komme aus London.", "Es ist acht Uhr."}, 0, "Sehr gut! Hier ist Größe M."));
                break;
            case "it":
                turns.add(new ConversationTurn("☕ Roma • Caffè", "Che cosa desidera?", "ماذا ترغب؟",
                        new String[]{"Vorrei un caffè, per favore.", "Dov'è la stazione?", "Sono arrivato ieri."}, 0, "Perfetto! Il suo caffè arriva subito."));
                turns.add(new ConversationTurn("🏨 Firenze • Hotel", "Ha una prenotazione?", "هل لديك حجز؟",
                        new String[]{"Sì, a nome di Karim.", "Oggi fa bel tempo.", "Prendo la metropolitana."}, 0, "Benissimo! Ecco la sua chiave."));
                turns.add(new ConversationTurn("🚉 Venezia • Stazione", "Dove vuole andare?", "إلى أين تريد الذهاب؟",
                        new String[]{"Vorrei un biglietto per Milano.", "Vorrei un tavolo.", "Cerco la mia camera."}, 0, "Esatto! Il treno parte alle dieci."));
                turns.add(new ConversationTurn("🛍️ Milano • Negozio", "Che taglia porta?", "ما مقاسك؟",
                        new String[]{"Porto la taglia M.", "Vengo da Londra.", "Sono le otto."}, 0, "Ottimo! Ecco la taglia M."));
                break;
            default:
                turns.add(new ConversationTurn("☕ London • Café", "What would you like?", "ماذا ترغب؟",
                        new String[]{"I'd like a coffee, please.", "Where is the station?", "I arrived yesterday."}, 0, "Great! Your coffee will be ready soon."));
                turns.add(new ConversationTurn("🏨 Oxford • Hotel", "Do you have a reservation?", "هل لديك حجز؟",
                        new String[]{"Yes, under the name Karim.", "The weather is nice today.", "I take the underground."}, 0, "Perfect! Here is your room key."));
                turns.add(new ConversationTurn("🚉 Manchester • Station", "Where would you like to go?", "إلى أين تريد الذهاب؟",
                        new String[]{"I'd like a ticket to London, please.", "I'd like a table.", "I'm looking for my room."}, 0, "Correct! The train leaves at ten."));
                turns.add(new ConversationTurn("🛍️ Edinburgh • Shop", "What size do you need?", "ما المقاس الذي تحتاجه؟",
                        new String[]{"I need a medium, please.", "I come from London.", "It is eight o'clock."}, 0, "Well done! Here is a medium."));
                break;
        }
        return turns;
    }

    private void renderConversationPractice(ArrayList<ConversationTurn> turns, int index, int score) {
        if (index >= turns.size()) {
            int total = preferences.getInt("conversation_sessions_" + learningLanguage, 0) + 1;
            int correctTotal = preferences.getInt("conversation_correct_" + learningLanguage, 0) + score;
            preferences.edit().putInt("conversation_sessions_" + learningLanguage, total)
                    .putInt("conversation_correct_" + learningLanguage, correctTotal)
                    .putInt("coins_" + learningLanguage, preferences.getInt("coins_" + learningLanguage, 0) + score * 2).apply();
            if (database != null) database.incrementDailyActivity(learnerId, learningLanguage,
                    LocalDate.now().toString(), "conversation", score * 2);
            persistCurrentProgressToDatabase();
            updateStreak(learningLanguage);
            beginPage(tr("انتهت المحادثة", "Conversation complete"), this::showLearningHub);
            addText("💬", 42, GOLD, true, Gravity.CENTER);
            addText(tr("أحسنت!", "Well done!"), 22, NAVY, true, Gravity.CENTER);
            addText(tr("إجاباتك الصحيحة: ", "Correct replies: ") + score + " / " + turns.size(), 17, SUCCESS, true, Gravity.CENTER);
            addButton(tr("محادثة جديدة", "Try another conversation"), PRIMARY, this::startConversationPractice);
            addButton(tr("العودة للتعلم", "Back to learning"), BLUE, this::showLearningHub);
            return;
        }
        ConversationTurn turn = turns.get(index);
        beginPage(tr("تحدث مع لِساني", "Talk with Lisani"), () -> showLearningHub());
        addText(tr("موقف ", "Situation ") + (index + 1) + " / " + turns.size(), 12, PRIMARY, true, Gravity.START);
        addCard("🌆", turn.place, tr("اختر الرد الطبيعي المناسب.", "Choose the most natural reply."), nullAction());
        addCard("💬", turn.prompt, turn.meaning, () -> speak(turn.prompt));
        for (int i = 0; i < turn.options.length; i++) {
            final int choice = i;
            addButton(turn.options[i], BLUE, () -> {
                boolean correct = choice == turn.correctIndex;
                playFeedback(correct);
                beginPage(tr("تقييم ردك", "Your reply"), null);
                addText(correct ? tr("إجابة ممتازة ✓", "Excellent reply ✓") : tr("جرّب تتذكر الصيغة الصحيحة", "Review the correct expression"),
                        19, correct ? SUCCESS : RED, true, Gravity.CENTER);
                addCard("✅", turn.options[turn.correctIndex], turn.meaning, () -> speak(turn.options[turn.correctIndex]));
                addText(turn.response, 14, MUTED, false, Gravity.CENTER);
                addButton(index == turns.size() - 1 ? tr("عرض النتيجة", "Show result") : tr("الموقف التالي", "Next situation"), PRIMARY,
                        () -> renderConversationPractice(turns, index + 1, score + (correct ? 1 : 0)));
            });
        }
    }

    private void showPronunciationChallenge() {
        activeTab = "learn";
        try {
            ArrayList<TermEntry> entries = collectLearningEntries(true);
            if (entries.isEmpty()) throw new IllegalStateException("No learning content available");
            Collections.shuffle(entries);
            TermEntry target = entries.get(0);
            pendingPronunciationText = target.term;
            pendingPronunciationMeaning = target.meaning;
            renderPronunciationChallenge();
        } catch (Exception error) {
            showError(tr("تعذر تجهيز تحدي النطق", "Could not prepare pronunciation challenge"), error);
        }
    }

    private void renderPronunciationChallenge() {
        beginPage(tr("تحدي النطق", "Pronunciation challenge"), this::showLearningHub);
        addText(tr("استمع أولًا، ثم انطق العبارة بوضوح.", "Listen first, then say the phrase clearly."), 13, MUTED, false, Gravity.START);
        addCard("🔊", pendingPronunciationText, pendingPronunciationMeaning, () -> speak(pendingPronunciationText));
        addButton(tr("استمع إلى النطق", "Listen to pronunciation"), BLUE, () -> speak(pendingPronunciationText));
        addButton(tr("🎙️ ابدأ التسجيل", "🎙️ Start speaking"), PRIMARY, this::launchSpeechRecognition);
        int attempts = preferences.getInt("pronunciation_attempts_" + learningLanguage, 0);
        int best = preferences.getInt("pronunciation_best_" + learningLanguage, 0);
        addCard("🏅", tr("أفضل تطابق", "Best match"), best + "% • " + attempts + tr(" محاولة سابقة", " previous attempts"), nullAction());
        addText(tr("يعتمد التقييم على خدمة التعرف على الكلام المتاحة في جهازك، وهو تقدير تقريبي للتطابق وليس تقييمًا صوتيًا متخصصًا.",
                "Scoring depends on the speech recognition service on your device. It is an approximate text match, not specialist phonetic assessment."), 11, MUTED, false, Gravity.START);
        addButton(tr("عبارة أخرى", "Another phrase"), GOLD, this::showPronunciationChallenge);
    }

    private void launchSpeechRecognition() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeForLearningLanguage().toLanguageTag());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, tr("انطق العبارة بوضوح", "Say the phrase clearly"));
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        try {
            startActivityForResult(intent, REQUEST_SPEECH_RECOGNITION);
        } catch (ActivityNotFoundException error) {
            new AlertDialog.Builder(this)
                    .setTitle(tr("التعرف الصوتي غير متاح", "Speech recognition unavailable"))
                    .setMessage(tr("ثبّت أو فعّل خدمة التعرف على الكلام في جهازك، ثم جرّب مرة أخرى.",
                            "Install or enable a speech recognition service on your device, then try again."))
                    .setPositiveButton(tr("حسنًا", "OK"), null).show();
        }
    }

    private String normalizeSpeechText(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(localeForLearningLanguage())
                .replaceAll("[^\\p{L}\\p{N} ]", " ")
                .trim().replaceAll("\\s+", " ");
        return normalized;
    }

    private int speechSimilarity(String expected, String spoken) {
        String a = normalizeSpeechText(expected);
        String b = normalizeSpeechText(spoken);
        if (a.isEmpty() || b.isEmpty()) return 0;
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        int max = Math.max(a.length(), b.length());
        return max == 0 ? 0 : Math.max(0, Math.round(100f * (max - previous[b.length()]) / max));
    }

    private void renderPronunciationResult(String recognized) {
        int similarity = speechSimilarity(pendingPronunciationText, recognized);
        int attempts = preferences.getInt("pronunciation_attempts_" + learningLanguage, 0) + 1;
        int best = Math.max(preferences.getInt("pronunciation_best_" + learningLanguage, 0), similarity);
        preferences.edit().putInt("pronunciation_attempts_" + learningLanguage, attempts)
                .putInt("pronunciation_best_" + learningLanguage, best).apply();
        if (similarity >= 80) preferences.edit().putInt("coins_" + learningLanguage,
                preferences.getInt("coins_" + learningLanguage, 0) + 3).apply();
        if (database != null) database.incrementDailyActivity(learnerId, learningLanguage,
                LocalDate.now().toString(), "pronunciation", similarity >= 80 ? 3 : 0);
        persistCurrentProgressToDatabase();
        playFeedback(similarity >= 80);
        beginPage(tr("نتيجة تحدي النطق", "Pronunciation result"), this::renderPronunciationChallenge);
        addText(similarity >= 80 ? "🌟" : "🎧", 42, GOLD, true, Gravity.CENTER);
        addText(similarity >= 80 ? tr("رائع! نطق قريب جدًا", "Great! Very close match")
                : tr("استمر في التدريب", "Keep practising"), 20, NAVY, true, Gravity.CENTER);
        addProgressMetric(tr("مدى التطابق التقريبي", "Approximate match"), similarity, similarity + "%");
        addCard("📖", tr("العبارة المطلوبة", "Target phrase"), pendingPronunciationText, () -> speak(pendingPronunciationText));
        addCard("🎙️", tr("ما التقطه الجهاز", "What the device heard"), recognized, nullAction());
        addText(pendingPronunciationMeaning, 13, MUTED, false, Gravity.CENTER);
        addButton(tr("حاول مرة أخرى", "Try again"), PRIMARY, this::launchSpeechRecognition);
        addButton(tr("عبارة جديدة", "New phrase"), BLUE, this::showPronunciationChallenge);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SPEECH_RECOGNITION) return;
        if (resultCode == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty() && matches.get(0) != null) {
                renderPronunciationResult(matches.get(0));
                return;
            }
        }
        Toast.makeText(this, tr("لم يتم التعرف على الكلام. حاول مرة أخرى.", "Speech was not recognized. Please try again."), Toast.LENGTH_SHORT).show();
    }

    private void showWorldJourney() {
        activeTab = "learn";
        ArrayList<JourneyStop> stops = createJourneyStops();
        int unlocked = Math.max(0, Math.min(stops.size(), preferences.getInt("journey_stage_" + learningLanguage, 0)));
        beginPage(tr("رحلة حول العالم", "World journey"), this::showLearningHub);
        addText(tr("تعلّم اللغة في مواقف واقعية. افتح المحطة التالية بإجابة صحيحة.",
                "Learn the language in real situations. Unlock the next stop with a correct answer."), 13, MUTED, false, Gravity.START);
        addProgressMetric(tr("تقدم الرحلة", "Journey progress"), unlocked * 20, unlocked + " / " + stops.size() + tr(" محطات", " stops"));
        for (int i = 0; i < stops.size(); i++) {
            final int index = i;
            JourneyStop stop = stops.get(i);
            boolean open = i <= unlocked;
            addCard(open ? "📍" : "🔒", stop.city + " • " + stop.country,
                    stop.place + (open ? tr(" — متاحة", " — available") : tr(" — مقفلة", " — locked")),
                    open ? () -> openJourneyStop(index) : nullAction());
        }
        if (unlocked >= stops.size()) addText(tr("مبروك! أكملت الرحلة لهذه اللغة.", "Congratulations! You completed this language journey."), 16, SUCCESS, true, Gravity.CENTER);
    }

    private ArrayList<JourneyStop> createJourneyStops() {
        ArrayList<JourneyStop> stops = new ArrayList<>();
        switch (learningLanguage) {
            case "fr":
                stops.add(new JourneyStop("Paris", "France", "☕ Café", "Vous désirez autre chose ?", "هل ترغب في شيء آخر؟", new String[]{"Non merci, c'est tout.", "Je suis la gare.", "Hier à huit heures."}, 0, "Non merci, c'est tout = لا شكرًا، هذا كل شيء."));
                stops.add(new JourneyStop("Lyon", "France", "🏨 Hôtel", "Où est ma chambre ?", "أين غرفتي؟", new String[]{"Au deuxième étage.", "Je voudrais un billet.", "Il fait froid."}, 0, "Au deuxième étage = في الطابق الثاني."));
                stops.add(new JourneyStop("Nice", "France", "🚉 Gare", "À quelle heure part le train ?", "في أي ساعة يغادر القطار؟", new String[]{"À dix heures.", "Je prends un café.", "Je m'appelle Sara."}, 0, "À dix heures = في الساعة العاشرة."));
                stops.add(new JourneyStop("Marseille", "France", "🛍️ Magasin", "Combien ça coûte ?", "كم ثمن هذا؟", new String[]{"Ça coûte vingt euros.", "Je suis fatigué.", "Où est l'hôtel ?"}, 0, "Ça coûte vingt euros = ثمنه عشرون يورو."));
                stops.add(new JourneyStop("Bordeaux", "France", "🧭 Dans la rue", "Comment aller au musée ?", "كيف أصل إلى المتحف؟", new String[]{"Allez tout droit puis tournez à gauche.", "Je voudrais une chambre.", "Il est délicieux."}, 0, "Allez tout droit puis tournez à gauche = امشِ مباشرة ثم انعطف يسارًا."));
                break;
            case "de":
                stops.add(new JourneyStop("Berlin", "Deutschland", "☕ Café", "Möchten Sie noch etwas?", "هل تريد شيئًا آخر؟", new String[]{"Nein danke, das ist alles.", "Ich bin der Bahnhof.", "Gestern um acht."}, 0, "Nein danke, das ist alles = لا شكرًا، هذا كل شيء."));
                stops.add(new JourneyStop("München", "Deutschland", "🏨 Hotel", "Wo ist mein Zimmer?", "أين غرفتي؟", new String[]{"Im zweiten Stock.", "Ich möchte eine Fahrkarte.", "Heute ist es kalt."}, 0, "Im zweiten Stock = في الطابق الثاني."));
                stops.add(new JourneyStop("Hamburg", "Deutschland", "🚉 Bahnhof", "Wann fährt der Zug ab?", "متى يغادر القطار؟", new String[]{"Um zehn Uhr.", "Ich trinke Kaffee.", "Ich heiße Sara."}, 0, "Um zehn Uhr = في الساعة العاشرة."));
                stops.add(new JourneyStop("Köln", "Deutschland", "🛍️ Geschäft", "Wie viel kostet das?", "كم ثمن هذا؟", new String[]{"Das kostet zwanzig Euro.", "Ich bin müde.", "Wo ist das Hotel?"}, 0, "Das kostet zwanzig Euro = ثمنه عشرون يورو."));
                stops.add(new JourneyStop("Frankfurt", "Deutschland", "🧭 Auf der Straße", "Wie komme ich zum Museum?", "كيف أصل إلى المتحف؟", new String[]{"Gehen Sie geradeaus und dann links.", "Ich möchte ein Zimmer.", "Es ist lecker."}, 0, "Gehen Sie geradeaus und dann links = امشِ مباشرة ثم يسارًا."));
                break;
            case "it":
                stops.add(new JourneyStop("Roma", "Italia", "☕ Bar", "Desidera qualcos'altro?", "هل ترغب في شيء آخر؟", new String[]{"No grazie, è tutto.", "Sono la stazione.", "Ieri alle otto."}, 0, "No grazie, è tutto = لا شكرًا، هذا كل شيء."));
                stops.add(new JourneyStop("Firenze", "Italia", "🏨 Albergo", "Dov'è la mia camera?", "أين غرفتي؟", new String[]{"Al secondo piano.", "Vorrei un biglietto.", "Fa freddo oggi."}, 0, "Al secondo piano = في الطابق الثاني."));
                stops.add(new JourneyStop("Venezia", "Italia", "🚉 Stazione", "A che ora parte il treno?", "في أي ساعة يغادر القطار؟", new String[]{"Alle dieci.", "Prendo un caffè.", "Mi chiamo Sara."}, 0, "Alle dieci = في الساعة العاشرة."));
                stops.add(new JourneyStop("Milano", "Italia", "🛍️ Negozio", "Quanto costa?", "كم ثمن هذا؟", new String[]{"Costa venti euro.", "Sono stanco.", "Dov'è l'albergo?"}, 0, "Costa venti euro = ثمنه عشرون يورو."));
                stops.add(new JourneyStop("Napoli", "Italia", "🧭 Per strada", "Come arrivo al museo?", "كيف أصل إلى المتحف؟", new String[]{"Vada sempre dritto e poi a sinistra.", "Vorrei una camera.", "È delizioso."}, 0, "Vada sempre dritto e poi a sinistra = امشِ مباشرة ثم يسارًا."));
                break;
            default:
                stops.add(new JourneyStop("London", "United Kingdom", "☕ Café", "Would you like anything else?", "هل ترغب في شيء آخر؟", new String[]{"No, thank you. That's all.", "I am the station.", "Yesterday at eight."}, 0, "No, thank you. That's all = لا شكرًا، هذا كل شيء."));
                stops.add(new JourneyStop("Oxford", "United Kingdom", "🏨 Hotel", "Where is my room?", "أين غرفتي؟", new String[]{"On the second floor.", "I'd like a train ticket.", "It is cold today."}, 0, "On the second floor = في الطابق الثاني."));
                stops.add(new JourneyStop("Manchester", "United Kingdom", "🚉 Station", "What time does the train leave?", "في أي ساعة يغادر القطار؟", new String[]{"At ten o'clock.", "I am having coffee.", "My name is Sara."}, 0, "At ten o'clock = في الساعة العاشرة."));
                stops.add(new JourneyStop("Edinburgh", "United Kingdom", "🛍️ Shop", "How much is this?", "كم ثمن هذا؟", new String[]{"It is twenty pounds.", "I am tired.", "Where is the hotel?"}, 0, "It is twenty pounds = ثمنه عشرون جنيهًا."));
                stops.add(new JourneyStop("Cambridge", "United Kingdom", "🧭 On the street", "How do I get to the museum?", "كيف أصل إلى المتحف؟", new String[]{"Go straight and then turn left.", "I would like a room.", "It is delicious."}, 0, "Go straight and then turn left = امشِ مباشرة ثم انعطف يسارًا."));
                break;
        }
        return stops;
    }

    private void openJourneyStop(int index) {
        ArrayList<JourneyStop> stops = createJourneyStops();
        if (index < 0 || index >= stops.size()) return;
        int unlocked = preferences.getInt("journey_stage_" + learningLanguage, 0);
        if (index > unlocked) return;
        JourneyStop stop = stops.get(index);
        beginPage(stop.city + " • " + stop.place, this::showWorldJourney);
        addText(tr("المحطة ", "Stop ") + (index + 1) + " / " + stops.size(), 12, PRIMARY, true, Gravity.START);
        addCard("🌍", stop.prompt, stop.meaning, () -> speak(stop.prompt));
        addText(tr("اختر الرد أو العبارة المناسبة للموقف:", "Choose the suitable reply for this situation:"), 14, NAVY, true, Gravity.START);
        for (int i = 0; i < stop.options.length; i++) {
            final int choice = i;
            addButton(stop.options[i], BLUE, () -> {
                boolean correct = choice == stop.correctIndex;
                playFeedback(correct);
                beginPage(tr("نتيجة المحطة", "Stop result"), null);
                addText(correct ? tr("أحسنت! فتحت طريقك للمحطة التالية.", "Well done! You unlocked the next stop.")
                        : tr("ليست الإجابة المناسبة. جرّب مرة أخرى.", "That is not the best reply. Try again."),
                        18, correct ? SUCCESS : RED, true, Gravity.CENTER);
                addCard("✅", stop.options[stop.correctIndex], stop.explanation, () -> speak(stop.options[stop.correctIndex]));
                if (correct) {
                    if (index == unlocked) {
                        int newUnlocked = Math.max(unlocked, index + 1);
                        preferences.edit().putInt("journey_stage_" + learningLanguage, newUnlocked)
                                .putInt("coins_" + learningLanguage, preferences.getInt("coins_" + learningLanguage, 0) + 5).apply();
                        updateStreak(learningLanguage);
                        persistCurrentProgressToDatabase();
                    }
                    addButton(index == stops.size() - 1 ? tr("إنهاء الرحلة", "Finish journey") : tr("العودة إلى الرحلة", "Back to journey"), PRIMARY, this::showWorldJourney);
                } else {
                    addButton(tr("حاول مرة أخرى", "Try again"), PRIMARY, () -> openJourneyStop(index));
                }
            });
        }
    }

    private void showSettings() {
        activeTab = "settings";
        beginPage(tr("الإعدادات", "Settings"), this::showHome);
        addText("واجهة التطبيق باللغة العربية فقط.", 13, MUTED, false, Gravity.START);
        addText(tr("لغة التعلم الحالية: ", "Current learning language: ") + languageName(), 16, NAVY, true, Gravity.START);
        addButton(tr("تغيير لغة التعلم", "Change learning language"), BLUE, this::showLearningLanguage);
        addText(tr("أصوات الإجابة", "Answer sounds"), 17, NAVY, true, Gravity.START);
        addButton(tr("تجربة صوت الإجابة الصحيحة", "Preview correct-answer sound"), PRIMARY, () -> playFeedback(true));
        addButton(tr("تجربة صوت الإجابة الخاطئة", "Preview incorrect-answer sound"), RED, () -> playFeedback(false));
        addText(tr("صوت النطق", "Speech voice"), 17, NAVY, true, Gravity.START);
        addButton(tr("تلقائي", "Automatic"), "default".equals(voiceGender) ? PRIMARY : BLUE, () -> setVoiceGender("default"));
        addButton(tr("صوت ذكوري (إن توفر)", "Male voice (if available)"), "male".equals(voiceGender) ? PRIMARY : BLUE, () -> setVoiceGender("male"));
        addButton(tr("صوت أنثوي (إن توفر)", "Female voice (if available)"), "female".equals(voiceGender) ? PRIMARY : BLUE, () -> setVoiceGender("female"));
        addButton(tr("تجربة النطق", "Test speech"), GOLD, () -> speakPreview());
        addText(tr("اختيار الصوت يعتمد على الأصوات المثبتة في جهازك وقد لا يتوفر لكل لغة.", "Voice selection depends on voices installed on your device and may not be available for every language."), 12, MUTED, false, Gravity.START);
        addSectionTitle(tr("البيانات والتخزين", "Data and storage"),
                tr("يُحفظ تقدمك محليًا على هذا الجهاز باستخدام SQLite.", "Your learning progress is stored locally on this device using SQLite."));
        addCard("🗄️", tr("قاعدة بيانات لِساني", "Lisani database"),
                tr("عرض عدد السجلات وحالة التخزين المحلي.", "View record counts and local storage status."), this::showDatabaseDashboard);
    }

    private void showDatabaseDashboard() {
        beginPage(tr("قاعدة بيانات لِساني", "Lisani database"), this::showSettings);
        addText(tr("قاعدة البيانات المحلية تحفظ بيانات التعلم على جهازك ولا ترفعها إلى خادم خارجي.",
                "The local database stores learning data on your device and does not upload it to an external server."),
                13, MUTED, false, Gravity.START);
        if (database == null) {
            addText(tr("قاعدة البيانات غير مهيأة.", "The database is not initialized."), 15, RED, true, Gravity.CENTER);
            return;
        }
        addStatTileStandalone("👤", String.valueOf(database.countRows("profiles")), tr("ملفات المتعلمين", "Learner profiles"));
        addStatTileStandalone("🌐", String.valueOf(database.countRows("language_progress")), tr("سجلات تقدم اللغات", "Language progress records"));
        addStatTileStandalone("📝", String.valueOf(database.countRows("quiz_attempts")), tr("محاولات الاختبارات", "Quiz attempts"));
        addStatTileStandalone("⚠️", String.valueOf(database.countRows("mistakes")), tr("سجلات الأخطاء", "Mistake records"));
        addStatTileStandalone("🔁", String.valueOf(database.countRows("review_items")), tr("عناصر المراجعة", "Review items"));
        addStatTileStandalone("📅", String.valueOf(database.countRows("daily_activity")), tr("أيام النشاط", "Activity days"));
        long sizeKb = database.getDatabaseSizeBytes(this) / 1024L;
        addCard("💾", tr("حجم قاعدة البيانات", "Database size"), sizeKb + " KB • v" + database.getSchemaVersion(), nullAction());
        addCard("🔐", tr("نوع الملف الحالي", "Current profile role"),
                tr("متعلم — التخزين محلي على هذا الجهاز", "Learner — local storage on this device"), nullAction());
        addText(tr("ملاحظة: جدول الأدوار يدعم المتعلم والمدير، لكن تسجيل دخول المدير وإدارة حسابات متعددة عبر الإنترنت غير مفعّلين في هذه النسخة.",
                "Note: the roles table defines learner and administrator roles, but administrator sign-in and online multi-user management are not enabled in this version."),
                11, MUTED, false, Gravity.START);
    }

    private void addStatTileStandalone(String icon, String value, String label) {
        addCard(icon, value, label, nullAction());
    }

    private void setVoiceGender(String gender) {
        voiceGender = gender;
        preferences.edit().putString("voice_gender", gender).apply();
        showSettings();
    }

    private void initSpeech() {
        textToSpeech = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) applyVoicePreferences();
        });
    }

    private Locale localeForLearningLanguage() {
        switch (learningLanguage) {
            case "fr": return Locale.FRENCH;
            case "de": return Locale.GERMAN;
            case "it": return Locale.ITALIAN;
            default: return Locale.UK;
        }
    }

    private void applyVoicePreferences() {
        if (!ttsReady || textToSpeech == null) return;
        Locale locale = localeForLearningLanguage();
        try {
            if ("default".equals(voiceGender)) {
                textToSpeech.setLanguage(locale);
                return;
            }
            Set<Voice> voices = textToSpeech.getVoices();
            if (voices != null) {
                for (Voice voice : voices) {
                    if (voice.getLocale() == null || !voice.getLocale().getLanguage().equals(locale.getLanguage())) continue;
                    String description = (voice.getName() + " " + voice.getFeatures()).toLowerCase(Locale.ROOT);
                    boolean female = description.contains("female") || description.contains("woman") || description.contains("fem_");
                    boolean male = !female && (description.contains("male") || description.contains("masc"));
                    if (("female".equals(voiceGender) && female) || ("male".equals(voiceGender) && male)) {
                        textToSpeech.setVoice(voice);
                        return;
                    }
                }
            }
            textToSpeech.setLanguage(locale);
        } catch (RuntimeException ignored) {
            textToSpeech.setLanguage(locale);
        }
    }

    private void speak(String text) {
        if (text == null || text.trim().isEmpty()) return;
        if (!ttsReady || textToSpeech == null) {
            Toast.makeText(this, tr("محرك النطق غير جاهز بعد.", "Speech engine is not ready yet."), Toast.LENGTH_SHORT).show();
            return;
        }
        applyVoicePreferences();
        textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ej_" + System.currentTimeMillis());
    }

    private void speakPreview() {
        String preview;
        switch (learningLanguage) {
            case "fr": preview = "Bonjour, bienvenue dans Lisani."; break;
            case "de": preview = "Hallo und willkommen bei Lisani."; break;
            case "it": preview = "Ciao, benvenuto in Lisani."; break;
            default: preview = "Hello, welcome to Lisani."; break;
        }
        speak(preview);
    }

    private void showError(String title, Exception error) {
        String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(tr("حسنًا", "OK"), null)
                .show();
    }

    @Override
    public void onBackPressed() {
        if (backAction != null) backAction.run();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (soundPool != null) {
            try { soundPool.release(); } catch (RuntimeException ignored) { }
            soundPool = null;
        }
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
        }
        if (database != null) {
            try { database.close(); } catch (RuntimeException ignored) { }
            database = null;
        }
        super.onDestroy();
    }
}
