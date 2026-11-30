# Atheris — Controls, Returns & Findings: Tasks, Emails & E2E Test Guide

Applies to the **tenant** app (`atheris_tenant`, backend :9091, frontend :5174, shared DTOs in `atheris-compliance-common`).
Intel (:9090 / :5173) only feeds the toolkit and reviews uploads — it has no part in these workflows.

Everything below is driven by a single loop:
**a request link is emailed to a responsible person → they submit evidence → a reviewer accepts or requests changes → the outcome drives compliance, risk and the next reminder.**

Emails are rendered by one choke point, `EmailService` (`shared/email/EmailService.java`): plain-text + a branded HTML part whose only call-to-action is the **"Open in Verity" button → the link**. The raw URL is no longer appended to the body (removed), and no notification template embeds a URL.

---

## 0. Environment & how to run

| Thing | Value |
|---|---|
| Tenant backend | `:9091` (`mvn spring-boot:run -pl atheris-compliance-tenant-backend -am`), DB `atheris_tenant` |
| Tenant frontend | `:5174` (`npm run dev`) |
| Intel backend / frontend | `:9090` / `:5173` (toolkit + uploads only) |
| Mail catcher | **Mailpit** — UI `http://localhost:8025`, SMTP `localhost:1025` |
| Logs | `$TMPDIR/opencode/{intel,tenant}-{out,err}.log` |
| Login (dev, LDAP) | `cco@atheris.test` (CCO), `analyst@atheris.test` (ANALYST) — password `Passw0rd!`; break-glass local `super@atheris.test` (TENANT_ADMIN) |

**Onboarding is done by the tooling** (`.opencode/skills/tenant-onboarding/scripts/onboard.sh`) — intel license → tenant activate → institution → users → regulators → toolkit-regulators → smtp → confirm → seed → bulk-import stakeholders. After it finishes: `GET /api/v1/onboarding/seed-status` should report `seeded`, and `err.log` empty.

**Dev SMTP**: point Settings → Email/SMTP at `localhost:1025` (Mailpit). Every email below then lands in Mailpit — open `http://localhost:8025` to read it and click the button.

---

## 1. The Active/Inactive lifecycle (why some things look empty)

Seeded toolkit rows land **Inactive** so a tenant opts in to what applies:

- **Obligations** — `obligations.active` (default true; toolkit seed sets false).
- **Controls** — `controls.status` = `Active` / `Inactive` (toolkit seed Inactive).
- **Returns** — `regulatory_returns.status` = `Active` / `Inactive` (toolkit seed Inactive).

Effects:
- **Registers show both** (with an **Inactive** verdict in the Compliance/State/Status column) and a **Status (Active/Inactive/All)** filter.
- **Compliance verdicts, risk, coverage, dashboards, metrics and the Task Centre count active items only.** An inactive control gets **no test task**; an inactive return materialises **no filing periods**.
- **KPI strips**: Total shows everything with an `N active · M inactive` caption + an Active/Inactive breakdown dropdown (drill sets the Status filter); the other cards are active-only.
- Activate via the row checkbox + **Activate/Deactivate** bulk buttons, or the **Activate/Deactivate** button on a control's detail header. Bulk dialog offers **"Selected rows (N)"** vs **"All matching current filters (M)"**.

> Practical: after a fresh onboarding almost everything is Inactive, so the Task Centre and dashboards are quiet until you activate a few controls/returns/obligations.

---

## 2. Task Centre (`/tasks`) — the analyst's work queue

Derived, read-only queue over returns/controls/findings/obligations. A row is one actionable item; every item has a `category`, `priority`, `dueDate` + `daysRemaining`, `responsiblePerson`, and an `actionType` with a `linkPath`.

**Filters**: `assignee = me | all` (**ANALYST sees org-wide only**; CCO gets a My work / Whole organisation toggle defaulting to My work), `category`, `priority`, `q`. Sidebar badge = org-wide backlog (60 s poll).

### Return categories
| Category | Meaning | Action |
|---|---|---|
| `RETURN_OVERDUE` / `RETURN_ESCALATED` | open period past due / escalated | OPEN → `/returns/{id}` |
| `RETURN_START_READY` / `RETURN_DUE_SOON` | within the policy lead window | START (Not Started → Data Gathering) |
| `RETURN_DATA_REVIEW` | responsible person submitted data, awaiting the analyst | SUBMIT → review `?review=data` |
| `RETURN_REPORT_REVIEW` | draft report submitted, awaiting the CCO | SUBMIT → review `?review=report` |

### Control categories
| Category | Meaning | Action |
|---|---|---|
| `CONTROL_TEST_OVERDUE` / `CONTROL_TEST_DUE` | open `control_tasks` within the control's own cadence horizon (`ControlSchedule`) | OPEN / ASSIGN → `/controls?controlId=` |
| `CONTROL_TEST_AWAITING_REVIEW` | a recorded test awaits accept/reject (`reviewStatus = Pending`) | OPEN → `/controls/tests/{testId}/review` |
| `CONTROL_TEST_FAILED` | latest accepted test Failed/Partial | OPEN |
| `CONTROL_TEST_ASSIGN` | control has no tester | ASSIGN (pick a tester) |

### Finding categories
| Category | Meaning | Action |
|---|---|---|
| `FINDING_OVERDUE` / `FINDING_DUE_SOON` | remediation deadline passed / near | OPEN → `/findings?findingId=` |
| `FINDING_AWAITING_REVIEW` | remediation submitted, awaiting sign-off | OPEN |
| `FINDING_GAP_UNRESOLVED` | Gap finding whose obligation still has no control | OPEN |
| `FINDING_UNASSIGNED` | no remediation owner | ASSIGN |

### Obligation category
| Category | Meaning |
|---|---|
| `OBLIGATION_NO_CONTROL` | active obligation with a requirement that has no control (a coverage gap) |

**`actionType`**: `START` (start a filing), `SUBMIT` (open the review), `ASSIGN` (pick a person), `OPEN` (deep-link). **Detail buttons** on the item pages (`View task`) query `/tasks/center?subjectType=&subjectId=`.

---

## 3. Escalation & reminders (one engine, three subjects)

`EscalationEngine.tick()` runs every 5 min and, per subject, fires **APPROACHING → REMINDER (repeats) → OVERDUE (ladder levels)**, once each (fire-once ledger), with `{{placeholder}}` templates from **Settings → Notifications / Email Templates**.

A **policy** holds: `reminderStartValue/Unit` (the "Remind before" window start), `reminderRepeatValue/Unit` ("Remind after every"), `sendLink`, and a **ladder** of levels (target = ASSIGNEE / MANAGER / PERSON / ROLE / UNIT_HEAD / DEPT_HEAD; `afterValue/Unit`). The engine resolves a target per level (with a CCO fallback) and **Cc's the owner** (+ responsible people).

Subject specifics:
- **Returns** — default RETURN policy (remind 10 d before, repeat 2 d, sendLink); filing ladders are seeded per frequency (e.g. MONTHLY 10/2, QUARTERLY 15/3, ANNUAL 30/7; DAILY 12 h/12 h). A filing **freezes** its ladder at creation; editing the return re-pins untouched filings. A filing awaiting review stops chasing the submitter.
- **Controls** — default CONTROL policy per frequency scope; a control with **no tester** is skipped.
- **Findings** — FINDING policies scoped by severity (Standard 7/2, Critical 3/1, High 5/2); assignee = the remediation owner.

**Recipients**: pre-due/reminder → the responsible person(s)/assignee; overdue → the ladder-level target. **Cc**: the owner, the responsible people, plus the **risk owner + department head** for controls/findings, plus the **compliance-team** address (`tenant_compliance_settings.compliance_team_email`).

---

## 4. The email matrix

All mails use the branded HTML (button = the link) + plain text. `BASE_URL` must be set (dev: `http://localhost:5174`) so the button points at your instance.

### Returns (`return.filing.*`)
| Key | Trigger | To | Cc | Button → |
|---|---|---|---|---|
| `request` | "Send link" / Start | responsible person(s) | owner | public `/return-upload/{token}` |
| `approaching`, `reminder`, `overdue` | escalation engine | responsible / level target | owner + responsible | public filing link (if policy sendLink) |
| `due_today` | due date is today | assignee | owner | filing link |
| `data_review` | data submitted at Data Gathering | stage-owner analyst | owner | internal `?review=data` |
| `data_receipt` | after submit | the submitter | — | — |
| `report_review` | draft submitted (Draft→Review) | role **CCO** | owner | internal `?review=report` |
| `changes_requested` | reviewer rejects | role **ANALYST** | owner | the filing |

### Controls (`control.test.*`)
| Key | Trigger | To | Cc | Button → |
|---|---|---|---|---|
| `request` | "Send test link" | tester | owner + actor | public `/control-test/{token}` |
| `approaching`, `reminder`, `overdue`, `due_today` | escalation engine | assignee (tester) | owner | test link |
| `data_review` | a test is recorded | ANALYST / CCO / CONTROL_TEST_REVIEWER | owner | internal `/controls/tests/{testId}/review` |
| `data_receipt` | after submit | tester | — | — |
| `accepted` / `changes_requested` | reviewer decision | tester | — | — |

### Findings (`finding.remediation.*`)
| Key | Trigger | To | Cc | Button → |
|---|---|---|---|---|
| `raised` | finding raised (auto or manual) | remediation owner (public) | risk owner + dept head | public `/remediate/{token}` |
| `approaching`, `reminder`, `overdue` | escalation engine | remediation owner | owner | remediation link |
| `submitted` | owner submits remediation | ANALYST / CCO / FINDINGS_REVIEW | owner | internal review |
| `receipt` | after submit | submitter | — | — |
| `changes_requested` | reviewer rejects | submitter | owner | re-issued `/remediate/{token}` |

Public pages (no login): `/return-upload/{token}`, `/control-test/{token}`, `/remediate/{token}`, `/department/{id}/{token}`, `/unit/{id}/{token}`.

---

## 5. E2E test runbook

Prereqs: backends up, tenant onboarded, Settings → SMTP = Mailpit, a few items **activated**, `BASE_URL=http://localhost:5174`. Open Mailpit at `http://localhost:8025`.

### A. Controls testing loop
1. **Activate** a control (Controls register → row checkbox → Activate, or open it → Activate). A test task now exists.
2. Open the control → **Assign tester** (or set it in Edit) → **Send test link**. → Mailpit gets `control.test.request`, **To** = tester, button → `/control-test/{token}`.
3. Open the button (public page) → record a result (Passed/Failed/Partial) + notes + **evidence title + file** (required). → reviewer mail `control.test.data_review` (To = analyst/CCO).
4. As `cco@`/`analyst@`, open `/controls/tests/{testId}/review` → **Accept** (or Request changes). → tester gets `control.test.accepted` / `changes_requested`.
5. **Verify**: accepted Passed → control state Effective, linked obligation requirement → Compliant (residual risk drops); Failed → finding auto-raised + `CONTROL_TEST_FAILED` task + `finding.remediation.raised` mail.

### B. Return filing loop (periodic)
1. **Activate** a return. Its filing period now materialises (periods only build for Active returns).
2. Return detail → **Send link** → Mailpit `return.filing.request`, To = responsible person(s), button → `/return-upload/{token}`.
3. Optionally **Start filing** (Not Started → Data Gathering) → `return.filing.approaching`-style reminder with the link.
4. Public link → submit **filing data** (file + title). → `return.filing.data_review` to the analyst.
5. Analyst: `?review=data` → **Accept** (→ Draft) or **Reject** (re-sends a link).
6. Draft: **Submit report** (multipart, ≥1 file) → `return.filing.report_review` to **CCO**.
7. CCO: `?review=report` → **Accept** → filing **Completed** (Submitted/Late by due date) and the next period is created; or **Reject** → `return.filing.changes_requested`.
8. After completion, add **Proof of filing** (`POST /returns/instances/{id}/proof-of-filing`) → appears in Evidence Vault.
9. **Verify**: register filing-status chip + Tasks `RETURN_*` categories; obligation Compliance updates.

### C. Return filing loop (event-driven)
Same, except there is no period until the event: use **Record event** (`POST /returns/{returnId}/events`) or the public event-upload link; the filing then follows the same review gates.

### D. Findings remediation loop
1. Raise a finding (Tests → auto-raise, or Findings → Raise; Gap findings link an obligation, Control-Failure findings link a control).
2. `finding.remediation.raised` → **To** = remediation owner (works with no account), button → `/remediate/{token}`.
3. Public page → submit **remediation evidence** (file + title required) → `finding.remediation.submitted` to reviewers.
4. Reviewer: `/findings?findingId=` → **Accept** (finding Closed; residual risk re-evaluated) or **Reject** → `finding.remediation.changes_requested`.

### E. Reminders / escalation / Tasks
- Subscribe the responsible person's mail; set a policy with a short "Remind before" and repeat.
- Wait a tick (5 min) or trigger by moving a due date near; confirm APPROACHING → REMINDER → OVERDUE mails (single fire each) with correct To/Cc.
- Open `/tasks`, `?assignee=all`, and tick through Controls/Returns/Findings/Obligations tabs; use **Start / Assign** and the per-row **View …** deep links.

### Verification checklist
- [ ] Mailpit shows one mail per trigger; the button (not a naked URL) is the only link.
- [ ] Reviewer gates enforce maker–checker (submitting analyst can't self-accept unless ANALYST; CCO/TENANT_ADMIN/reviewer roles can't approve their own submission).
- [ ] Accept drives compliance (obligation requirement state) and risk (residual); Reject re-opens a task and re-issues the link.
- [ ] Inactive items produce no tasks/periods/mails; activating produces them.
- [ ] `err.log` empty; API errors carry plain messages (401 = unauthorized, 403 = forbidden, 409 = gate).

---

## 6. Gotchas
- **Emails need SMTP + `BASE_URL`.** No SMTP → nothing arrives (Outcome `DISABLED`). `BASE_URL` wrong → the button goes to the wrong host.
- **Nothing is due on day one.** Seeded returns have due rules from the toolkit wording; some show "Due date needed" until a CCO sets the rule (Edit schedule).
- **One open filing period per return**; the successor is created only when the CCO accepts.
- **Control links are one-directional** (obligation → control). Editing a requirement's controls is done on the obligation/requirement, not the control.
- **Escalation fires once per (subject, trigger, level)** — re-testing needs a fresh subject or a dropped ledger.
- **Inactive by default**: if a workflow looks dead, check the item is Active.
