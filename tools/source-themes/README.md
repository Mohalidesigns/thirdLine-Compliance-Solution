# source-themes

Offline, one-off AI pass that infers a THEME for every compliance source
(standard / internal policy / process). Same pattern as `../toolkit-enrichment`.

- `sources.json` — the 55 sources (code, kind, name, description) extracted from the
  Flyway seed. Review artefact.
- `infer_themes.py` — asks the LLM to assign each source one theme from a fixed
  vocabulary (`THEMES` in the script). Resumable; batches; writes `themes.json`.
- `themes.json` — the inferred `code -> theme` map. Review artefact.

The script does **not** touch the app. Its output is baked into the Flyway seed
`V63__seed_compliance_sources_content.sql` (each row carries its theme), which is the
single source of truth. To re-run after changing sources:

```bash
export AI_API_KEY=<provider key>
export AI_MODEL=deepseek-v4.1
export AI_BASE_URL=https://ai-gateway.isw.la
export HTTPS_PROXY=<proxy>
python3 infer_themes.py
```

Then re-inject the themes into V63's rows and drop/recreate the tenant DB.
