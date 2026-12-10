const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext();
  
  const page1 = await context.newPage(); // Список существ
  const page2 = await context.newPage(); // Спецоперации
  
  const wsLogs = [];
  page1.on('console', msg => {
    if (msg.text().includes('WS') || msg.text().includes('websocket') || msg.text().includes('NS_ERROR') || msg.text().includes('MIME')) {
      wsLogs.push(`${msg.type()}: ${msg.text()}`);
    }
  });
  
  let passed = 0, failed = 0;
  function check(name, condition) {
    if (condition) { console.log(`  ✅ ${name}`); passed++; }
    else { console.log(`  ❌ ${name}`); failed++; }
  }

  // 1. Вход на обеих страницах
  console.log('\n=== 1. Вход ===');
  await page1.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page1.fill('input[name="username"]', 'admin');
  await page1.fill('input[name="password"]', 'admin');
  await page1.click('button[type="submit"]');
  await page1.waitForTimeout(2000);
  check('Страница 1: вход', page1.url().includes('/') && !page1.url().includes('/login'));

  await page2.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page2.fill('input[name="username"]', 'admin');
  await page2.fill('input[name="password"]', 'admin');
  await page2.click('button[type="submit"]');
  await page2.waitForTimeout(2000);
  check('Страница 2: вход', page2.url().includes('/') && !page2.url().includes('/login'));

  // 2. Страница 1: Список существ
  console.log('\n=== 2. Страница 1: Список существ ===');
  await page1.goto('http://localhost:45629/bookcreatures', { waitUntil: 'networkidle', timeout: 15000 });
  await page1.waitForTimeout(2000);
  
  const rows1 = await page1.locator('#creatures-table tbody tr').all();
  console.log(`  Строк: ${rows1.length}`);
  for (const row of rows1.slice(0, 5)) {
    const cells = await row.locator('td').all();
    const id = (await cells[0].textContent()).trim();
    const name = (await cells[1].textContent()).trim();
    const ringCell = cells[9];
    const ring = ringCell ? (await ringCell.textContent()).trim() : '';
    console.log(`  id=${id}, name=${name}, ring='${ring}'`);
  }

  // Найти существа для обмена
  let targetId1 = null, targetId2 = null;
  for (const row of rows1) {
    const cells = await row.locator('td').all();
    const id = (await cells[0].textContent()).trim();
    const ringCell = cells[9];
    const ring = ringCell ? (await ringCell.textContent()).trim() : '';
    if (ring === '' && !targetId1) targetId1 = id;
    if (ring !== '' && !targetId2) targetId2 = id;
  }
  console.log(`  id1=${targetId1} (пусто), id2=${targetId2} (не пусто)`);

  if (!targetId1 || !targetId2) {
    console.log('  Не найдены подходящие существа');
    await browser.close();
    return;
  }

  // 3. Страница 2: Обмен кольцами
  console.log('\n=== 3. Страница 2: Обмен ===');
  await page2.goto('http://localhost:45629/special', { waitUntil: 'networkidle', timeout: 15000 });
  await page2.fill('input[name="id1"]', targetId1);
  await page2.fill('input[name="id2"]', targetId2);
  await page2.click('button:has-text("Обменять кольца")');
  await page2.waitForTimeout(3000);
  
  const content2 = await page2.content();
  check('Обмен успешен', content2.includes('Обмен кольцами выполнен успешно'));
  check('Нет ошибки', !content2.includes('не найдено'));

  // 4. Страница 1: Проверка автообновления
  console.log('\n=== 4. Страница 1: Автообновление таблицы ===');
  await page1.waitForTimeout(3000);
  
  const url1 = page1.url();
  check('URL не изменился (нет перезагрузки)', url1 === 'http://localhost:45629/bookcreatures');
  
  const rows1b = await page1.locator('#creatures-table tbody tr').all();
  let found1 = false, found2 = false;
  let ring1After = '', ring2After = '';
  for (const row of rows1b) {
    const cells = await row.locator('td').all();
    const id = (await cells[0].textContent()).trim();
    const ringCell = cells[9];
    const ring = ringCell ? (await ringCell.textContent()).trim() : '';
    if (id === targetId1) { found1 = true; ring1After = ring; console.log(`  id=${id} теперь ring='${ring}'`); }
    if (id === targetId2) { found2 = true; ring2After = ring; console.log(`  id=${id} теперь ring='${ring}'`); }
  }

  // 5. WebSocket логи
  console.log('\n=== WebSocket логи ===');
  wsLogs.forEach(l => console.log(l));
  if (wsLogs.length === 0) console.log('  (нет)');

  // 6. Вернуть обратно
  console.log('\n=== 5. Возврат кольц ===');
  await page2.fill('input[name="id1"]', targetId1);
  await page2.fill('input[name="id2"]', targetId2);
  await page2.click('button:has-text("Обменять кольца")');
  await page2.waitForTimeout(3000);
  
  const content2b = await page2.content();
  check('Возврат успешен', content2b.includes('Обмен кольцами выполнен успешно'));
  
  await page1.waitForTimeout(3000);
  const rows1c = await page1.locator('#creatures-table tbody tr').all();
  for (const row of rows1c) {
    const cells = await row.locator('td').all();
    const id = (await cells[0].textContent()).trim();
    const ringCell = cells[9];
    const ring = ringCell ? (await ringCell.textContent()).trim() : '';
    if (id === targetId1) console.log(`  id=${id} после возврата: ring='${ring}'`);
    if (id === targetId2) console.log(`  id=${id} после возврата: ring='${ring}'`);
  }

  await browser.close();
  console.log(`\n📊 Результат: ${passed} прошло, ${failed} не прошло`);
  process.exit(failed > 0 ? 1 : 0);
})();
