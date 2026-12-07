#!/usr/bin/env python3
"""Scrape the Nigeria Sanctions Committee (NSC) sanctions list into a committed JSON snapshot.

Source: https://nigsac.gov.ng/IndSancList  (two tables: Individuals + Entities)
Each row links to a detail page with the authoritative field set.

Output: src/main/resources/sanctions/ng_nigsac_sanctions.json
The Intel backend imports this JSON as the Nigeria dataset (richer/correct than OpenSanctions,
which is missing Reference Number, Sanction Date, Press Release and Narrative Summary).

Run with the corporate proxy if the site blocks direct connections:
  export HTTPS_PROXY="http://<user>:<pass>@<proxy-host>:<port>"
  python3 tools/nigsac-scrape/scrape.py
"""
import argparse
import html
import json
import os
import re
import sys
import time
import urllib.request

BASE = "https://nigsac.gov.ng"
LIST_URL = f"{BASE}/IndSancList"
UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Safari/537.36"

OUT_PATH = os.path.join(
    os.path.dirname(os.path.abspath(__file__)),
    "..", "..", "atheris-compliance-backend", "atheris-compliance",
    "atheris-compliance-intelligence-backend", "src", "main",
    "resources", "sanctions", "ng_nigsac_sanctions.json",
)


def fetch(url, retries=4):
    last = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA})
            with urllib.request.urlopen(req, timeout=45) as resp:
                return resp.read().decode("utf-8", errors="replace")
        except Exception as exc:
            last = exc
            time.sleep(2 * (attempt + 1))
    raise RuntimeError(f"fetch failed for {url}: {last}")


def clean(value):
    if value is None:
        return None
    value = re.sub(r"<[^>]+>", "", value)
    value = html.unescape(value)
    value = value.replace("\r", " ").replace("\n", " ")
    value = re.sub(r"\s+", " ", value).strip()
    return value or None


def strip_leading_dash(value):
    if value is None:
        return None
    return re.sub(r"^[-–—\s]+", "", value).strip() or None


def parse_dt_dd(page):
    fields = {}
    for m in re.finditer(r"<dt[^>]*>(.*?)</dt>(\s*<dd[^>]*>(.*?)</dd>)?", page, flags=re.S):
        key = clean(m.group(1))
        val = strip_leading_dash(clean(m.group(3))) if m.group(3) else None
        if key:
            fields.setdefault(key, val)
    return fields


def list_rows(page, detail_path):
    rows = []
    for table in re.findall(r"<table.*?</table>", page, flags=re.S):
        for tr in re.findall(r"<tr.*?</tr>", table, flags=re.S):
            href = re.search(rf'href="({re.escape(detail_path)}\?id=\d+)"', tr)
            if not href:
                continue
            cells = [clean(c) for c in re.findall(r"<t[dh][^>]*>(.*?)</t[dh]>", tr, flags=re.S)]
            cells = [c for c in cells if c is not None]
            rows.append({
                "sno": cells[0] if len(cells) > 0 else None,
                "name": cells[1] if len(cells) > 1 else None,
                "reference": cells[2] if len(cells) > 2 else None,
                "recordDate": cells[3] if len(cells) > 3 else None,
                "detailId": re.search(r"id=(\d+)", href.group(1)).group(1),
            })
    return rows


def parse_date(text):
    """'18/ 06 Jun/ 2026' -> '2026-06-18' (best effort)."""
    if not text:
        return None
    m = re.search(r"(\d{1,2})/\s*(\d{1,2})\s+([A-Za-z]{3})/\s*(\d{4})", text)
    if m:
        day, mon, year = m.group(1), m.group(3), m.group(4)
        try:
            month = time.strptime(mon, "%b").tm_mon
            return f"{year}-{month:02d}-{int(day):02d}"
        except ValueError:
            return None
    m = re.search(r"(\d{1,2})/(\d{1,2})/(\d{4})", text)
    if m:
        return f"{m.group(3)}-{int(m.group(2)):02d}-{int(m.group(1)):02d}"
    m = re.search(r"(\d{1,2})-(\d{1,2})-(\d{4})", text)
    if m:
        return f"{m.group(3)}-{int(m.group(2)):02d}-{int(m.group(1)):02d}"
    return None


def build_individual(fields, row):
    return {
        "type": "INDIVIDUAL",
        "schemaType": "Person",
        "fullName": row["name"],
        "referenceNumber": row["reference"],
        "firstName": fields.get("First Name"),
        "middleName": fields.get("MiddleName"),
        "surname": fields.get("Surname"),
        "recordDate": parse_date(fields.get("Record Date")),
        "dateOfBirth": parse_date(fields.get("Date of Birth")),
        "birthCountry": fields.get("Birth Country"),
        "birthCity": fields.get("Birth City"),
        "sanctionDate": parse_date(fields.get("Sanction Date")),
        "reasonForDesignation": fields.get("Reason for Designation"),
        "comments": fields.get("Comments"),
        "phoneNumbers": fields.get("Phone Number"),
        "address": fields.get("Address"),
        "nationality": fields.get("Nationality"),
        "aliases": fields.get("Aliases"),
        "pressRelease": fields.get("Press Release"),
        "narrativeSummary": fields.get("Narrative Summary"),
        "detailId": row["detailId"],
    }


def build_entity(fields, row):
    return {
        "type": "ENTITY",
        "schemaType": "LegalEntity",
        "entityName": fields.get("Entity Name") or row["name"],
        "referenceNumber": fields.get("Referance Number") or row["reference"],
        "incorporationNumber": fields.get("Incorporation Number"),
        "incorporationDate": parse_date(fields.get("Incorporation Date")),
        "sanctionDate": parse_date(fields.get("Sanction Date")),
        "recordDate": parse_date(fields.get("Record Date")),
        "reasonForDesignation": fields.get("Reason for Designation"),
        "comments": fields.get("Comments"),
        "phoneNumbers": fields.get("Phone Numbers"),
        "address": fields.get("Address"),
        "aliases": fields.get("Aliases"),
        "pressRelease": fields.get("Press Release"),
        "narrativeSummary": fields.get("Narrative Summary"),
        "detailId": row["detailId"],
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default=os.path.normpath(OUT_PATH))
    args = parser.parse_args()

    print(f"fetching {LIST_URL}")
    listing = fetch(LIST_URL)
    ind_rows = list_rows(listing, "/IndSancDetails")
    ent_rows = list_rows(listing, "/EntSancDetails")
    print(f"list rows: {len(ind_rows)} individuals, {len(ent_rows)} entities")

    individuals = []
    for r in ind_rows:
        page = fetch(f"{BASE}/IndSancDetails?id={r['detailId']}")
        individuals.append(build_individual(parse_dt_dd(page), r))
    entities = []
    for r in ent_rows:
        page = fetch(f"{BASE}/EntSancDetails?id={r['detailId']}")
        entities.append(build_entity(parse_dt_dd(page), r))

    doc = {
        "source": BASE,
        "listUrl": LIST_URL,
        "authority": "Nigeria Sanctions Committee",
        "scrapedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
        "counts": {"individuals": len(individuals), "entities": len(entities),
                   "total": len(individuals) + len(entities)},
        "individuals": individuals,
        "entities": entities,
    }
    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as fh:
        json.dump(doc, fh, ensure_ascii=False, indent=2)
    print(f"wrote {args.out}")
    print(f"counts: {doc['counts']}")


if __name__ == "__main__":
    sys.exit(main())
