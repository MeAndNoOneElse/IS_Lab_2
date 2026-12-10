const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext();
  
  const page1 = await context.newPage(); // Список существ
  const page2 = await context.newPage(); // Спецоперации
  
  const logs1 = [];
  page1.on('console', msg => logs1.push(`${msg.type()}: ${msg.text()}`));
  
  // Вход на обеих страницах
  await page1.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page1.fill('input[name="username"]', 'admin');
  await page1.fill('input[name="password"]', 'admin');
  await page1.click('button[type="submit"]');
  await page1.waitForTimeout(2000);

  await page2.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page2.fill('input[name="username"]', 'admin');
  await page2.fill('input[name="password"]', 'admin');
  await page2.click('button[type="submit"]');
  await page2.waitForTimeout(2000);

  // Страница 1: Список существ - найти id=15 и 17
  await page1.goto('http://localhost:45629/bookcreatures', { waitUntil: 'networkidle', timeout: 15000 });
  await page1.waitForTimeout(2000);

  // Проверить все строки в таблице
  const rows = await page1.locator('#creatures-table tbody tr').all();
  console.log(`Всего строк на странице 1: ${rows.length}`);
  for (const row of rows) {
    const cells = await row.locator('td').all();
    const id = await cells[0].textContent();
    const name = await cells[1].textContent();
    const ring = await cells[9].textContent();
    console.log(`  id=${id.trim()}, name=${name.trim()}, ring=${ring.trim()}`);
  }

  // Показать логи WebSocket
  console.log('\n=== WebSocket логи на странице 1 ===');
  logs1.filter(l => l.includes('WS')).forEach(l => console.log(l));

  await browser.close();
})();
