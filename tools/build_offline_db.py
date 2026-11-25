#!/usr/bin/env python3
"""Build a compact offline product database from the Open Food Facts CSV export.

Usage: build_offline_db.py <products.csv.gz> <out.json>
Env:   COUNTRIES        main countries, all their products are kept (default: Baltic states)
       EXTRA_COUNTRIES  neighbour countries whose brands are also sold here (default: PL, FI, SE, DE)
       MAX_TOTAL        size limit; extra products are taken from the most scanned ones first
Data:  Open Food Facts (https://world.openfoodfacts.org), Open Database License.
"""
import csv, gzip, json, os, re, sys, unicodedata
from collections import Counter

def key(t):
    t = unicodedata.normalize("NFD", t.lower())
    return re.sub(r"[^a-z0-9а-я]+", "", "".join(c for c in t if not unicodedata.combining(c)))

def num(v):
    try:
        x = float(v)
        return x if x == x and 0 <= x < 100000 else None
    except (TypeError, ValueError):
        return None

def tags(name, default):
    return {c.strip() for c in os.environ.get(name, default).split(",") if c.strip()}

def main(src, dst):
    main_c = tags("COUNTRIES", "en:latvia,en:lithuania,en:estonia")
    extra_c = tags("EXTRA_COUNTRIES", "en:poland,en:finland,en:sweden,en:germany") - main_c
    max_total = int(os.environ.get("MAX_TOTAL", "160000"))
    # products from these shops are kept whatever country they are tagged with
    shops = {key(x) for x in os.environ.get("STORES", "").split(",") if x.strip()}
    shop_hits = Counter()
    csv.field_size_limit(min(sys.maxsize, 2**31 - 1))
    main_rows, extra_rows, seen = [], [], set()
    with gzip.open(src, "rt", encoding="utf-8", errors="replace", newline="") as f:
        rd = csv.reader(f, delimiter="\t", quoting=csv.QUOTE_NONE)
        ix = {n: i for i, n in enumerate(next(rd))}
        for n in ("code", "product_name", "countries_tags"):
            if n not in ix:
                sys.exit(f"column {n} missing")
        g = lambda row, n: row[ix[n]] if n in ix and ix[n] < len(row) else ""
        for row in rd:
            ct = set(g(row, "countries_tags").split(","))
            st = {key(x) for x in re.split(r"[,;/]", g(row, "stores")) if x.strip()}
            shop = shops & st
            is_main = bool(main_c & ct) or bool(shop)
            if not is_main and not (extra_c & ct):
                continue
            code = g(row, "code").strip()
            name = " ".join(g(row, "product_name").split())
            if not code.isdigit() or len(code) < 8 or not name or code in seen:
                continue
            kcal = num(g(row, "energy-kcal_100g"))
            if kcal is None:
                kj = num(g(row, "energy-kj_100g")) or num(g(row, "energy_100g"))
                kcal = kj / 4.184 if kj is not None else None
            if kcal is None or kcal > 950:
                continue
            seen.add(code)
            r = lambda v: round(num(v) or 0, 1)
            rec = [code, name[:110], g(row, "brands").split(",")[0].strip()[:50], round(kcal),
                   r(g(row, "proteins_100g")), r(g(row, "carbohydrates_100g")), r(g(row, "fat_100g")),
                   num(g(row, "serving_quantity"))]
            if is_main:
                main_rows.append(rec + [1])
                for x in shop: shop_hits[x] += 1
            else:
                extra_rows.append((num(g(row, "unique_scans_n")) or 0, rec + [0]))
    if not main_rows and not extra_rows:
        sys.exit("no products matched")
    extra_rows.sort(key=lambda x: -x[0])
    out = main_rows + [r for _, r in extra_rows[:max(0, max_total - len(main_rows))]]
    with open(dst, "w", encoding="utf-8") as f:
        json.dump({"v": 2, "src": "Open Food Facts (ODbL)", "p": out}, f, ensure_ascii=False, separators=(",", ":"))
    print("by shop:", dict(shop_hits.most_common()))
    print(f"{len(main_rows)} local + {len(out)-len(main_rows)} neighbour products -> {dst} ({os.path.getsize(dst)//1024} KB)")

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
