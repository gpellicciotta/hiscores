import { expect, test } from '@playwright/test';

const TYPES = {
    ico: /^image\/(x-icon|vnd\.microsoft\.icon)/u,
    png: /^image\/png/u,
    svg: /^image\/svg\+xml/u
};

/**
 * Collect console errors, page errors, failed requests, and 400+ responses.
 * @param {import('@playwright/test').Page} page the page to watch
 * @returns {string[]} problems collected while the page runs
 */
function watch(page) {
    const problems = [];
    page.on('console', message => {
        if (message.type() === 'error') {
            problems.push(message.text());
        }
    });
    page.on('pageerror', error => problems.push(error.message));
    page.on('requestfailed', request => problems.push(`failed ${request.url()}`));
    page.on('response', response => {
        if (response.status() >= 400) {
            problems.push(`${response.status()} ${response.url()}`);
        }
    });
    return problems;
}

/**
 * Fetch each icon URL and confirm it answers 200 with the expected image content type.
 * @param {import('@playwright/test').Page} page the page
 * @param {string[]} urls absolute icon URLs
 */
async function expectIcons(page, urls) {
    for (const url of urls) {
        const response = await page.request.get(url);
        expect(response.status(), `${url} status`).toBe(200);
        const extension = new URL(url).pathname.split('.').pop().toLowerCase();
        expect(response.headers()['content-type'] ?? '', `${url} content-type`).toMatch(TYPES[extension]);
    }
}

test('web app serves the favicon, SVG icon, apple touch icon, manifest icons, Auth logo, and 32 px brand logo', async ({ page }) => {
    const problems = watch(page);
    await page.route('**/api/games**', route => route.fulfill({
        json: [{ id: 2, name: 'Snake', description: 'Classic arcade snake', 'score-count': 25 }]
    }));
    const response = await page.goto('/');
    expect(response.status()).toBe(200);

    const headIcons = await page.$$eval('link[rel="icon"], link[rel="apple-touch-icon"]', nodes => nodes.map(node => node.href));
    expect(headIcons).toHaveLength(3);
    expect(await page.locator('meta[name="theme-color"]').count()).toBeGreaterThanOrEqual(2);

    const manifestUrl = await page.$eval('link[rel="manifest"]', node => node.href);
    const manifestResponse = await page.request.get(manifestUrl);
    expect(manifestResponse.status()).toBe(200);
    const manifest = await manifestResponse.json();
    expect(manifest.icons).toHaveLength(4);
    const manifestIcons = manifest.icons.map(icon => new URL(icon.src, manifestUrl).href);
    const authLogo = new URL('img/hiscores-icon-256.png', page.url()).href;

    await expectIcons(page, [...headIcons, ...manifestIcons, authLogo]);

    const brand = page.locator('.app__brand');
    const logo = brand.locator('img.app__brand-logo');
    await expect(logo).toBeVisible();
    await expect(logo).toHaveAttribute('alt', '');
    await expect(brand).toHaveText('Hiscores');
    const loaded = await logo.evaluate(img => img.complete && img.naturalWidth > 0);
    expect(loaded).toBe(true);
    const logoBox = await logo.boundingBox();
    expect(Math.round(logoBox.width)).toBe(32);
    expect(Math.round(logoBox.height)).toBe(32);
    const textBox = await brand.locator('span').boundingBox();
    expect(logoBox.x + logoBox.width).toBeLessThanOrEqual(textBox.x + 1);

    expect(problems).toEqual([]);
});

test('Admin Console serves the shared favicon, SVG icon, and apple touch icon without errors', async ({ page }) => {
    const problems = watch(page);
    const response = await page.goto('/admin/');
    expect(response.status()).toBe(200);
    await expect(page.getByRole('button', { name: 'Sign in', exact: true })).toBeVisible();

    const headIcons = await page.$$eval('link[rel="icon"], link[rel="apple-touch-icon"]', nodes => nodes.map(node => node.href));
    expect(headIcons).toHaveLength(3);
    expect(await page.locator('meta[name="theme-color"]').count()).toBeGreaterThanOrEqual(2);

    await expectIcons(page, headIcons);
    expect(problems).toEqual([]);
});
