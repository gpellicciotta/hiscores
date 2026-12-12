import { mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { expect, test } from '@playwright/test';

/*
 * Checks a running review instance, started with `python scripts/devops.py review start --background`.
 * It needs Docker and Java, so it runs only when HISCORES_REVIEW_URL names the instance, such as http://localhost:8090.
 * HISCORES_REVIEW_SCREENSHOTS names a directory that receives a screenshot of every view at every width.
 */
const REVIEW_URL = process.env.HISCORES_REVIEW_URL?.replace(/\/+$/u, '');
const SCREENSHOTS = process.env.HISCORES_REVIEW_SCREENSHOTS;
const WIDTHS = [390, 1280];

/** The views a reviewer checks, each with dataset items it must show as text or as field values. */
const VIEWS = [
    { name: 'games', hash: '#/', texts: ['Tetromino Sprint', 'Board Night', 'Orbit Runner'] },
    { name: 'leaderboard', hash: '#/games/1', texts: ['Tetromino Sprint', 'Sam Sample', 'Guest Gina'] },
    { name: 'inbox', hash: '#/inbox', texts: ['New scores on Tetromino Sprint', 'Game moved to the recycle bin'] },
    { name: 'recycle-bin', hash: '#/bin', texts: ['Retro Racer'] },
    { name: 'settings', hash: '#/settings', texts: ['Settings'], fields: { Name: 'Review User', Email: 'review@example.com' } }
];

test.skip(!REVIEW_URL, 'HISCORES_REVIEW_URL names no running review instance');

// The instance holds one shared database, so one project checks it, one test at a time, at both widths.
test.describe.configure({ mode: 'serial' });
/** Console errors, page errors, failed requests, and error responses of the current test's page. */
let problems = [];

test.beforeEach(({ page }, testInfo) => {
    test.skip(testInfo.project.name !== 'desktop-light', 'the review instance is checked once, at its own widths');
    problems = [];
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
});

test.afterEach(() => {
    expect(problems).toEqual([]);
});

/**
 * Save a screenshot when HISCORES_REVIEW_SCREENSHOTS names a directory.
 * @param {import('@playwright/test').Page} page the page
 * @param {string} name the file name without extension
 */
async function capture(page, name) {
    if (SCREENSHOTS) {
        mkdirSync(SCREENSHOTS, { recursive: true });
        await page.screenshot({ path: join(SCREENSHOTS, `${name}.png`), fullPage: true });
    }
}

/**
 * Open the web app and wait until the review sign-in shows the reviewer in the account menu.
 * @param {import('@playwright/test').Page} page the page
 * @param {string} [hash] the route to open
 */
async function openSignedIn(page, hash = '#/') {
    await page.goto(`${REVIEW_URL}/${hash}`);
    await expect.poll(() => page.evaluate(() => JSON.parse(localStorage.getItem('hiscores.session') ?? 'null')?.user?.name))
        .toBe('Review User');
}

/**
 * Read the session token the review sign-in saved.
 * @param {import('@playwright/test').Page} page the page
 * @returns {Promise<string>} the Bearer token
 */
function sessionToken(page) {
    return page.evaluate(() => JSON.parse(localStorage.getItem('hiscores.session')).token);
}

for (const width of WIDTHS) {
    test(`shows the dataset in every signed-in view at ${width} px`, async ({ page }) => {
        await page.setViewportSize({ width, height: width < 600 ? 844 : 900 });
        await openSignedIn(page);
        for (const view of VIEWS) {
            await page.goto(`${REVIEW_URL}/${view.hash}`);
            for (const text of view.texts) {
                await expect(page.locator('.app__main').getByText(text, { exact: false }).first()).toBeVisible();
            }
            for (const [label, value] of Object.entries(view.fields ?? {})) {
                await expect(page.locator('.app__main').getByLabel(label, { exact: true })).toHaveValue(value);
            }
            const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
            expect(overflow, `${view.name} scrolls sideways`).toBeLessThanOrEqual(0);
            await capture(page, `review-${view.name}-${width}`);
        }
    });

    test(`shows the dataset users and games in the Admin Console at ${width} px`, async ({ page }) => {
        await page.setViewportSize({ width, height: width < 600 ? 844 : 900 });
        await openSignedIn(page);
        await page.goto(`${REVIEW_URL}/admin/#/users`);
        await expect(page.getByText('Sam Sample').first()).toBeVisible();
        await capture(page, `review-admin-users-${width}`);
        await page.goto(`${REVIEW_URL}/admin/#/games`);
        await expect(page.getByText('Word Ladder').first()).toBeVisible();
        await capture(page, `review-admin-games-${width}`);
    });
}

test('keeps a change across a reload', async ({ page, request }) => {
    await openSignedIn(page);
    const headers = { Authorization: `Bearer ${await sessionToken(page)}` };
    const name = `Review check ${Date.now()}`;
    const created = await request.post(`${REVIEW_URL}/api/games`, { headers, data: { name, 'score-count': 10 } });
    expect(created.status()).toBe(201);
    const { id } = await created.json();
    try {
        await page.goto(`${REVIEW_URL}/#/`);
        await page.reload();
        await expect(page.locator('.app__main').getByText(name)).toBeVisible();
    }
    finally {
        expect((await request.delete(`${REVIEW_URL}/api/games/${id}`, { headers })).status()).toBeLessThan(300);
    }
});

test('signing out keeps this browser signed out and lets a fresh browser sign in', async ({ page, browser }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await openSignedIn(page);
    const startId = await page.evaluate(() => localStorage.getItem('hiscores.review-start-id'));
    expect(startId).toBeTruthy();
    await page.goto(`${REVIEW_URL}/#/account`);
    const revoked = page.waitForResponse(response => response.url().endsWith('/api/auth-token') && response.request().method() === 'DELETE');
    await page.getByRole('button', { name: 'Sign out' }).click();
    expect((await revoked).status()).toBe(204);
    await page.reload();
    await expect(page.getByRole('button', { name: 'Sign in' }).first()).toBeVisible();
    expect(await page.evaluate(() => localStorage.getItem('hiscores.session'))).toBeNull();
    await capture(page, 'review-signed-out-1280');
    const fresh = await browser.newContext();
    try {
        await openSignedIn(await fresh.newPage());
    }
    finally {
        await fresh.close();
    }
});
