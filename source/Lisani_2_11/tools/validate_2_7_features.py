#!/usr/bin/env python3
"""Static wiring checks for Lisani 2.7 feature wiring."""
from pathlib import Path
import re
import sys
root=Path(__file__).resolve().parents[1]
source=(root/'app/src/main/java/com/englishjourney/app/MainActivity.java').read_text(encoding='utf-8')
checks={
    'mistake log is reachable from home': 'this::showMistakeLog' in source,
    'mistake log is reachable from learning hub': source.count('this::showMistakeLog') >= 2,
    'quiz answers are saved to mistake history': 'updateMistakeLog(question, option, correct);' in source,
    'original answer options are saved': 'item.put("options", savedOptions);' in source,
    'mistake quiz reuses saved options': 'JSONArray savedOptions = item.optJSONArray("options");' in source,
    'adaptive engine is updated after quiz': 'updateAdaptiveLevelAfterQuiz(suffix);' in source,
    'adaptive plan is reachable': 'this::showAdaptiveLearning' in source,
    'level map is reachable': 'this::showLevelMap' in source,
    'level path explicitly disclaims official certification': 'not an official accredited assessment' in source,
    'placement test updates adaptive starting level': 'putInt("adaptive_level_" + learningLanguage, placement)' in source,
    'version code is 15': 'versionCode = 15' in (root/'app/build.gradle.kts').read_text(encoding='utf-8'),
    'version name is 2.11': 'versionName = "2.11"' in (root/'app/build.gradle.kts').read_text(encoding='utf-8'),
    'interface-language chooser is removed': 'showInterfaceLanguage' not in source,
    'interface language is hard-set to Arabic': 'interfaceLanguage = "ar";' in source and 'putString("interface_language", "ar")' in source,
    'English interface choice is removed from settings': 'addButton("English"' not in source and 'Use the app in English' not in source,
    'learning-language selection remains available': 'this::showLearningLanguage' in source and all(code in source for code in ['"en"', '"fr"', '"de"', '"it"']),
}
checks.update({
    'SQLite database helper is present': (root/'app/src/main/java/com/englishjourney/app/LisaniDatabaseHelper.java').exists(),
    'SQLite initialized in MainActivity': 'new LisaniDatabaseHelper(this)' in source,
    'legacy preferences are migrated into SQLite': 'syncAllSavedDataToDatabase();' in source,
    'quiz attempts are persisted in SQLite': 'database.recordQuizAttempt(' in source,
    'mistakes are mirrored into SQLite': 'database.syncMistakesFromJson(' in source,
    'review schedule is mirrored into SQLite': 'database.syncReviewItemsFromJson(' in source,
    'database dashboard is accessible in settings': 'this::showDatabaseDashboard' in source,
})
# Check that every direct this::method reference resolves to a method in MainActivity.
methods=set(re.findall(r'\b(?:private|protected|public)\s+(?:static\s+)?[\w<>?,\[\] ]+\s+(\w+)\s*\(', source))
refs=set(re.findall(r'this::(\w+)', source))
missing=sorted(refs-methods)
if missing:
    checks['all this:: references resolve'] = False
else:
    checks['all this:: references resolve'] = True
for label, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ': ' + label)
if missing:
    print('Missing method references:', ', '.join(missing))
if not all(checks.values()):
    sys.exit(1)
print(f'All {len(checks)} feature/database wiring checks passed.')
