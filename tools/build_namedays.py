#!/usr/bin/env python3
"""Builds app/src/main/assets/namedays.json (docs/DESIGN.md, decisions 66-69).

Source: https://github.com/alexstyl/Greek-namedays (Unlicense), pinned to one commit.
Our fixes are listed below so they can be reviewed and re-applied:
  - Γεώργιος and Μάρκος added (missing upstream), with their Pascha transfer rules.
  - Empty groups dropped; missing accents added.
  - Easter groups lose the last letter of their last name upstream; clear cases are restored,
    unclear ones dropped.
  - All Saints (Pascha + 56) lists everyone without a nameday; the app shows a fixed text
    instead, so its names are not stored.

Usage: python3 -I tools/build_namedays.py  (run from the repository root)
"""
import json
import pathlib
import urllib.request

COMMIT = "255fa1d94460605a4bfd26355e535da85fb92110"
# Credit kept inside the generated file (decision 80).
SOURCE = f"alexstyl/Greek-namedays (The Unlicense), https://github.com/alexstyl/Greek-namedays, commit {COMMIT}, with corrections"
BASE = f"https://raw.githubusercontent.com/alexstyl/Greek-namedays/{COMMIT}/"
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/namedays.json"
ALL_SAINTS = 56

ACCENTS = {
    "Αβα": "Άβα", "Αγγελος": "Άγγελος", "Αλκης": "Άλκης", "Αλτσος": "Άλτσος", "Αμυ": "Άμυ",
    "Ανθεια": "Άνθεια", "Ανθια": "Ανθία", "Ανθιμη": "Ανθίμη", "Ανθιμος": "Άνθιμος", "Αννα": "Άννα",
    "Αντα": "Άντα", "Αντζελα": "Άντζελα", "Αντζυ": "Άντζυ", "Αρης": "Άρης", "Αρτεμις": "Άρτεμις",
    "Αστρης": "Άστρης", "Ατζελα": "Άτζελα", "Βηθεσδ": "Βηθεσδά", "Γερoντιος": "Γερόντιος",
    "Δεσποινα": "Δέσποινα", "Ελενα": "Έλενα", "Ελενος": "Έλενος", "Ελλη": "Έλλη", "Ελντα": "Έλντα",
    "Ελσα": "Έλσα", "Ελση": "Έλση", "Εμιλυ": "Έμιλυ", "Εμμα": "Έμμα", "Εμμυ": "Έμμυ", "Εμυ": "Έμυ",
    "Εντουαρντ": "Έντουαρντ", "Εντυ": "Έντυ", "Ερασμος": "Έρασμος", "Εραστος": "Έραστος",
    "Ερση": "Έρση", "Ερως": "Έρως", "Ερωτας": "Έρωτας", "Εσπερος": "Έσπερος", "Εφη": "Έφη",
    "Ηρων": "Ήρων", "Ια": "Ία", "Ιακχη": "Ιάκχη", "Ιακχος": "Ίακχος", "Ιριδα": "Ίριδα", "Ιρις": "Ίρις",
    "Ιων": "Ίων", "Κασια": "Κασία", "Κασσια": "Κασσία", "Μαρια": "Μαρία", "Μιχαηλ": "Μιχαήλ",
    "Νικολετα": "Νικολέτα", "Ολγα": "Όλγα", "Ολια": "Όλια", "Ομηρος": "Όμηρος", "Οσιος": "Όσιος",
    "Πατριτσα": "Πατρίτσα", "Ροζαλια": "Ροζαλία", "Ρωμανος": "Ρωμανός", "Υπατος": "Ύπατος",
}

# Easter groups: the last name upstream lost its final letter.
TRUNCATED = {
    "Δάφν": "Δάφνη", "Νεφέλ": "Νεφέλη", "Αλήθει": "Αλήθεια", "Θεοχάρη": "Θεοχάρης",
    "Στασινό": "Στασινός", "Βηθεσδ": "Βηθεσδά", "Πάγκαλο": "Πάγκαλος", "Τόμα": "Τόμας",
}
UNCLEAR = {"Αξί", "Λάζο", "Λαμπροτρίτ", "Μυροφόρ", "Κορίνο"}

ADDED = [
    {"names": ["Γεώργιος", "Γιώργος", "Γιώργης", "Γεωργία", "Γεωργούλα", "Γωγώ", "Τζώρτζης"],
     "month": 4, "day": 23, "beforePaschaMoveTo": 1},
    {"names": ["Μάρκος"], "month": 4, "day": 25, "beforePaschaMoveTo": 2},
]


def fetch(name):
    with urllib.request.urlopen(BASE + name) as response:
        return json.load(response)


def clean(names, easter=False):
    out = []
    for name in names:
        name = name.strip()
        if easter:
            if name in UNCLEAR:
                continue
            name = TRUNCATED.get(name, name)
        name = ACCENTS.get(name, name)
        if name and name not in out:
            out.append(name)
    return out


def main():
    groups = []
    for group in fetch("recurring_namedays.json")["data"]:
        names = clean(group["names"])
        if names:
            day, month = (int(part) for part in group["date"].split("/"))
            groups.append({"names": names, "month": month, "day": day})
    for group in fetch("relative_to_easter.json")["special"]:
        if group["toEaster"] == ALL_SAINTS:
            continue
        names = clean(group["variations"], easter=True)
        if names:
            groups.append({"names": names, "paschaOffset": group["toEaster"]})
    groups.extend(ADDED)
    OUT.write_text(
        json.dumps({"source": SOURCE, "allSaintsPaschaOffset": ALL_SAINTS, "groups": groups}, ensure_ascii=False, separators=(",", ":")) + "\n",
        encoding="utf-8",
    )
    print(f"{len(groups)} groups -> {OUT}")


if __name__ == "__main__":
    main()
