#!/usr/bin/env python3
"""One-off AI pass: infer a THEME for every compliance source (standard / policy / process).

Reads sources.json (code, kind, name, description) and asks the LLM to assign each source a
short theme from a FIXED vocabulary. Writes themes.json (code -> theme). Resumable; a small
batch retries with backoff. Nothing is applied to the app by this script — the themes are baked
into the Flyway seed migration by a human-reviewed step.
"""
import json
import os
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.environ.get("AI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai")
API_KEY = os.environ.get("AI_API_KEY")
MODEL = os.environ.get("AI_MODEL", "gemini-3.8-flash")
if not API_KEY:
    sys.exit("Set AI_API_KEY (the AI provider key) before running.")

SOURCES = os.path.join(HERE, "sources.json")
OUT = os.path.join(HERE, "themes.json")

THEMES = [
    "Cybersecurity",
    "Data Protection",
    "AML/CFT",
    "Anti-Bribery & Corruption",
    "Conduct Risk",
    "Consumer Protection",
    "Corporate Governance",
    "Capital Market",
    "Operations & Resilience",
    "Risk Management",
    "Third-Party Risk",
    "Physical Security",
    "People & Training",
    "ESG",
    "Financial Reporting",
]

SYSTEM = (
    "You are a bank regulatory-compliance analyst. You assign each compliance source "
    "(a standard, internal policy or process) a single theme from a fixed vocabulary. "
    "You never invent a theme outside the vocabulary. You reply with strict JSON only."
)


def prompt(rows):
    vocab = "\n".join(f"- {t}" for t in THEMES)
    items = [{"code": r["code"], "kind": r["kind"], "name": r["name"],
              "description": (r.get("description") or "")[:600]} for r in rows]
    return (
        "THEME VOCABULARY (use exactly one `theme` per source; never invent one):\n"
        f"{vocab}\n\n"
        "For EVERY source below, choose the SINGLE BEST theme from the vocabulary that captures "
        "its primary subject matter. Examples: an information-security policy -> Cybersecurity; "
        "an AML/CFT or sanctions policy/process -> AML/CFT; a data retention/privacy source -> "
        "Data Protection; a business-continuity or incident or change source -> Operations & "
        "Resilience; a risk-assessment or control-testing source -> Risk Management; a vendor "
        "source -> Third-Party Risk; a whistleblowing/fraud/quality source -> Conduct Risk; a "
        "complaint-handling source -> Consumer Protection; records/regulatory-reporting/policy "
        "lifecycle -> Corporate Governance; training -> People & Training.\n\n"
        "Sources:\n"
        f"{json.dumps(items, ensure_ascii=False)}\n\n"
        "Reply as strict JSON: {\"items\":[{\"code\":str,\"theme\":str}]}"
    )


def call(url, prompt_text):
    body = json.dumps({
        "model": MODEL,
        "messages": [{"role": "system", "content": SYSTEM}, {"role": "user", "content": prompt_text}],
        "temperature": 0,
        "max_tokens": 4000,
    })
    cmd = ["curl", "-s", "-X", "POST", url,
           "-H", "Authorization: Bearer " + API_KEY,
           "-H", "Content-Type: application/json",
           "--data-binary", body, "--max-time", "150"]
    proxy = os.environ.get("HTTPS_PROXY")
    if proxy:
        cmd += ["--proxy", proxy]
    out = subprocess.run(cmd, capture_output=True, text=True).stdout
    data = json.loads(out)
    if "choices" not in data:
        raise RuntimeError(str(data)[:300])
    return data["choices"][0]["message"]["content"]


def main():
    rows = json.load(open(SOURCES))
    done = {}
    if os.path.exists(OUT):
        done = json.load(open(OUT))
    todo = [r for r in rows if r["code"] not in done]
    if not todo:
        print("all themes already inferred")
        return
    batch = int(os.environ.get("AI_BATCH", "10"))
    for i in range(0, len(todo), batch):
        chunk = todo[i:i + batch]
        p = prompt(chunk)
        content = None
        for attempt in range(6):
            try:
                content = call(BASE.rstrip("/") + "/v1/chat/completions", p)
                break
            except Exception as e:
                print("attempt failed:", str(e)[:200], file=sys.stderr)
                time.sleep(3 * (attempt + 1))
        if content is None:
            sys.exit(f"gateway call failed for batch starting {chunk[0]['code']}")
        txt = content.strip()
        if txt.startswith("```"):
            txt = txt.strip("`")
            txt = txt[txt.index("{"):]
        try:
            parsed = json.loads(txt)
        except Exception as e:
            print(f"batch {chunk[0]['code']} bad JSON: {str(e)[:120]} :: {txt[:200]}", file=sys.stderr)
            continue
        for item in parsed.get("items", []):
            theme = item.get("theme")
            if theme not in THEMES:
                print(f"skip {item.get('code')}: out-of-vocab theme {theme!r}", file=sys.stderr)
                continue
            done[item["code"]] = theme
        json.dump(done, open(OUT, "w"), indent=2, ensure_ascii=False)
        print(f"batch done, total {len(done)}")
    print(f"wrote {len(done)} themes")


if __name__ == "__main__":
    main()
