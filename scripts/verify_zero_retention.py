#!/usr/bin/env python3
"""Static regression guard for IRISORA's zero-retention-by-default policy.

This is intentionally conservative: new persistence, logging, analytics, or
content-storage APIs require an explicit review and an allowlist change.
It does not prove runtime behavior or control third-party provider retention.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA_ROOT = ROOT / "app" / "src" / "main" / "java"
MANIFEST = ROOT / "app" / "src" / "main" / "AndroidManifest.xml"
APP_GRADLE = ROOT / "app" / "build.gradle.kts"
SETTINGS_FILE = JAVA_ROOT / "com" / "claude" / "webtoontranslator" / "util" / "SettingsDataStore.kt"
KEY_STORE_FILE = JAVA_ROOT / "com" / "claude" / "webtoontranslator" / "util" / "SecureApiKeyStore.kt"

ALLOWED_SETTINGS_KEYS = {
    "overlay_opacity",
    "overlay_font_scale",
    "overlay_font_family",
    "overlay_font_style",
    "overlay_background_style",
    "app_theme_mode",
    "always_on_top",
    "auto_hide_seconds",
    "models_downloaded",
    "translation_mode",
    "performance_mode",
    "source_language_override",
    "online_target_language",
    "online_provider",
    "gemini_api_key",
    "scan_mode",
    "area_left",
    "area_top",
    "area_right",
    "area_bottom",
    "has_saved_area",
}

FORBIDDEN_PATTERNS = [
    ("file output", re.compile(
        r"\b(?:FileOutputStream|FileWriter|RandomAccessFile|openFileOutput|openOutputStream)\b"
    )),
    ("file/cache write helper", re.compile(
        r"\b(?:writeText|writeBytes)\s*\("
    )),
    ("filesystem writes", re.compile(
        r"\bFiles\.(?:write|newOutputStream|copy)\s*\("
    )),
    ("media library write", re.compile(
        r"\b(?:MediaStore|ContentResolver\.insert)\b"
    )),
    ("database/history storage", re.compile(
        r"\b(?:RoomDatabase|SQLiteDatabase|SQLiteOpenHelper|SharedPreferences)\b"
    )),
    ("app-private content storage", re.compile(
        r"\b(?:cacheDir|filesDir|externalCacheDir|externalFilesDir)\b"
    )),
    ("content logging", re.compile(
        r"\bLog\.(?:v|d|i|w|e)\s*\(|\bTimber\.\w+\s*\(|\bprintln\s*\("
    )),
    ("analytics/crash reporting", re.compile(
        r"\b(?:Crashlytics|FirebaseAnalytics)\b"
    )),
]


def strip_comments(source: str) -> str:
    source = re.sub(r"/\*.*?\*/", "", source, flags=re.DOTALL)
    return re.sub(r"(?m)^\s*//.*$", "", source)


def fail(message: str) -> None:
    print(f"ZERO-RETENTION GUARD FAILED: {message}", file=sys.stderr)
    raise SystemExit(1)


if not JAVA_ROOT.is_dir():
    fail(f"source directory missing: {JAVA_ROOT}")

source_files = sorted(JAVA_ROOT.rglob("*.kt"))
if not source_files:
    fail("no production Kotlin source files found")

violations: list[str] = []
for path in source_files:
    code = strip_comments(path.read_text(encoding="utf-8"))
    relative = path.relative_to(ROOT)
    for label, pattern in FORBIDDEN_PATTERNS:
        for match in pattern.finditer(code):
            line = code.count("\n", 0, match.start()) + 1
            violations.append(f"{relative}:{line}: {label} ({match.group(0)})")

    if path != SETTINGS_FILE and re.search(r"\b(?:preferencesDataStore|dataStore\.edit)\b", code):
        violations.append(f"{relative}: DataStore access must remain centralized in SettingsDataStore.kt")

if violations:
    for violation in violations:
        print(violation, file=sys.stderr)
    fail(f"{len(violations)} prohibited storage/logging pattern(s) detected")

if not SETTINGS_FILE.is_file():
    fail("SettingsDataStore.kt is missing")
settings_source = SETTINGS_FILE.read_text(encoding="utf-8")
actual_keys = set(re.findall(
    r"\b(?:boolean|float|int|string)PreferencesKey\(\"([^\"]+)\"\)",
    settings_source,
))
if actual_keys != ALLOWED_SETTINGS_KEYS:
    missing = sorted(ALLOWED_SETTINGS_KEYS - actual_keys)
    unexpected = sorted(actual_keys - ALLOWED_SETTINGS_KEYS)
    fail(f"DataStore key allowlist mismatch; missing={missing}, unexpected={unexpected}")

if not KEY_STORE_FILE.is_file():
    fail("SecureApiKeyStore.kt is missing")
key_store_source = KEY_STORE_FILE.read_text(encoding="utf-8")
if "AndroidKeyStore" not in key_store_source or "AES/GCM/NoPadding" not in key_store_source:
    fail("Gemini API key storage must remain Android Keystore AES-GCM encrypted")

manifest = MANIFEST.read_text(encoding="utf-8")
if not re.search(r"<application\b[^>]*android:allowBackup=\"false\"", manifest, re.DOTALL):
    fail('AndroidManifest must keep android:allowBackup="false"')
if not re.search(r"<application\b[^>]*android:usesCleartextTraffic=\"false\"", manifest, re.DOTALL):
    fail('AndroidManifest must keep android:usesCleartextTraffic="false"')

gradle_source = APP_GRADLE.read_text(encoding="utf-8").lower()
for dependency in ("firebase-crashlytics", "firebase-analytics", "room-runtime", "sqlite"):
    if dependency in gradle_source:
        fail(f"unreviewed analytics/database dependency detected: {dependency}")

print(
    "Zero-retention source guard passed: "
    f"{len(source_files)} Kotlin files scanned, "
    f"{len(actual_keys)} reviewed settings keys, "
    "no prohibited page-content persistence or logging APIs detected."
)
