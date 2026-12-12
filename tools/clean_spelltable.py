# Чистка таблицы заклинаний: лишние «служебные» заклинания (баффы, лечилки, дебаффы...) сверх квоты
# заменяются боевыми, чтобы в каждой школе не было десятка почти одинаковых заклинаний.
# Запуск: python3 tools/clean_spelltable.py (после tools/gen_spelltable.py)
import re, os, collections
P = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/java/com/arcanum/magic/SpellTable.java")
s = open(P, encoding="utf-8").read()
QUOTA = {"BUFF": 2, "HEAL": 2, "DEBUFF": 2, "LAUNCH": 1, "DASH": 1, "BLINK": 1, "WALL": 1, "DRAIN": 2, "PULL": 2}
ATTACK = ["CHAIN", "CONE", "BLAST", "ORB", "BEAM", "VOLLEY", "STRIKE", "NOVA", "RAIN", "FIELD"]
NOUN = {"CHAIN": "Цепь", "CONE": "Вал", "BLAST": "Взрыв", "ORB": "Шар", "BEAM": "Луч", "VOLLEY": "Залп", "STRIKE": "Удар", "NOVA": "Всплеск", "RAIN": "Ливень", "FIELD": "Зона"}
GEN = {"WATER": "льда", "EARTH": "камня", "FIRE": "пламени", "AIR": "бури", "DARK": "мрака", "LIGHT": "сияния", "LIGHTNING": "грома", "CIRCLE": "рун"}
ROMAN = ["", " II", " III", " IV", " V", " VI"]
parts = re.split(r"(\t\t\tcase (\w+) -> new String\[\]\[\]\{)", s)
out = [parts[0]]; changed = 0
i = 1
while i < len(parts):
    head, school, rest = parts[i], parts[i + 1], parts[i + 2]
    body, tail = rest.split("};", 1)
    ents = re.findall(r'\{"([^"]+)", "(\w+)"\}', body)
    used = set(n for n, _ in ents); cnt = collections.Counter(); acnt = collections.Counter(a for _, a in ents)
    new = []
    for n, a in ents:
        cnt[a] += 1
        if a in QUOTA and cnt[a] > QUOTA[a]:
            acnt[a] -= 1
            na = min(ATTACK, key=lambda x: acnt[x]); acnt[na] += 1
            k = 0
            while True:
                nn = NOUN[na] + " " + GEN[school] + ROMAN[k]
                if nn not in used: break
                k += 1
            used.add(nn); n, a = nn, na; changed += 1
        new.append((n, a))
    it = iter(new)
    body2 = re.sub(r'\{"[^"]+", "\w+"\}', lambda m: '{"%s", "%s"}' % next(it), body)
    out += [head, school, body2 + "};" + tail]
    i += 3
open(P, "w", encoding="utf-8").write("".join(out))
print("заменено заклинаний:", changed)
