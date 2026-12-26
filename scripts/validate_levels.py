#!/usr/bin/env python3
"""
Standalone automated validator for Vazheh Chin Persian word bank and 150-level dataset.
Used both locally and in GitHub Actions CI.
"""
from collections import Counter
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DICT_PATH = ROOT / "app" / "src" / "main" / "assets" / "persian_dict.txt"
LEVELS_PATH = ROOT / "app" / "src" / "main" / "assets" / "levels.json"

ALLOWED_LETTERS = set("ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی")
DIACRITICS_RE = re.compile(r"[\u064B-\u065F\u0670\u0640]")

# Strict blacklist: awkward/unwanted words, proper names (cities, people, historical/mythological figures, months)
BANNED_WORDS = {
    "سار", "اراب",
    # Proper names, cities, regions, historical figures, months
    "ابادان", "اردبیل", "ارومیه", "اصفهان", "البرز", "اهواز", "ایران", "تهران",
    "تبریز", "توس", "خراسان", "خلیج", "دامغان", "دماوند", "رشت", "زاگرس",
    "زنجان", "ساری", "سبزوار", "سمنان", "سیستان", "سپاهان", "شیراز", "فارس",
    "قزوین", "قم", "کاشان", "کرج", "کرمان", "کرمانشاه", "گرگان", "گیلان",
    "لرستان", "مازندران", "مشهد", "نیشابور", "هرات", "همدان", "یزد", "پارس",
    "بوشهر", "بندرعباس", "بیرجند", "اراک", "ایلام", "بابل", "بروجرد", "دزفول",
    "انزلی", "لاهجان", "لاهیجان", "خرماباد", "یاسوج", "سنندج", "مراغه",
    # People / literary / mythological proper names
    "ارام", "ارش", "اسفندیار", "افراسیاب", "انیس", "اهورامزدا", "ایرج", "بابک",
    "بهرام", "پرویز", "پروین", "تهمینه", "جمشید", "حافظ", "خسرو", "خیام",
    "دارا", "داریوش", "رستم", "رودابه", "رودکی", "زال", "زرتشت", "سعدی",
    "سلمان", "سنایی", "سهراب", "سهیل", "سیاوش", "سیما", "سینا", "شاهرخ",
    "شیرین", "عطار", "فردوس", "فردوسی", "فرهاد", "فریدون", "کاوه", "کوروش",
    "کیان", "کیخسرو", "گودرز", "مریم", "منوچهر", "مولانا", "مهرداد", "مینا",
    "ناصر", "نظامی", "هرمز", "هوشنگ", "یاسمن", "یوسف", "لیلی", "مجنون",
    "زهره", "رامین", "سپنتا", "فرخ", "اردشیر", "بهمن", "اسماعیل", "ابراهیم",
    "علی", "حسن", "حسین", "محمد", "مهدی", "رضا", "سارا", "زهرا", "فاطمه",
    "آرش", "الناز", "مهسا", "نیما", "امیر", "سعید", "حمید", "مجید", "وحید",
    "نادر", "تورج", "فرشید", "پژمان", "کامران", "ساسان", "سام", "بیژن",
    # Months & named calendar events (proper nouns)
    "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهرگان",
    "ابان", "اذر", "بهمن", "اسفند", "نوروز", "یلدا", "رمضان", "محرم",
    "شعبان", "رجب", "شوال", "صفر", "ذیقعده", "ذیحجه",
    # Foreign / overly colloquial / unwanted fragments
    "کلاس", "تست", "چت", "لایک", "لینک", "پست", "فایل", "فیلم", "تلفن",
    "رادیو", "تلویزیون", "پلیس", "دکتر", "مهندس", "سایز", "فرم", "تیپ",
    "پارک", "بانک", "هتل", "کافه", "سوپ", "پیتزا", "لیتر", "متر", "کیلو",
    "گاز", "کارت", "پلاک", "تراکم", "پالتو", "مبل", "مدل", "مدال", "موزه",
    "کمد", "لامپ", "میز", "مگس", "موش", "گربه", "خوک", "خرس", "گرگ",
    "روباه", "وزغ", "سوسک", "پشه", "کنه", "عقرب", "لجن", "گند", "چرک",
    "زشت", "تلف", "مرگ", "قبر", "کفن", "دفن", "ترس", "وحشت", "جنایت",
    "خون", "زهر", "نیش", "درد", "بلا", "غم", "دشمن", "جنگ", "شر", "فتنه",
    "ننگ", "ذلت", "عجز", "فریب", "مکر", "حیله", "غارت", "فساد", "کینه",
    "خشم", "قهر", "حرص", "طمع", "بخل", "حسد", "ظلم", "ستم", "جرم", "گناه",
    "فحش", "نفرین", "طلاق", "شکم", "چاق", "لاغری", "شل", "لنگ", "کور", "کر",
    "لال", "گنگ", "کج", "تلخ", "گس", "بوی", "مستی", "شراب", "باده", "میخانه",
    "کفش", "دکمه", "جوراب", "شلوار", "پیراهن", "جارو", "سطل", "تشت", "قابلمه",
    "ماله", "بیل", "کلنگ", "اره", "میخ", "پیچ", "آجر", "گچ", "آهک", "سیمان",
    "نفت", "قیر", "ذغال", "دود", "خاکستر", "پشم", "پرز", "تار", "گره", "کلاف",
}

# 7 progressive paths matching exact specification
PATH_SPECS = [
    (0, 1, 20, "آسان", 3, 4),
    (1, 21, 40, "متوسط", 4, 5),
    (2, 41, 60, "سخت", 5, 6),
    (3, 61, 80, "خیلی سخت", 6, 7),
    (4, 81, 100, "استاد", 6, 7),
    (5, 101, 120, "چیره‌دست", 7, 8),
    (6, 121, 150, "استاد واژه‌ها", 7, 8),
]


def normalize(text: str) -> str:
    cleaned = (
        text.replace("\u200C", "")
        .replace("\u200F", "")
        .replace("\u200E", "")
        .replace(" ", "")
        .replace("\u0643", "ک")
        .replace("\u064A", "ی")
        .replace("\u0649", "ی")
        .replace("\u0626", "ی")
        .replace("\u0623", "ا")
        .replace("\u0625", "ا")
        .replace("\u0622", "ا")
        .replace("\u0671", "ا")
        .replace("\u0629", "ه")
        .replace("\u06C0", "ه")
        .replace("\u0624", "و")
    )
    return DIACRITICS_RE.sub("", cleaned)


def can_build(word: str, letters: list[str]) -> bool:
    pool = Counter(ch for l in letters for ch in normalize(l))
    need = Counter(normalize(word))
    return all(pool[ch] >= cnt for ch, cnt in need.items())


def path_spec_for_level(level_id: int):
    for spec in PATH_SPECS:
        if spec[1] <= level_id <= spec[2]:
            return spec
    return None


def main() -> int:
    errors: list[str] = []
    warnings: list[str] = []

    if not DICT_PATH.exists():
        print(f"ERROR: Missing dictionary at {DICT_PATH}")
        return 1
    if not LEVELS_PATH.exists():
        print(f"ERROR: Missing levels at {LEVELS_PATH}")
        return 1

    raw_dict_lines = [line.strip() for line in DICT_PATH.read_text(encoding="utf-8").splitlines() if line.strip()]
    dict_set = set()
    for w in raw_dict_lines:
        if DIACRITICS_RE.search(w):
            errors.append(f"Dictionary word contains diacritic/tashdid: {w}")
        nw = normalize(w)
        if len(nw) < 2 or not all(ch in ALLOWED_LETTERS for ch in nw):
            errors.append(f"Invalid Persian format in dictionary: {w}")
        if nw in BANNED_WORDS or w in BANNED_WORDS:
            errors.append(f"Banned/proper-name word in dictionary: {w}")
        dict_set.add(nw)

    if len(dict_set) < 900:
        errors.append(f"Dictionary too small: {len(dict_set)}")

    data = json.loads(LEVELS_PATH.read_text(encoding="utf-8"))
    levels = data.get("levels", [])
    if len(levels) != 150:
        errors.append(f"Expected 150 levels, found {len(levels)}")

    seen_sigs = set()
    main_word_counts: Counter = Counter()
    path_scores: dict[int, list[float]] = {s[0]: [] for s in PATH_SPECS}
    path_target_counts: dict[int, list[int]] = {s[0]: [] for s in PATH_SPECS}

    for expected_id, lvl in enumerate(levels, start=1):
        lid = lvl.get("id")
        if lid != expected_id:
            errors.append(f"Non-sequential level id: expected {expected_id}, got {lid}")
            continue
        spec = path_spec_for_level(lid)
        if spec is None:
            errors.append(f"No path spec for level {lid}")
            continue
        z_idx, _, _, diff_label, min_t, max_t = spec
        if lvl.get("zoneIndex") != z_idx:
            errors.append(f"L{lid}: zoneIndex {lvl.get('zoneIndex')} != expected {z_idx}")
        if lvl.get("difficulty") != diff_label:
            errors.append(f"L{lid}: difficulty '{lvl.get('difficulty')}' != expected '{diff_label}'")

        letters = lvl.get("letters", [])
        if not (4 <= len(letters) <= 8):
            errors.append(f"L{lid}: letter pool size {len(letters)} out of range 4..8")
        for ch in letters:
            nch = normalize(ch)
            if len(nch) != 1 or nch not in ALLOWED_LETTERS:
                errors.append(f"L{lid}: invalid wheel letter '{ch}'")

        sig = "".join(sorted(normalize(ch) for ch in letters))
        if sig in seen_sigs:
            errors.append(f"L{lid}: duplicate letter pool signature '{sig}'")
        seen_sigs.add(sig)

        targets = lvl.get("targetWords", [])
        bonuses = lvl.get("bonusWords", [])
        if not (min_t <= len(targets) <= max_t):
            errors.append(f"L{lid} ({diff_label}): target count {len(targets)} not in [{min_t}, {max_t}]")

        t_keys = set()
        for tw in targets:
            k = normalize(tw["key"])
            d = tw["display"]
            if k != tw["key"]:
                errors.append(f"L{lid}: unnormalized target key '{tw['key']}'")
            if k in t_keys:
                errors.append(f"L{lid}: duplicate target word '{k}'")
            t_keys.add(k)
            if k in BANNED_WORDS or normalize(d) in BANNED_WORDS:
                errors.append(f"L{lid}: banned/proper-name target '{d}'")
            if k not in dict_set:
                errors.append(f"L{lid}: target '{k}' missing from dictionary")
            if not can_build(k, letters):
                errors.append(f"L{lid}: target '{k}' cannot be built from {letters}")
            if not all(ch in ALLOWED_LETTERS for ch in k):
                errors.append(f"L{lid}: target '{k}' contains invalid chars")
            main_word_counts[k] += 1

        b_keys = set()
        for bw in bonuses:
            k = normalize(bw["key"])
            d = bw["display"]
            if k in b_keys:
                errors.append(f"L{lid}: duplicate bonus word '{k}'")
            if k in t_keys:
                errors.append(f"L{lid}: word '{k}' appears in both targets and bonuses")
            b_keys.add(k)
            if k in BANNED_WORDS or normalize(d) in BANNED_WORDS:
                errors.append(f"L{lid}: banned/proper-name bonus '{d}'")
            if k not in dict_set:
                errors.append(f"L{lid}: bonus '{k}' missing from dictionary")
            if not can_build(k, letters):
                errors.append(f"L{lid}: bonus '{k}' cannot be built from {letters}")

        avg_len = sum(len(t["key"]) for t in targets) / max(1, len(targets))
        score = len(targets) * 2.0 + avg_len * 1.2 + len(letters) * 0.9
        path_scores[z_idx].append(score)
        path_target_counts[z_idx].append(len(targets))

    # Check repetition cap across all 150 levels
    max_rep_word, max_rep = main_word_counts.most_common(1)[0] if main_word_counts else ("", 0)
    if max_rep > 6:
        errors.append(f"Excessive target word repetition: '{max_rep_word}' used {max_rep} times (>6)")

    # Check progressive path difficulty & target counts
    prev_avg_score = 0.0
    for spec in PATH_SPECS:
        z_idx, s_lvl, e_lvl, diff_label, min_t, max_t = spec
        scores = path_scores[z_idx]
        tcounts = path_target_counts[z_idx]
        avg_score = sum(scores) / max(1, len(scores))
        avg_tc = sum(tcounts) / max(1, len(tcounts))
        print(
            f"Path {z_idx+1} ({s_lvl:>3}-{e_lvl:>3}, {diff_label}): "
            f"targets={min(tcounts)}..{max(tcounts)} (avg {avg_tc:.2f}), "
            f"complexity={avg_score:.2f} (first={scores[0]:.2f} -> last={scores[-1]:.2f})"
        )
        if avg_score + 0.05 < prev_avg_score:
            errors.append(f"Path {z_idx+1} ({diff_label}) complexity {avg_score:.2f} dropped below previous {prev_avg_score:.2f}")
        prev_avg_score = avg_score
        if scores[-1] + 0.1 < scores[0]:
            warnings.append(f"Path {z_idx+1} ({diff_label}): last level score {scores[-1]:.2f} < first level score {scores[0]:.2f}")

    # Summary stats
    print(f"DICT_COUNT={len(dict_set)}")
    print(f"LEVEL_COUNT={len(levels)}")
    print(f"UNIQUE_MAIN_WORDS={len(main_word_counts)}")
    print(f"MAX_REPEAT={max_rep} ({max_rep_word})")
    if warnings:
        for w in warnings:
            print(f"WARNING: {w}")
    if errors:
        print(f"VALIDATION FAILED with {len(errors)} error(s):")
        for e in errors[:40]:
            print(f"  - {e}")
        return 1
    print("VALIDATION PASSED: 0 errors")
    return 0


if __name__ == "__main__":
    sys.exit(main())
