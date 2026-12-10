const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const page = await browser.newPage();
  
  const logs = [];
  page.on('console', msg => logs.push(`${msg.type()}: ${msg.text()}`));
  
  // Вход
  await page.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page.fill('input[name="username"]', 'admin');
  await page.fill('input[name="password"]', 'admin');
  await page.click('button[type="submit"]');
  await page.waitForTimeout(2000);

  // Перейти на страницу списка существ
  await page.goto('http://localhost:45629/bookcreatures', { waitUntil: 'networkidle', timeout: 15000 });
  await page.waitForTimeout(2000);

  // Показать текущее состояние таблицы
  const rows = await page.locator('#creatures-table tbody tr').all();
  console.log('Текущая таблица:');
  for (const row of rows) {
    const cells = await row.locator('td').all();
    const id = (await cells[0].textContent()).trim();
    const name = (await cells[1].textContent()).trim();
    const ringCell = cells[9];
    const ring = ringCell ? (await ringCell.textContent()).trim() : '';
    console.log(`  id=${id}, name=${name}, ring='${ring}'`);
  }

  // Сделать обмен через fetch прямо в браузере
  console.log('\n=== Делаем обмен через fetch в браузере ===');
  const fetchResult = await page.evaluate(async () => {
    const response = await fetch('/special/swap-rings', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body: 'id1=2&id2=13',
      credentials: 'same-origin'
    });
    return { status: response.status, text: await response.text() };
  });
  console.log('Ответ сервера:', fetchResult.status, fetchResult.text.substring(0, 200));

  await page.waitForTimeout(3000);

  // Проверить таблицу после обмена
  console.log('\n=== Таблица после обмена ===');
  const rows2 = await page.locator('#creatures-table tbody tr').all();
  for (const row of rows2) {
    const cells = await row.locator('td').all();
    const id = (await cells[0].textContent()).trim();
    const name = (await cells[1].textContent()).trim();
    const ringCell = cells[9];
    const ring = ringCell ? (await ringCell.textContent()).trim() : '';
    if (id === '2' || id === '13') {
      console.log(`  id=${id}, name=${name}, ring='${ring}'`);
    }
  }

  // Показать консольные логи
  console.log('\n=== Консоль ===');
  logs.slice(-10).forEach(l => console.log(l));

  await browser.close();
})();
