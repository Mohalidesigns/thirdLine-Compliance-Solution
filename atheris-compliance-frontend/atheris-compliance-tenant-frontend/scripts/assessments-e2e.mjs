import { chromium } from 'playwright';

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
const errors = [];
page.on('pageerror', (error) => errors.push(error.message));
page.on('console', (message) => {
  if (message.type() === 'error' && !/401 \(Unauthorized\)/.test(message.text())) errors.push(message.text());
});

await page.goto('http://localhost:5174/login', { waitUntil: 'domcontentloaded' });
await page.getByRole('textbox', { name: /email address/i }).fill('super@atheris.test');
await page.locator('input[type="password"]').fill('Passw0rd!');
await page.getByRole('button', { name: /sign in|login/i }).click();
await page.waitForURL('**/dashboard**', { timeout: 30000 });
await page.goto('http://localhost:5174/assessments?tab=questions', { waitUntil: 'networkidle' });
const questionnaireResponse = await page.waitForResponse((response) =>
  response.url().includes('/api/v1/assessment-questions') && response.status() === 200).catch(() => null);
const questionnaire = questionnaireResponse ? await questionnaireResponse.json() : await page.evaluate(async () => {
  const response = await fetch('/api/v1/assessment-questions?size=25');
  return response.json();
});
const questionnaireFromUi = await page.getByText(/\d+ questions/).first().innerText().catch(() => '0 questions');
const questionsCount = Number(questionnaireFromUi.match(/\d+/)?.[0] || questionnaire.totalElements || questionnaire.content?.length || 0);

if (await page.getByPlaceholder(/search question text or code/i).count()) {
  await page.getByPlaceholder(/search question text or code/i).fill('Are user access rights reviewed periodically');
  await page.getByText(/Are user access rights reviewed periodically by authorised business or system owners/i).first().waitFor();
}
await page.goto('http://localhost:5174/assessments?tab=templates', { waitUntil: 'networkidle' });
const templateSummaryText = await page.getByText(/\d+ templates/).first().innerText().catch(() => '0 templates');
const templateCount = Number(templateSummaryText.match(/\d+/)?.[0] || 0);
const copyButtons = await page.getByRole('button', { name: /^copy$/i }).count();
const requestApprovalButtons = await page.getByRole('button', { name: /request cco approval/i }).count();
const adoptButtons = await page.getByRole('button', { name: /^adopt$/i }).count();
const availableCells = await page.getByText(/^Available$/).count();
const oldStatusCells = await page.locator('tbody').getByText(/^(Draft|Pending approval|Approved)$/).count();
await page.getByText(/\d+ templates/).first().waitFor();
const firstTemplateRow = page.locator('tbody tr').first();
if (await firstTemplateRow.count()) {
  await firstTemplateRow.click();
  await page.waitForURL('**/assessments/templates/**', { timeout: 15000 }).catch(() => null);
}
const templateDetailVisible = /\/assessments\/templates\//.test(page.url());
let editTemplateButton = 0;
let questionColumn = 0;
let typeColumn = 0;
if (templateDetailVisible) {
  await page.getByRole('button', { name: /edit template/i }).first().waitFor({ timeout: 15000 }).catch(() => null);
  await page.getByRole('columnheader', { name: /^question$/i }).first().waitFor({ timeout: 15000 }).catch(() => null);
  editTemplateButton = await page.getByRole('button', { name: /edit template/i }).count();
  questionColumn = await page.getByRole('columnheader', { name: /^question$/i }).count();
  typeColumn = await page.getByRole('columnheader', { name: /^type$/i }).count();
}
await page.goto('http://localhost:5174/assessments?tab=assessments', { waitUntil: 'networkidle' });
const startAssessment = page.getByRole('button', { name: /start assessment/i });
await startAssessment.waitFor();
await startAssessment.click();
await page.getByLabel(/adopted template/i).waitFor();
const selectTemplateHelper = page.getByText(/only CCO-approved \(adopted\) templates can be used/i);
await selectTemplateHelper.waitFor();
const startDialogVisible = await selectTemplateHelper.isVisible();
await page.getByRole('button', { name: /cancel/i }).click();
await page.getByRole('button', { name: 'History' }).click();

console.log(JSON.stringify({
  questionsVisibleOnFirstPage: questionnaire.content?.length,
  questionnaireTotal: questionsCount,
  templateCount,
  copyButtons,
  requestApprovalButtons,
  adoptButtons,
  availableCells,
  oldStatusCells,
  templateDetailVisible,
  editTemplateButton,
  questionColumn,
  typeColumn,
  startAssessmentDialogVisible: startDialogVisible,
  consoleErrors: errors,
}, null, 2));

if (questionsCount < 124 || templateCount !== 20 || copyButtons || requestApprovalButtons || oldStatusCells || !templateDetailVisible || !editTemplateButton || !questionColumn || !typeColumn || errors.length) process.exitCode = 1;
await browser.close();
