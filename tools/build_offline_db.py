#!/usr/bin/env python3
"""Build a compact offline product database from the Open Food Facts CSV export.

Usage: build_offline_db.py <products.csv.gz> <out.json>
Env:   COUNTRIES  comma-separated country tags, e.g. "en:latvia,en:lithuania"
Data:  Open Food Facts (https://world.openfoodfacts.org), Open Database License.
"""
import csv, gzip, json, os, sys

def num(v):
    try:
        x = float(v)
        return x if x == x and 0 <= x < 100000 else None
    except (TypeError, ValueError):
        return None

def main(src, dst):
    countries = {c.strip() for c in os.environ.get("COUNTRIES", "en:latvia,en:lithuania,en:estonia").split(",") if c.strip()}
    csv.field_size_limit(min(sys.maxsize, 2**31 - 1))
    out, seen = [], set()
    with gzip.open(src, "rt", encoding="utf-8", errors="replace", newline="") as f:
        rd = csv.reader(f, delimiter="\t", quoting=csv.QUOTE_NONE)
        head = next(rd)
        ix = {name: i for i, name in enumerate(head)}
        need = ["code", "product_name", "countries_tags"]
        for n in need:
            if n not in ix:
                sys.exit(f"column {n} missing")
        g = lambda row, name: row[ix[name]] if name in ix and ix[name] < len(row) else ""
        for row in rd:
            tags = g(row, "countries_tags")
            if not tags or not countries.intersection(tags.split(",")):
                continue
            code = g(row, "code").strip()
            name = g(row, "product_name").strip()
            if not code.isdigit() or not name or code in seen:
                continue
            kcal = num(g(row, "energy-kcal_100g"))
            if kcal is None:
                kj = num(g(row, "energy-kj_100g")) or num(g(row, "energy_100g"))
                kcal = kj / 4.184 if kj is not None else None
            if kcal is None or kcal > 950:
                continue
            seen.add(code)
            r = lambda v: round(num(v) or 0, 1)
            out.append([code, name[:120], g(row, "brands").split(",")[0].strip()[:60], round(kcal),
                        r(g(row, "proteins_100g")), r(g(row, "carbohydrates_100g")), r(g(row, "fat_100g")),
                        num(g(row, "serving_quantity"))])
    if not out:
        sys.exit("no products matched")
    with open(dst, "w", encoding="utf-8") as f:
        json.dump({"v": 1, "src": "Open Food Facts (ODbL)", "countries": sorted(countries), "p": out}, f, ensure_ascii=False, separators=(",", ":"))
    print(f"{len(out)} products -> {dst} ({os.path.getsize(dst)//1024} KB)")

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
