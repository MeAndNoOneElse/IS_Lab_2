const { chromium } = require('playwright');
const { execSync } = require('child_process');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const page = await browser.newPage();
  let passed = 0, failed = 0;

  function check(name, condition) {
    if (condition) { console.log(`  ✅ ${name}`); passed++; }
    else { console.log(`  ❌ ${name}`); failed++; }
  }

  // Вход как admin
  await page.goto('http://localhost:45629/login', { waitUntil: 'networkidle', timeout: 15000 });
  await page.fill('input[name="username"]', 'admin');
  await page.fill('input[name="password"]', 'admin');
  await page.click('button[type="submit"]');
  await page.waitForTimeout(2000);

  // Состояние в БД до
  const getDbState = () => execSync("PGPASSWORD=1vmY19of1acZQJli psql -h localhost -U s465029 -d studs -t -c \"SELECT id, ring_id FROM s465029.book_creature WHERE id IN (15, 17) ORDER BY id;\"", {encoding: 'utf-8'}).trim();
  console.log('БД до:', getDbState());

  // Обмен через браузер
  await page.goto('http://localhost:45629/special', { waitUntil: 'networkidle', timeout: 15000 });
  await page.fill('input[name="id1"]', '15');
  await page.fill('input[name="id2"]', '17');
  await page.click('button:has-text("Обменять кольца")');
  await page.waitForTimeout(3000);

  const content = await page.content();
  check('Обмен успешен', content.includes('Обмен кольцами выполнен успешно'));
  check('Нет ошибки', !content.includes('не найдено'));

  const dbAfter = getDbState();
  console.log('БД после:', dbAfter);
  check('Кольца обменялись в БД', dbResult = dbResult || (dbAfter.includes('15 |       1') && dbAfter.includes('17 |        ')));

  // Возвращаем обратно
  await page.fill('input[name="id1"]', '15');
  await page.fill('input[name="id2"]', '17');
  await page.click('button:has-text("Обменять кольца")');
  await page.waitForTimeout(3000);

  const dbFinal = getDbState();
  console.log('БД после возврата:', dbFinal);
  check('Кольца возвращены', dbFinal.includes('15 |        ') && dbFinal.includes('17 |       1'));

  await browser.close();
  console.log(`\n📊 Результат: ${passed} прошло, ${failed} не прошло`);
  process.exit(failed > 0 ? 1 : 0);
})();
