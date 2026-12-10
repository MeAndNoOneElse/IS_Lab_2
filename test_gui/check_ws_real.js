const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext();
  
  // Страница 1: Список существ (будет обновляться через WebSocket)
  const page1 = await context.newPage();
  // Страница 2: Спецоперации (отсюда будем обменивать кольца)
  const page2 = await context.newPage();
  
  let passed = 0, failed = 0;
  function check(name, condition) {
    if (condition) { console.log(`  ✅ ${name}`); passed++; }
    else { console.log(`  ❌ ${name}`); failed++; }
  }

  // 1. Вход на обеих страницах
  console.log('\n=== 1. Вход на обеих страницах ===');
  await page1.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page1.fill('input[name="username"]', 'admin');
  await page1.fill('input[name="password"]', 'admin');
  await page1.click('button[type="submit"]');
  await page1.waitForTimeout(2000);
  check('Страница 1: вход успешен', page1.url().includes('/') && !page1.url().includes('/login'));

  await page2.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page2.fill('input[name="username"]', 'admin');
  await page2.fill('input[name="password"]', 'admin');
  await page2.click('button[type="submit"]');
  await page2.waitForTimeout(2000);
  check('Страница 2: вход успешен', page2.url().includes('/') && !page2.url().includes('/login'));

  // 2. Страница 1: открыть список существ
  console.log('\n=== 2. Страница 1: Список существ ===');
  await page1.goto('http://localhost:45629/bookcreatures', { waitUntil: 'networkidle', timeout: 15000 });
  await page1.waitForTimeout(2000);
  
  // Запомнить состояние колец до обмена
  const before15 = await page1.locator('#row-15 td:nth-child(11)').textContent();
  const before17 = await page1.locator('#row-17 td:nth-child(11)').textContent();
  console.log('  До обмена: id=15 ring_id=', before15.trim(), '| id=17 ring_id=', before17.trim());

  // 3. Страница 2: выполнить обмен кольцами
  console.log('\n=== 3. Страница 2: Обмен кольцами 15 <-> 17 ===');
  await page2.goto('http://localhost:45629/special', { waitUntil: 'networkidle', timeout: 15000 });
  await page2.fill('input[name="id1"]', '15');
  await page2.fill('input[name="id2"]', '17');
  await page2.click('button:has-text("Обменять кольца")');
  await page2.waitForTimeout(3000);
  
  const content2 = await page2.content();
  check('Страница 2: обмен успешен', content2.includes('Обмен кольцами выполнен успешно'));
  check('Страница 2: нет ошибки', !content2.includes('не найдено'));

  // 4. Страница 1: проверить обновилась ли таблица БЕЗ перезагрузки
  console.log('\n=== 4. Страница 1: Проверка автообновления таблицы ===');
  await page1.waitForTimeout(3000); // Дать время на WebSocket-событие
  
  // Сначала проверим URL не изменился (страница не перезагрузилась)
  const url1 = page1.url();
  check('Страница 1: URL не изменился (нет перезагрузки)', url1 === 'http://localhost:45629/bookcreatures');
  
  // Проверим содержимое таблицы
  const after15 = await page1.locator('#row-15 td:nth-child(11)').textContent();
  const after17 = await page1.locator('#row-17 td:nth-child(11)').textContent();
  console.log('  После обмена: id=15 ring_id=', after15.trim(), '| id=17 ring_id=', after17.trim());
  
  // Голлум (15) должен получить NULL (у Кентавра было NULL), Кентавр (17) должен получить 1 (у Голлума было 1)
  check('Таблица обновилась: id=15 получил ring_id=NULL (пусто)', after15.trim() === '');
  check('Таблица обновилась: id=17 получил ring_id=1', after17.trim() === '1');

  // 5. Вернуть кольца обратно
  console.log('\n=== 5. Вернуть кольца обратно ===');
  await page2.fill('input[name="id1"]', '15');
  await page2.fill('input[name="id2"]', '17');
  await page2.click('button:has-text("Обменять кольца")');
  await page2.waitForTimeout(3000);
  
  const content2b = await page2.content();
  check('Страница 2: возврат успешен', content2b.includes('Обмен кольцами выполнен успешно'));
  
  await page1.waitForTimeout(3000);
  const final15 = await page1.locator('#row-15 td:nth-child(11)').textContent();
  const final17 = await page1.locator('#row-17 td:nth-child(11)').textContent();
  console.log('  После возврата: id=15 ring_id=', final15.trim(), '| id=17 ring_id=', final17.trim());
  check('Таблица обновилась после возврата: id=15 NULL', final15.trim() === '');
  check('Таблица обновилась после возврата: id=17 = 1', final17.trim() === '1');

  await browser.close();
  console.log(`\n📊 Результат: ${passed} прошло, ${failed} не прошло`);
  process.exit(failed > 0 ? 1 : 0);
})();
