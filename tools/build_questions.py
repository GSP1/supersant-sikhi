#!/usr/bin/env python3
"""Turns content/*.txt plus the fact tables below into the game's question file.

Writes app/src/main/assets/questions.json and docs/question-bank.csv (for human review).
Stops with an error if a question is malformed, repeats another, or gives its answer away.
"""
import csv, hashlib, json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LEVELS = ["beginner", "easy", "medium", "hard", "expert"]
CATS = {"gurus", "bani", "history", "heroes", "places", "living", "language", "world"}
G = ["Guru Nanak Dev Ji", "Guru Angad Dev Ji", "Guru Amar Das Ji", "Guru Ram Das Ji", "Guru Arjan Dev Ji",
     "Guru Hargobind Sahib Ji", "Guru Har Rai Ji", "Guru Har Krishan Ji", "Guru Tegh Bahadur Ji",
     "Guru Gobind Singh Ji"]
ORD = "first second third fourth fifth sixth seventh eighth ninth tenth".split()
expand = lambda s: re.sub(r"\bG(10|[1-9])\b", lambda m: G[int(m[1]) - 1], s.strip())

out, errors, seen = [], [], {}


def add(level, cat, q, a, wrong, fact, group=None):
    q, a, fact = expand(q), expand(a), expand(fact)
    if wrong == ["G*"]:
        wrong = [g for g in G if g != a]
    wrong = [expand(w) for w in wrong]
    where = f"{LEVELS[level]}: {q}"
    if cat not in CATS: errors.append(f"unknown category {cat!r} - {where}")
    if len(wrong) < 3: errors.append(f"fewer than 3 wrong answers - {where}")
    if len({x.lower() for x in wrong + [a]}) != len(wrong) + 1: errors.append(f"repeated option - {where}")
    if len(q) > 125: errors.append(f"question too long ({len(q)}) - {where}")
    if len(fact) > 175: errors.append(f"fact too long ({len(fact)}) - {where}")
    if not fact: errors.append(f"no fact - {where}")
    for o in wrong + [a]:
        if len(o) > 44: errors.append(f"option too long ({len(o)}: {o}) - {where}")
    if len(a) > 3 and a.lower() in q.lower(): errors.append(f"answer is in the question - {where}")
    key = re.sub(r"\W+", "", q.lower()) or q
    if key in seen: errors.append(f"duplicate of {seen[key]} - {where}")
    seen[key] = LEVELS[level]
    qid = hashlib.sha1(f"{q}|{a}".encode()).hexdigest()[:10]
    out.append(dict(id=qid, l=level, c=cat, q=q, a=a, w=wrong, f=fact, **({"g": group} if group else {})))


# ---------- hand-written questions ----------
for i, name in enumerate(LEVELS):
    for n, line in enumerate((ROOT / f"content/{i + 1}-{name}.txt").read_text().splitlines(), 1):
        if not line.strip() or line.startswith("#"): continue
        parts = [p.strip() for p in line.split(" | ")]
        if len(parts) != 5:
            errors.append(f"{name}:{n} has {len(parts)} parts, needs 5"); continue
        add(i, parts[0], parts[1], parts[2], [w.strip() for w in parts[3].split(" / ")], parts[4])
hand = len(out)

# ---------- fact tables ----------
for i, g in enumerate(G):
    others = [x for x in G if x != g]
    if i not in (0, 9):  # first and tenth are written by hand
        add(0 if i in (1, 4) else 1, "gurus", f"Who was the {ORD[i]} Sikh Guru?", g, others,
            f"{g} came after {G[i - 1]}.", "guru-number")
    if i < 9:
        add(1 if i < 5 else 2, "gurus", f"Who became Guru after {g}?", G[i + 1],
            [x for x in others if x != G[i + 1]], f"{G[i + 1]} was the {ORD[i + 1]} Guru.", "guru-next")
    if i > 0:
        add(2, "gurus", f"Who was the Guru just before {g}?", G[i - 1],
            [x for x in others if x != G[i - 1]], f"{G[i - 1]} was the {ORD[i - 1]} Guru and {g} was the {ORD[i]}.",
            "guru-prev")

YEARS = [(1469, 1539), (1539, 1552), (1552, 1574), (1574, 1581), (1581, 1606), (1606, 1644), (1644, 1661),
         (1661, 1664), (1665, 1675), (1675, 1708)]
for i, (s, e) in enumerate(YEARS):
    if i in (0, 8): continue  # start year is a birth year / is dated 1664 or 1665 depending on the source
    pool = [str(y) for y, _ in YEARS if y != s]
    add(4, "gurus", f"In which year did {G[i]} become Guru?", str(s), pool,
        f"{G[i]} was Guru from {s} to {e}.", "guru-year")
BORN = {1: 1504, 2: 1479, 3: 1534, 4: 1563, 5: 1595, 6: 1630, 7: 1656, 8: 1621, 9: 1666}
for i, y in BORN.items():
    add(4 if i != 9 else 3, "gurus", f"In which year was {G[i]} born?", str(y),
        [str(v) for v in BORN.values() if v != y], f"{G[i]} was the {ORD[i]} Guru.", "guru-born")

MOTHERS = {0: "Mata Tripta", 4: "Bibi Bhani", 5: "Mata Ganga", 8: "Mata Nanki", 9: "Mata Gujri"}
FATHERS = {0: "Mehta Kalu", 1: "Baba Pheru Mal", 2: "Baba Tej Bhan", 3: "Baba Hari Das", 6: "Baba Gurditta"}
for i, f in FATHERS.items():
    add(3 if i in (0, 6) else 4, "gurus", f"{f} was the father of which Guru?", G[i],
        [g for j, g in enumerate(G) if j != i], f"{G[i]} was the {ORD[i]} Guru.", "guru-family")
for i, m in MOTHERS.items():
    add(2 if i in (0, 9) else 3, "gurus", f"{m} was the mother of which Guru?", G[i],
        [g for j, g in enumerate(G) if j != i], f"{G[i]} was the {ORD[i]} Guru.", "guru-family")

TAKHTS = {"Akal Takht Sahib": "Amritsar", "Takht Sri Keshgarh Sahib": "Anandpur Sahib",
          "Takht Sri Damdama Sahib": "Talwandi Sabo", "Takht Sri Harmandir Ji Patna Sahib": "Patna",
          "Takht Sri Hazur Sahib": "Nanded"}
TF = ["It was set up by Guru Hargobind Sahib Ji.", "The Khalsa was created here in 1699.",
      "Guru Granth Sahib Ji was completed here.", "Guru Gobind Singh Ji was born here.",
      "Guru Gobind Singh Ji spent his last days here."]
for (t, c), f in zip(TAKHTS.items(), TF):
    if c != "Patna":
        add(2, "places", f"In which town or city is {t}?", c, [x for x in TAKHTS.values() if x != c] + ["Delhi", "Lahore"], f, "takht")
    add(3, "places", f"Which Takht is in {c}?" if c != "Patna" else "Which Takht is in the state of Bihar?", t,
        [x for x in TAKHTS if x != t], f, "takht")

PYARE = [("Bhai Daya Singh", "Compassion"), ("Bhai Dharam Singh", "Righteousness"), ("Bhai Himmat Singh", "Courage"),
         ("Bhai Mohkam Singh", "Firmness"), ("Bhai Sahib Singh", "Mastery")]
for i, (p, m) in enumerate(PYARE):
    if i in (0, 2): add(3, "heroes", f"Which of the Panj Pyare has a name that means \"{m.lower()}\"?", p, [x for x, _ in PYARE if x != p],
        f"{p} was one of the first five to offer his head to the Guru.", "pyare")

# Gurmukhi letters. Only letters whose names a child won't mix up are used against each other.
LETTERS = {"ੳ": "Oora", "ਅ": "Aira", "ੲ": "Eeri", "ਸ": "Sassa", "ਹ": "Haha", "ਕ": "Kakka", "ਖ": "Khakha", "ਗ": "Gagga",
           "ਚ": "Chacha", "ਜ": "Jajja", "ਟ": "Tainka", "ਨ": "Nanna", "ਪ": "Pappa", "ਫ": "Phapha", "ਬ": "Babba",
           "ਮ": "Mamma", "ਯ": "Yayya", "ਰ": "Rara", "ਲ": "Lalla", "ਵ": "Vava"}
for k, n in LETTERS.items():
    fact = f"{k} is called {n} in the Gurmukhi alphabet."
    add(0, "language", f"Which Gurmukhi letter is this?   {k}", n, [x for x in LETTERS.values() if x != n], fact, "letter")
    add(1, "language", f"Which of these is the letter {n}?", k, [x for x in LETTERS if x != k], fact, "letter")

NUM = [("੧", "ikk"), ("੨", "do"), ("੩", "tinn"), ("੪", "chaar"), ("੫", "panj"), ("੬", "chhe"), ("੭", "satt"),
       ("੮", "atth"), ("੯", "nau"), ("੧੦", "das")]
for i, (sym, word) in enumerate(NUM, 1):
    fact = f"{i} is written {sym} and we say \"{word}\"."
    add(0, "language", f"How do you say the number {i} in Punjabi?", word, [w for _, w in NUM if w != word], fact, "number")
    add(1, "language", f"Which number is this Gurmukhi numeral?   {sym}", str(i), [str(x) for x in range(1, 11) if x != i], fact, "number")

MONTHS = "Chet Vaisakh Jeth Harh Sawan Bhadon Assu Katak Maghar Poh Magh Phagun".split()
for i, m in enumerate(MONTHS[:-1]):
    n = MONTHS[i + 1]
    add(4 if i > 2 else 3, "world", f"Which month comes straight after {m} in the Nanakshahi calendar?", n,
        [x for x in MONTHS if x not in (m, n)], f"{n} is month number {i + 2} of the twelve.", "month")

BHAGAT = {"Bhagat Kabir": ("a weaver", "He was from Banaras, also called Varanasi."),
          "Bhagat Ravidas": ("a shoemaker", "He sang of Begampura, a city without sorrow."),
          "Bhagat Sadhna": ("a butcher", "He came from Sehwan in Sindh, by tradition.")}
for b, (job, f) in BHAGAT.items():
    if b == "Bhagat Ravidas": continue
    add(4 if b == "Bhagat Sadhna" else 3, "bani", f"Which Bhagat in Guru Granth Sahib Ji is remembered as {job}?", b,
        [x for x in ["Bhagat Kabir", "Bhagat Ravidas", "Bhagat Sadhna", "Bhagat Dhanna", "Bhagat Pipa", "Bhagat Sain"] if x != b], f, "bhagat")

ids = [q["id"] for q in out]
if len(set(ids)) != len(ids): errors.append("two questions share an id")
if errors:
    print("\n".join(errors)); sys.exit(f"{len(errors)} problem(s)")

(ROOT / "app/src/main/assets/questions.json").write_text(json.dumps(out, ensure_ascii=False, separators=(",", ":")))
(ROOT / "docs").mkdir(exist_ok=True)
with open(ROOT / "docs/question-bank.csv", "w", newline="", encoding="utf-8-sig") as f:
    w = csv.writer(f); w.writerow(["Level", "Category", "Question", "Right answer", "Wrong answers", "Did you know", "Reviewed by", "Notes"])
    for q in out: w.writerow([LEVELS[q["l"]].title(), q["c"].title(), q["q"], q["a"], " / ".join(q["w"]), q["f"], "", ""])
print(f"{len(out)} questions ({hand} hand-written)", {n: sum(q['l'] == i for q in out) for i, n in enumerate(LEVELS)})
