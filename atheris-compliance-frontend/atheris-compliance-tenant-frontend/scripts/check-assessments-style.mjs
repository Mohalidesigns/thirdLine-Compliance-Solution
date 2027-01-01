import { chromium } from 'playwright';

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
const errors = [];
page.on('pageerror', (e) => errors.push('PAGEERROR: ' + e.message));
page.on('console', (m) => { if (m.type() === 'error' && !/401/.test(m.text())) errors.push('CONSOLE: ' + m.text()); });

await page.goto('http://localhost:5174/login', { waitUntil: 'domcontentloaded' });
await page.getByRole('textbox', { name: /email address/i }).fill('super@atheris.test');
await page.locator('input[type="password"]').fill('Passw0rd!');
await page.getByRole('button', { name: /sign in|login/i }).click();
await page.waitForURL('**/dashboard**', { timeout: 30000 });

async function probe(url, label) {
  await page.goto(url, { waitUntil: 'networkidle' });
  await page.waitForTimeout(800);
  const btn = page.getByRole('button').filter({ hasText: /new question|add|new|create|start assessment/i }).first();
  const hasBtn = await btn.count();
  let btnStyles = null;
  if (hasBtn) {
    btnStyles = await btn.evaluate((el) => {
      const c = getComputedStyle(el);
      return { radius: c.borderRadius, padding: c.padding, shadow: c.boxShadow, bg: c.backgroundColor, font: c.fontFamily };
    });
  }
  const heading = page.locator('h1,h2,h3,h4,h5,h6').first();
  const headingFont = await heading.evaluate((el) => getComputedStyle(el).fontFamily).catch(() => null);
  console.log(`\n[${label}] ${url}`);
  console.log('  heading fontFamily:', headingFont);
  console.log('  button styles:', JSON.stringify(btnStyles));
  return btnStyles;
}

const assessments = await probe('http://localhost:5174/assessments?tab=templates', 'ASSESSMENTS (legacy)');
await page.screenshot({ path: '/tmp/assessments-styled.png', fullPage: false });

const obligations = await probe('http://localhost:5174/obligations', 'OBLIGATIONS (thirdline, control)');
await page.screenshot({ path: '/tmp/obligations-styled.png', fullPage: false });

console.log('\n--- verdict ---');
console.log('assessments button shadow (expect NOT "none"):', assessments?.shadow);
console.log('obligations button shadow (expect "none"):', obligations?.shadow);
console.log('console errors:', errors.length ? errors : 'none');

await browser.close();
