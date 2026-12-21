#!/usr/bin/env python3
"""Validate English Journey JSON content counts and basic structure."""
import collections, json, pathlib, re, sys
ROOT = pathlib.Path(__file__).resolve().parents[1] / "app/src/main/assets/content"
LANGUAGES = {"en": "english", "fr": "french", "de": "german", "it": "italian"}
def norm(value):
    return re.sub(r"\s+", " ", value.strip().casefold())
errors = []
word_total = sentence_total = 0
for code, folder in LANGUAGES.items():
    base = ROOT / folder
    words, sentences, sentence_ids = [], [], []
    word_category_ids = set()
    for path in sorted(base.glob("words*.json")):
        try: data = json.loads(path.read_text(encoding="utf-8-sig"))
        except Exception as exc:
            errors.append(f"{path.relative_to(ROOT)}: invalid JSON: {exc}"); continue
        if data.get("language") != code: errors.append(f"{path.name}: language mismatch")
        for category in data.get("categories", []):
            if not category.get("id") or not category.get("title"):
                errors.append(f"{path.name}: category missing id/title")
            if category.get("id") in word_category_ids:
                errors.append(f"{folder}: duplicate word category id {category.get('id')}")
            word_category_ids.add(category.get("id"))
            for item in category.get("words", []):
                if not item.get("word", "").strip() or not item.get("meaning", "").strip():
                    errors.append(f"{path.name}: empty word or meaning")
                words.append(item)
    path = base / "sentences.json"
    try: data = json.loads(path.read_text(encoding="utf-8-sig"))
    except Exception as exc:
        errors.append(f"{path.relative_to(ROOT)}: invalid JSON: {exc}"); data = {}
    if data.get("language") != code: errors.append(f"{path.name}: language mismatch")
    category_ids = set()
    for category in data.get("categories", []):
        if not category.get("id") or not category.get("title"):
            errors.append(f"{path.name}: category missing id/title")
        if category.get("id") in category_ids: errors.append(f"{path.name}: duplicate category id")
        category_ids.add(category.get("id"))
        for item in category.get("sentences", []):
            if not item.get("sentence", "").strip() or not item.get("meaning", "").strip():
                errors.append(f"{path.name}: empty sentence or meaning")
            if "id" not in item: errors.append(f"{path.name}: sentence missing id")
            sentence_ids.append(item.get("id"))
            sentences.append(item)
    word_keys = [norm(x["word"]) for x in words if x.get("word")]
    if len(word_keys) != len(set(word_keys)): errors.append(f"{folder}: duplicate vocabulary terms")
    sentence_keys = [(norm(x["sentence"]), norm(x["meaning"])) for x in sentences if x.get("sentence")]
    if len(sentence_keys) != len(set(sentence_keys)): errors.append(f"{folder}: duplicate sentence/meaning pairs")
    if len(sentence_ids) != len(set(sentence_ids)): errors.append(f"{folder}: duplicate sentence IDs")
    grammar_path = base / "grammar.json"
    try:
        grammar = json.loads(grammar_path.read_text(encoding="utf-8-sig"))
        if grammar.get("language") != code: errors.append(f"{grammar_path.name}: language mismatch")
        lessons = grammar.get("lessons", [])
        if len(lessons) < 8: errors.append(f"{grammar_path.name}: expected at least 8 grammar lessons")
        grammar_ids = set()
        for lesson in lessons:
            if not lesson.get("id") or not lesson.get("title") or not lesson.get("rule"):
                errors.append(f"{grammar_path.name}: incomplete grammar lesson")
            if lesson.get("id") in grammar_ids: errors.append(f"{grammar_path.name}: duplicate grammar id")
            grammar_ids.add(lesson.get("id"))
            if not lesson.get("answer") or lesson.get("answer") not in lesson.get("options", []):
                errors.append(f"{grammar_path.name}: grammar answer missing from options")
            if not lesson.get("question") or not lesson.get("question_en"):
                errors.append(f"{grammar_path.name}: missing bilingual quiz question")
    except Exception as exc:
        errors.append(f"{grammar_path.relative_to(ROOT)}: invalid grammar JSON: {exc}")
        lessons = []
    word_total += len(words); sentence_total += len(sentences)
    print(f"{folder}: {len(words)} words, {len(sentences)} sentences, {len(category_ids)} sentence groups, {len(lessons)} grammar lessons")

catalog = json.loads((ROOT / "content_catalog.json").read_text(encoding="utf-8"))
actual_total = word_total + sentence_total
if actual_total != 5000: errors.append(f"Expected 5,000 records, found {actual_total}")
if catalog.get("total_learning_records") != actual_total: errors.append("Catalog total does not match actual files")
if catalog.get("total_words") != word_total: errors.append("Catalog word count does not match actual files")
if catalog.get("total_sentences") != sentence_total: errors.append("Catalog sentence count does not match actual files")
if errors:
    print("\nVALIDATION FAILED")
    for error in errors: print(" -", error)
    sys.exit(1)
print(f"\nVALIDATION PASSED: {word_total} words + {sentence_total} sentences = {actual_total} records")
