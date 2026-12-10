const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const page = await browser.newPage();

  try {
    console.log('Opening http://localhost:45629/bookcreatures ...');
    const response = await page.goto('http://localhost:45629/bookcreatures', { waitUntil: 'networkidle', timeout: 15000 });
    console.log('Status:', response.status());
    console.log('URL:', page.url());
    console.log('Title:', await page.title());

    const html = await page.content();
    console.log('HTML length:', html.length);
    console.log('--- First 3000 chars ---');
    console.log(html.substring(0, 3000));

    const links = await page.locator('a').all();
    console.log('--- Links found:', links.length, '---');
    for (const link of links) {
      const text = await link.innerText();
      const href = await link.getAttribute('href');
      if (text.trim()) console.log(`  "${text.trim()}" -> ${href}`);
    }

  } catch (e) {
    console.error('Error:', e.message);
  } finally {
    await browser.close();
  }
})();
