import { test, expect } from '@playwright/test';

const api = process.env['NOVA_E2E_API_ROOT'];

test.beforeEach(() => {
  if (process.env['NOVA_ISOLATED_TEST_DATABASE'] !== 'true' || !api ||
      !/^http:\/\/127\.0\.0\.1:\d+\/api\/v1$/.test(api)) {
    throw new Error('Run through scripts/test_browser_isolated.sh with a disposable database.');
  }
});

test('wishlist saves and removes through the UI and persists on reload', async ({ page, request }) => {
  const registration = await request.post(api + '/auth/register', {
    data: { email: 'browser-' + crypto.randomUUID() + '@example.test', password: 'Isolated-Test-Password-492!', displayName: 'Browser test' },
  });
  expect(registration.status()).toBe(200);
  const session = (await registration.json()).session;
  await page.addInitScript((value) => sessionStorage.setItem('nova.session.v1', JSON.stringify(value)), session);
  await page.goto('/');
  await page.getByRole('button', { name: 'Browse Grocery & Kitchen' }).click();
  const save = page.getByRole('button', { name: 'Save product', exact: true }).first();
  await expect(save).toBeVisible();
  const saved = page.waitForResponse(r => r.url().includes('/wishlist/') && r.request().method() === 'PUT');
  await save.click();
  expect((await saved).status()).toBe(204);
  const remove = page.getByRole('button', { name: 'Remove from saved list', exact: true }).first();
  await expect(remove).toBeVisible();
  await page.reload();
  await expect(page.getByRole('button', { name: 'Remove from saved list', exact: true }).first()).toBeVisible();
  const deleted = page.waitForResponse(r => r.url().includes('/wishlist/') && r.request().method() === 'DELETE');
  await page.getByRole('button', { name: 'Remove from saved list', exact: true }).first().click();
  expect((await deleted).status()).toBe(204);
  await page.reload();
  await expect(page.getByRole('button', { name: 'Remove from saved list', exact: true })).toHaveCount(0);
  const list = await request.get(api + '/wishlist', { headers: { Authorization: 'Bearer ' + session.accessToken } });
  expect(await list.json()).toEqual([]);
});

for (const width of [320, 360, 390, 414, 768, 1024, 1440]) {
  test('responsive public pages at ' + width, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    for (const route of ['/admin/login', '/', '/category/everyday', '/account']) {
      await page.goto(route);
      await expect(page.locator('main')).toBeVisible();
      const dimensions = await page.evaluate(() => ({
        viewport: document.documentElement.clientWidth,
        content: document.documentElement.scrollWidth,
        offenders: Array.from(document.querySelectorAll('body *')).filter(el => {
          const r = el.getBoundingClientRect();
          return r.width > 0 && r.right > document.documentElement.clientWidth + 1 && getComputedStyle(el).position !== 'fixed';
        }).slice(0, 5).map(el => el.tagName + '.' + el.className),
      }));
      expect(dimensions.content, route + ' ' + JSON.stringify(dimensions)).toBeLessThanOrEqual(width + 1);
    }
  });
}

test('admin sign-in and routed pages fit mobile and desktop', async ({ page, request }) => {
  test.setTimeout(120_000);
  const browserErrors: string[] = [];
  let storageUnavailable = false;
  page.on('pageerror', error => browserErrors.push(error.message.slice(0, 200)));
  page.on('console', message => {
    if (message.type() === 'error') {
      if (message.location().url.includes('/admin/media/storage-usage') && message.text().includes('503')) return;
      browserErrors.push(message.text().slice(0, 200) + ' ' + message.location().url.split('?')[0]);
    }
  });
  page.on('response', response => {
    const path = new URL(response.url()).pathname;
    if (response.status() === 503 && path === '/api/v1/admin/media/storage-usage') {
      storageUnavailable = true;
    } else if (response.status() >= 400) browserErrors.push('HTTP ' + response.status() + ' ' + path);
  });
  const { execFileSync } = await import('node:child_process');
  const port = process.env['NOVA_E2E_PG_PORT'];
  const user = process.env['NOVA_E2E_PG_USER'];
  if (!port || !/^\d+$/.test(port) || !user) throw new Error('Disposable database fixture required');
  const email = 'admin-' + crypto.randomUUID() + '@example.test';
  const password = 'Isolated-Test-Password-492!';
  const registration = await request.post(api + '/auth/register', { data: { email, password, displayName: 'Browser admin' } });
  expect(registration.ok()).toBeTruthy();
  execFileSync('psql', ['-h', '127.0.0.1', '-p', port, '-U', user, '-d', 'nova_test', '-v', 'ON_ERROR_STOP=1', '-c',
    "INSERT INTO user_roles (user_id, role_id) SELECT u.id, r.id FROM users u CROSS JOIN roles r WHERE u.email='" + email + "' AND r.name='ADMIN'"],
    { stdio: 'ignore' });
  await page.goto('/admin/login');
  await page.getByRole('textbox', { name: 'Email' }).fill(email);
  await page.locator('input[type=password]').fill(password);
  await page.getByRole('button', { name: /Sign in to admin/ }).click();
  await expect(page).toHaveURL(/\/admin\/dashboard/);
  for (const width of [320, 360, 390, 414, 768, 1024, 1440]) {
    await page.setViewportSize({ width, height: 900 });
    for (const route of ['/admin/dashboard', '/admin/products', '/admin/categories', '/admin/pricing', '/admin/orders',
                         '/admin/accounts', '/admin/reviews', '/admin/review-reports', '/admin/group-safety']) {
      await page.goto(route);
      await expect(page.locator('main')).toBeVisible();
      await expect(page).toHaveURL(new RegExp(route + '$'));
      const content = await page.evaluate(() => document.documentElement.scrollWidth);
      expect(content, route + ' at ' + width).toBeLessThanOrEqual(width + 1);
    }
  }
  if (storageUnavailable) {
    await page.goto('/admin/dashboard');
    await expect(page.getByText('R2 usage is unavailable.', { exact: false })).toBeVisible();
  }
  // Exercise the explicit approve-and-publish UI without uploading to live storage.
  let fixture: Record<string, unknown> = {};
  let published = false;
  await page.route('**/api/v1/admin/products', async route => {
    const response = await route.fetch();
    const products = await response.json() as Array<Record<string, unknown>>;
    fixture = { ...products[0], imageStatus: 'HIDDEN', imageModerationStatus: 'PENDING' };
    await route.fulfill({ response, json: [fixture, ...products.slice(1)] });
  });
  await page.route('**/api/v1/admin/products/*/image/moderation', async route => {
    fixture = { ...fixture, imageModerationStatus: 'APPROVED' };
    await route.fulfill({ json: fixture, headers: { 'access-control-allow-origin': '*' } });
  });
  await page.route('**/api/v1/admin/products/*/image/status', async route => {
    published = true;
    fixture = { ...fixture, imageStatus: 'ACTIVE' };
    await route.fulfill({ json: fixture, headers: { 'access-control-allow-origin': '*' } });
  });
  await page.goto('/admin/products');
  await page.getByText('Image & rights', { exact: true }).first().click();
  await page.getByRole('button', { name: 'Approve & show' }).first().click();
  await expect(page.getByText(/approved and is visible in the catalogue/)).toBeVisible();
  expect(published).toBeTruthy();
  expect(browserErrors).toEqual([]);
});

test('readiness and generated API contract are available', async ({ request }) => {
  const ready = await request.get(api + '/health/ready', { headers: { 'X-Request-ID': 'browser-check' } });
  expect(ready.status()).toBe(200);
  expect(ready.headers()['x-request-id']).toBe('browser-check');
  const origin = api!.replace(/\/api\/v1$/, '');
  const docs = await request.get(origin + '/v3/api-docs');
  expect(docs.status()).toBe(200);
  const contract = await docs.json();
  expect(Object.keys(contract.paths).length).toBeGreaterThan(80);
});

test('storefront routes have no browser errors or broken rendered images', async ({ page }) => {
  test.setTimeout(120_000);
  const errors: string[] = [];
  const safeUrl = (value: string) => {
    try { const url = new URL(value); return url.origin + url.pathname; }
    catch { return '[invalid URL]'; }
  };
  page.on('pageerror', error => errors.push('Page error: ' + error.message.slice(0, 200)));
  page.on('console', message => {
    if (message.type() === 'error') errors.push('Console error: ' + message.text().slice(0, 200)
      + ' at ' + safeUrl(message.location().url) + ' on ' + page.url());
  });
  page.on('response', response => {
    if (response.status() >= 400) errors.push('HTTP ' + response.status() + ' ' + safeUrl(response.url()));
  });
  page.on('requestfailed', request => {
    const reason = request.failure()?.errorText || '';
    if (!reason.includes('ERR_ABORTED')) errors.push('Request failed: ' + safeUrl(request.url()) + ' ' + reason);
  });
  for (const route of ['/', '/category/everyday', '/category/beauty-cosmetics', '/brands', '/account']) {
    await page.goto(route, { waitUntil: 'networkidle' });
    await expect(page.locator('main')).toBeVisible();
    await page.locator('img').evaluateAll(images => images.forEach(image => {
      (image as HTMLImageElement).loading = 'eager';
    }));
    await page.waitForFunction(() => Array.from(document.images).every(image => image.complete), undefined, { timeout: 15_000 });
    const broken = await page.locator('img').evaluateAll(images => images
      .map(image => image as HTMLImageElement)
      .filter(image => Boolean(image.currentSrc || image.src) && image.naturalWidth === 0)
      .map(image => image.currentSrc || image.src));
    errors.push(...broken.map(url => 'Broken image on ' + route + ' ' + safeUrl(url)));
  }
  expect(errors).toEqual([]);
});

test('isolated catalogue, sharing, advisor and order APIs work with FastAPI', async ({ request }) => {
  const registration = await request.post(api + '/auth/register', {
    data: { email: 'flow-' + crypto.randomUUID() + '@example.test', password: 'Isolated-Test-Password-492!', displayName: 'Flow shopper' },
  });
  expect(registration.ok()).toBeTruthy();
  const session = (await registration.json()).session;
  const headers = { Authorization: 'Bearer ' + session.accessToken };
  const catalog = await request.get(api + '/products?size=2');
  const products = (await catalog.json()).content;
  expect(products.length).toBe(2);
  const ids = products.map((p: { id: number }) => p.id);

  const advisor = await request.post(api + '/ai/advisor/recommendations', {
    data: { query: 'daily essentials', currency: 'INR', limit: 2 },
  });
  expect(advisor.ok(), `advisor HTTP ${advisor.status()}: ${await advisor.text()}`).toBeTruthy();
  const advisorResult = await advisor.json();
  expect(Array.isArray(advisorResult.recommendations)).toBeTruthy();
  expect(advisorResult.limitations.join(' ')).toContain('local advisor');
  const verdict = await request.post(api + '/comparison/verdict', { data: { productIds: ids, priorities: 'price' } });
  expect(verdict.ok()).toBeTruthy();
  expect(typeof (await verdict.json()).summary).toBe('string');
  const insights = await request.get(api + '/products/' + ids[0] + '/review-insights');
  expect(insights.ok(), `review insights HTTP ${insights.status()}: ${await insights.text()}`).toBeTruthy();
  expect(Array.isArray((await insights.json()).aspects)).toBeTruthy();

  const share = await request.post(api + '/comparison/shares', { headers, data: { productIds: ids, expiresInDays: 1 } });
  expect(share.status()).toBe(201);
  const link = await share.json();
  expect((await request.get(api + '/comparison/shares/' + link.token)).ok()).toBeTruthy();
  expect((await request.delete(api + '/comparison/shares/' + link.id, { headers })).status()).toBe(204);
  expect((await request.get(api + '/comparison/shares/' + link.token)).status()).toBe(410);

  expect((await request.get(api + '/recommendations/for-you', { headers })).ok()).toBeTruthy();
  expect((await request.get(api + '/rewards', { headers })).ok()).toBeTruthy();
  expect((await request.get(api + '/referrals/me', { headers })).ok()).toBeTruthy();
  const budget = await request.post(api + '/budgets', { headers, data: { name: 'Test budget', amount: 5000, currency: 'INR', priorities: 'daily essentials' } });
  expect(budget.status()).toBe(201);
  const budgetId = (await budget.json()).id;
  const suggestions = await request.get(api + '/budgets/' + budgetId + '/suggestions', { headers });
  expect(suggestions.ok()).toBeTruthy();
  expect(Array.isArray((await suggestions.json()).options)).toBeTruthy();
  expect((await request.post(api + '/cart/items', { headers, data: { productId: ids[0], quantity: 1 } })).ok()).toBeTruthy();
  const order = await request.post(api + '/orders', { headers: { ...headers, 'Idempotency-Key': crypto.randomUUID() },
    data: { shippingAddress: { recipientName: 'Test shopper', line1: 'Test road', city: 'Delhi', region: 'Delhi', postalCode: '110001', country: 'IN' } } });
  expect(order.ok()).toBeTruthy();
  const placed = await order.json();
  const support = await request.post(api + '/orders/' + placed.id + '/support', { headers, data: { question: 'What is my order status?' } });
  expect(support.ok()).toBeTruthy();
  expect(typeof (await support.json()).answer).toBe('string');
  expect((await request.post(api + '/orders/' + placed.id + '/cancel', { headers })).ok()).toBeTruthy();
});

test('empty categories retain labelled local previews and open safely', async ({ page }) => {
  await page.route('**/api/v1/products?**', async route => {
    await route.fulfill({ json: { content: [], totalElements: 0, totalPages: 0, number: 0, size: 48 } });
  });
  await page.goto('/');
  // Homepage product sections come from the placement API and do not inject
  // sample product rails. Category previews remain available for empty listings.
  await expect(page.locator('#home-products-grocery-kitchen')).toHaveCount(0);
  await page.getByRole('button', { name: 'Toys', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Plush Bear Toy' })).toBeVisible();
  const toyImage = page.locator('.product-card .quick-product-photo img').first();
  await expect.poll(() => toyImage.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);
  const add = page.getByRole('button', { name: 'Add Plush Bear Toy to preview bag' });
  await add.click();
  await page.getByRole('button', { name: 'Increase Plush Bear Toy quantity' }).click();
  await expect(page.getByRole('group', { name: 'Plush Bear Toy quantity' })).toContainText('2');
  await page.getByRole('button', { name: 'Decrease Plush Bear Toy quantity' }).click();
  await page.getByRole('button', { name: 'Plush Bear Toy', exact: true }).click();
  await expect(page.getByRole('dialog')).toContainText('Preview price');
  await expect(page.getByRole('dialog')).toContainText('not available for checkout');
});

test('brand CRUD preserves linked products and filters by exact brand', async ({ request }) => {
  const { execFileSync } = await import('node:child_process');
  const port = process.env['NOVA_E2E_PG_PORT'];
  const user = process.env['NOVA_E2E_PG_USER'];
  if (!port || !/^\d+$/.test(port) || !user) throw new Error('Disposable database fixture required');
  const email = 'brand-admin-' + crypto.randomUUID() + '@example.test';
  const registration = await request.post(api + '/auth/register', {
    data: { email, password: 'Isolated-Test-Password-492!', displayName: 'Brand test' },
  });
  expect(registration.ok()).toBeTruthy();
  execFileSync('psql', ['-h', '127.0.0.1', '-p', port, '-U', user, '-d', 'nova_test', '-v', 'ON_ERROR_STOP=1', '-c',
    "INSERT INTO user_roles (user_id, role_id) SELECT u.id, r.id FROM users u CROSS JOIN roles r WHERE u.email='" + email + "' AND r.name='ADMIN'"],
    { stdio: 'ignore' });
  const login = await request.post(api + '/auth/login', { data: { email, password: 'Isolated-Test-Password-492!' } });
  expect(login.ok()).toBeTruthy();
  const session = await login.json();
  const headers = { Authorization: 'Bearer ' + session.accessToken };
  const slug = 'brand-' + crypto.randomUUID();
  const created = await request.post(api + '/admin/brands', { headers, data: { slug, name: slug, websiteUrl: '' } });
  expect(created.status()).toBe(201);
  const brand = await created.json();
  const product = await request.post(api + '/admin/products', { headers, data: {
    slug: 'product-' + crypto.randomUUID(), name: 'Brand test product', brand: slug,
    categorySlug: 'vegetables-fruits', description: 'Isolated test', featureSummary: '',
    price: 10, currency: 'INR', stockQuantity: 5, imageTone: 'green', priceSource: 'Isolated test',
  } });
  expect(product.status()).toBe(201);
  const createdProduct = await product.json();
  expect((await request.patch(api + '/admin/products/' + createdProduct.id + '/status', { headers, data: { active: true } })).status()).toBe(200);
  const renamed = slug + '-renamed';
  expect((await request.patch(api + '/admin/brands/' + brand.id, { headers, data: { slug, name: renamed, websiteUrl: '' } })).ok()).toBeTruthy();
  const matches = await request.get(api + '/products', { params: { brand: renamed } });
  expect((await matches.json()).content).toEqual([expect.objectContaining({ brand: renamed })]);
  const old = await request.get(api + '/products', { params: { brand: slug } });
  expect((await old.json()).content).toHaveLength(0);
  expect((await request.delete(api + '/admin/brands/' + brand.id, { headers })).status()).toBe(409);
  expect((await request.patch(api + '/admin/brands/' + brand.id + '/status', { headers, data: { active: false } })).status()).toBe(409);
  const unusedSlug = 'unused-' + crypto.randomUUID();
  const unused = await request.post(api + '/admin/brands', { headers, data: { slug: unusedSlug, name: unusedSlug, websiteUrl: '' } });
  const unusedBrand = await unused.json();
  expect((await request.delete(api + '/admin/brands/' + unusedBrand.id, { headers })).status()).toBe(204);
  expect((await request.get(api + '/brands')).ok()).toBeTruthy();
});

test('storefront management creates and previews a collection on desktop and mobile', async ({ page, request }) => {
  test.setTimeout(90000);
  const { execFileSync } = await import('node:child_process');
  const port = process.env['NOVA_E2E_PG_PORT'], user = process.env['NOVA_E2E_PG_USER'];
  if (!port || !/^\d+$/.test(port) || !user) throw new Error('Disposable database fixture required');
  const email = 'storefront-' + crypto.randomUUID() + '@example.test';
  const password = 'Isolated-Test-Password-492!';
  expect((await request.post(api + '/auth/register', { data: { email, password, displayName: 'Storefront test' } })).ok()).toBeTruthy();
  execFileSync('psql', ['-h','127.0.0.1','-p',port,'-U',user,'-d','nova_test','-v','ON_ERROR_STOP=1','-c',
    "INSERT INTO user_roles (user_id, role_id) SELECT u.id, r.id FROM users u CROSS JOIN roles r WHERE u.email='" + email + "' AND r.name='ADMIN'"], {stdio:'ignore'});
  await page.goto('/admin/login');
  await page.getByRole('textbox', { name:'Email' }).fill(email);
  await page.locator('input[type=password]').fill(password);
  await page.getByRole('button', { name:/Sign in to admin/ }).click();
  await expect(page).toHaveURL(/\/admin\/dashboard/);
  await page.goto('/admin/storefront');
  await expect(page.getByRole('heading', {name:'Storefront Management'})).toBeVisible();
  await expect(page.getByText('Total sections')).toBeVisible();
  const out = '../output/playwright';
  const { mkdirSync } = await import('node:fs');
  mkdirSync(out,{recursive:true});
  await page.setViewportSize({width:1440,height:1000});
  await page.screenshot({path:out+'/storefront-management-desktop.png',fullPage:true});
  await page.getByRole('button',{name:'+ New section'}).click();
  await page.getByLabel('Title',{exact:true}).fill('Browser collection');
  await page.getByRole('button',{name:'Preview draft'}).click();
  await expect(page.getByText('Section preview · Browser collection')).toBeVisible();
  await page.getByRole('button',{name:'Save changes'}).click();
  await expect(page.getByText('Section saved.')).toBeVisible();
  await page.getByRole('button',{name:'Product Placement',exact:true}).click();
  await expect(page.getByRole('heading',{name:'Product placement'})).toBeVisible();
  await page.getByRole('button',{name:'Category Visibility',exact:true}).click();
  await expect(page.getByRole('heading',{name:'Category visibility'})).toBeVisible();
  await page.getByRole('button',{name:'Brand Visibility',exact:true}).click();
  await expect(page.getByRole('heading',{name:'Brand visibility'})).toBeVisible();
  await page.getByRole('button',{name:'Storefront Preview',exact:true}).click();
  await expect(page.getByRole('heading',{name:'Storefront preview'})).toBeVisible();
  await page.setViewportSize({width:390,height:844});
  await page.getByRole('button',{name:'Homepage Sections',exact:true}).click();
  expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(391);
  await page.screenshot({path:out+'/storefront-management-mobile.png',fullPage:true});
});

test('shop by brand cards show the inner divider', async ({ page }) => {
  await page.setViewportSize({width:1440,height:1000});
  await page.goto('/');
  const card = page.locator('.brand-tile').first();
  await expect(card).toBeVisible();
  const size = await card.boundingBox();
  expect(size!.width).toBeGreaterThanOrEqual(200);
  expect(size!.height).toBeGreaterThanOrEqual(76);
  await expect(card.locator('.brand-tile-copy')).toHaveCSS('border-left-width','1px');
  const { mkdirSync } = await import('node:fs');
  mkdirSync('../output/playwright',{recursive:true});
  await page.locator('section.home-brands').screenshot({path:'../output/playwright/shop-by-brand.png'});
});
