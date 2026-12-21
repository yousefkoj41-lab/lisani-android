#!/usr/bin/env python3
"""Validate Lisani 2.11 JSON, story content, XML, and version metadata."""
import json
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets/content"
LANGUAGES = {"en": "english", "fr": "french", "de": "german", "it": "italian"}
errors = []
json_count = 0
xml_count = 0
story_count = 0
scene_count = 0

for path in ASSETS.rglob("*.json"):
    try:
        json.loads(path.read_text(encoding="utf-8-sig"))
        json_count += 1
    except Exception as exc:
        errors.append(f"Invalid JSON {path.relative_to(ROOT)}: {exc}")

for code, folder in LANGUAGES.items():
    path = ASSETS / folder / "stories.json"
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        if data.get("language") != code:
            errors.append(f"{path}: language mismatch")
        stories = data.get("stories", [])
        if len(stories) != 2:
            errors.append(f"{path}: expected 2 stories, found {len(stories)}")
        for story in stories:
            if not story.get("id") or not story.get("title") or not story.get("summary"):
                errors.append(f"{path}: story missing id/title/summary")
            scenes = story.get("scenes", [])
            if len(scenes) != 3:
                errors.append(f"{path}: story {story.get('id')} expected 3 scenes, found {len(scenes)}")
            for index, scene in enumerate(scenes):
                required = ["text", "translation", "translation_en", "question", "question_en", "explanation", "explanation_en"]
                for key in required:
                    if not str(scene.get(key, "")).strip():
                        errors.append(f"{path}: {story.get('id')} scene {index + 1} missing {key}")
                options = scene.get("options", [])
                answer = scene.get("answer", -1)
                if len(options) < 3 or not (0 <= answer < len(options)):
                    errors.append(f"{path}: {story.get('id')} scene {index + 1} has invalid options/answer")
                if len(options) != len(set(options)):
                    errors.append(f"{path}: {story.get('id')} scene {index + 1} has duplicate options")
                scene_count += 1
        story_count += len(stories)
    except Exception as exc:
        errors.append(f"Invalid story data {path}: {exc}")

for path in (ROOT / "app/src/main").rglob("*.xml"):
    try:
        ET.parse(path)
        xml_count += 1
    except Exception as exc:
        errors.append(f"Invalid XML {path.relative_to(ROOT)}: {exc}")

build = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
if not re.search(r'versionCode\s*=\s*15\b', build):
    errors.append("app/build.gradle.kts: versionCode is not 15")
if 'versionName = "2.11"' not in build:
    errors.append("app/build.gradle.kts: versionName is not 2.11")

print(f"JSON files checked: {json_count}")
print(f"Story records: {story_count}; scenes: {scene_count}")
print(f"XML files checked: {xml_count}")
if errors:
    print("VALIDATION FAILED")
    for error in errors:
        print(" -", error)
    sys.exit(1)
print("VALIDATION PASSED")
