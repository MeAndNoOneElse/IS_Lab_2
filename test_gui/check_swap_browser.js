const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const page = await browser.newPage();
  let passed = 0, failed = 0;

  function check(name, condition) {
    if (condition) { console.log(`  ✅ ${name}`); passed++; }
    else { console.log(`  ❌ ${name}`); failed++; }
  }

  // 1. Вход как admin
  console.log('\n=== 1. Вход ===');
  await page.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page.fill('input[name="username"]', 'admin');
  await page.fill('input[name="password"]', 'admin');
  await page.click('button[type="submit"]');
  await page.waitForTimeout(2000);
  check('Вход успешен', page.url().includes('/') && !page.url().includes('/login'));

  // 2. Проверка состояния колец до обмена
  console.log('\n=== 2. Переход на страницу спецопераций ===');
  await page.goto('http://localhost:45629/special', { waitUntil: 'networkidle', timeout: 15000 });
  const contentBefore = await page.content();
  check('Страница спецопераций загружена', contentBefore.includes('Обменять кольца'));

  // 3. Обмен кольцами 15 <-> 17 через форму браузера
  console.log('\n=== 3. Обмен кольцами через форму ===');
  await page.fill('input[name="id1"]', '15');
  await page.fill('input[name="id2"]', '17');
  await page.click('button:has-text("Обменять кольца")');
  await page.waitForTimeout(3000);
  
  const contentAfter = await page.content();
  const urlAfter = await page.url();
  console.log('URL после:', urlAfter);
  
  check('Результат показывает успех', contentAfter.includes('Обмен кольцами выполнен успешно'));
  check('Нет ошибки', !contentAfter.includes('не найдено') && !contentAfter.includes('Ошибка'));

  // 4. Проверка что в БД realmente изменилось - через curl
  console.log('\n=== 4. Проверка БД через curl ===');
  const { execSync } = require('child_process');
  const result = execSync("PGPASSWORD=1vmY19of1acZQJli psql -h localhost -U s465029 -d studs -t -c \"SELECT id, name, ring_id FROM s465029.book_creature WHERE id IN (15, 17) ORDER BY id;\"", {encoding: 'utf-8'});
  console.log('БД после обмена:', result.trim());
  const ring17 = result.includes('17 | Кентавр |       2');
  const ring15 = result.includes('15 | Голлум  |       2');
  check('Кентавр (id=17) имеет ring_id=2', ring17);
  check('Голлум (id=15) имеет ring_id=2', ring15);

  // 5. Тест с несуществующим id
  console.log('\n=== 6. Тест с несуществующим id=99999 ===');
  await page.fill('input[name="id1"]', '15');
  await page.fill('input[name="id2"]', '99999');
  await page.click('button:has-text("Обменять кольца")');
  await page.waitForTimeout(3000);
  const contentErr = await page.content();
  check('Ошибка при несуществующем id', contentErr.includes('не найдено'));

  // 6. Возвращаем кольца обратно
  console.log('\n=== 7. Возвращаем кольца обратно ===');
  await page.fill('input[name="id1"]', '15');
  await page.fill('input[name="id2"]', '17');
  await page.click('button:has-text("Обменять кольца")');
  await page.waitForTimeout(3000);
  const contentBack = await page.content();
  check('Второй обмен успешен', contentBack.includes('Обмен кольцами выполнен успешно'));

  await browser.close();
  console.log(`\n📊 Результат: ${passed} прошло, ${failed} не прошло`);
  process.exit(failed > 0 ? 1 : 0);
})();
