const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: false }); // Видимый браузер для отладки
  const context = await browser.newContext();
  const page = await context.newPage();
  
  // Собираем консольные логи
  const logs = [];
  page.on('console', msg => logs.push(`${msg.type()}: ${msg.text()}`));
  
  // Вход
  await page.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page.fill('input[name="username"]', 'admin');
  await page.fill('input[name="password"]', 'admin');
  await page.click('button[type="submit"]');
  await page.waitForTimeout(2000);

  // Переход на список существ
  await page.goto('http://localhost:45629/bookcreatures', { waitUntil: 'networkidle', timeout: 15000 });
  await page.waitForTimeout(2000);

  console.log('=== Консольные логи после загрузки ===');
  logs.slice(-20).forEach(l => console.log(l));

  // Показать содержимое таблицы
  const rows = await page.locator('#creatures-table tbody tr').all();
  console.log(`\nКоличество строк в таблице: ${rows.length}`);
  
  for (const row of rows.slice(0, 5)) {
    const cells = await row.locator('td').all();
    const cellTexts = [];
    for (const cell of cells) {
      cellTexts.push(await cell.textContent());
    }
    console.log('Строка:', cellTexts.join(' | '));
  }

  // Показать последние логи WebSocket
  console.log('\n=== WebSocket логи ===');
  logs.filter(l => l.includes('WS') || l.includes('websocket')).forEach(l => console.log(l));

  await browser.close();
})();
