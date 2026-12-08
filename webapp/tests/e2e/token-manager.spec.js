import { expect, test } from '@playwright/test';

const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const OTHER = { id: 9, name: 'Nora Visser', email: 'nora@example.com', realms: ['owner'] };
const SNAKE = {
    id: 2, name: 'Snake', description: 'Classic arcade snake', 'score-count': 25, 'owner-id': 3, 'owner-name': 'Hilde Jansen', 'deletion-time': null, revision: 4
};
const TOKEN_245 = { id: 245, 'game-id': 2, 'bearer-token': '7f3a9c1e5b24d8a0', 'creation-time': '2026-11-24T10:00:00Z', 'last-activity-time': '2026-11-30T08:02:00Z', 'expiry-time': null };
const TOKEN_238 = { id: 238, 'game-id': 2, 'bearer-token': 'c05b6e2d8f1a3974', 'creation-time': '2026-11-10T16:40:00Z', 'last-activity-time': '2026-11-28T19:21:00Z', 'expiry-time': '2099-12-31T12:00:00Z' };
const ERROR = (status, code, message) => ({ status, json: { status: 'error', code, message } });

/**
 * Answer the API routes of a test from a table of `METHOD path` keys.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown | ((request: import('@playwright/test').Request) => unknown)>} answers a JSON body, `{status, json}`, `{status}`, or a function returning one of them
 * @returns {Promise<{requests: string[], writes: Array<{method: string, path: string, body: unknown}>}>} what the page sent, filled while it runs
 */
async function mockApi(page, answers) {
    const log = { requests: [], writes: [] };
    await page.route('**/api/**', route => {
        const request = route.request();
        const url = new URL(request.url());
        log.requests.push(`${request.method()} ${url.pathname}${url.search}`);
        if (request.method() !== 'GET') {
            log.writes.push({ method: request.method(), path: url.pathname, body: request.postData() ? JSON.parse(request.postData()) : null });
        }
        const answer = answers[`${request.method()} ${url.pathname}`];
        const resolved = typeof answer === 'function' ? answer(request) : answer;
        if (resolved === undefined) {
            return route.fulfill(ERROR(404, 'not-found', 'No route'));
        }
        return resolved?.status ? route.fulfill(resolved.json ? resolved : { status: resolved.status }) : route.fulfill({ json: resolved });
    });
    return log;
}

/**
 * Start the page signed in as a user.
 * @param {import('@playwright/test').Page} page the page
 * @param {object} [user] the user of the session
 */
async function signInAs(page, user = OWNER) {
    await page.addInitScript(session => {
        localStorage.setItem('hiscores.session', JSON.stringify(session));
    }, { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user });
}

/**
 * Find the text of a toast, leaving out the visually hidden live region that repeats it.
 * @param {import('@playwright/test').Page} page the page
 * @param {string} text the toast text
 * @returns {import('@playwright/test').Locator} the toast text
 */
function toastText(page, text) {
    return page.locator('.toast__text', { hasText: text });
}

/**
 * Show the token manager of Snake with a list of tokens.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown>} [extra] more answers of the mocked API
 * @param {object[]} [tokens] the tokens, oldest first
 * @returns {Promise<{requests: string[], writes: object[]}>} the log of the mocked API
 */
async function openManager(page, extra = {}, tokens = [TOKEN_238, TOKEN_245]) {
    await signInAs(page);
    const log = await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/add-score-tokens': tokens, ...extra });
    await page.goto('/#/games/2/tokens');
    return log;
}

test.describe('sharing token manager', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/games/2/tokens');
        await expect(page.getByRole('heading', { name: 'Sign in to manage sharing tokens' })).toBeVisible();
    });

    test('shows a notice for a game that does not exist', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games/7': ERROR(404, 'unknown-game', 'No such game') });
        await page.goto('/#/games/7/tokens');
        await expect(page.getByRole('heading', { name: 'This game does not exist' })).toBeVisible();
    });

    test('keeps another user out and does not list tokens', async ({ page }) => {
        await signInAs(page, OTHER);
        const log = await mockApi(page, { 'GET /api/games/2': SNAKE });
        await page.goto('/#/games/2/tokens');
        await expect(page.getByRole('heading', { name: 'You cannot manage the sharing tokens of this game' })).toBeVisible();
        expect(log.requests.some(request => request.includes('add-score-tokens'))).toBe(false);
    });

    test('lists the tokens newest first with their sharing links', async ({ page }) => {
        const log = await openManager(page);
        await expect(page.getByRole('heading', { name: 'Sharing tokens', level: 1 })).toBeVisible();
        await expect(page.getByText('Snake · anyone with a link can submit scores to this game')).toBeVisible();
        const rows = page.locator('li[data-token-id]');
        await expect(rows).toHaveCount(2);
        await expect(rows.nth(0)).toContainText('Token 245');
        await expect(rows.nth(1)).toContainText('Token 238');
        await expect(rows.nth(0).locator('code')).toHaveText(`${new URL(page.url()).origin}/#/games/2?token=7f3a9c1e5b24d8a0`);
        await expect(rows.nth(0)).toContainText('Expires Never');
        // The browser shows the time in the machine's time zone, which this process shares; the day of 12:00 UTC depends on it.
        const day = new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(TOKEN_238['expiry-time']));
        await expect(rows.nth(1)).toContainText(`Expires ${day}`);
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toBeVisible();
        expect(log.requests).toContain('GET /api/games/2/add-score-tokens');
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    });

    test('shows an empty state without tokens and no Danger zone', async ({ page }) => {
        await openManager(page, {}, []);
        await expect(page.getByRole('heading', { name: 'No sharing tokens' })).toBeVisible();
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toHaveCount(0);
        await expect(page.getByRole('button', { name: 'Create token' })).toBeVisible();
    });

    test('offers a retry when the tokens cannot be loaded', async ({ page }) => {
        await openManager(page, { 'GET /api/games/2/add-score-tokens': ERROR(500, 'internal-error', 'Failed') });
        await expect(page.getByText('The sharing tokens could not be loaded. Try again.')).toBeVisible();
        await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
    });

    test('creates a token without expiry and shows it first', async ({ page }) => {
        const created = { ...TOKEN_245, id: 249, 'bearer-token': '9d41e0b7c2a85f36', 'creation-time': '2026-12-01T08:30:00Z', 'last-activity-time': '2026-12-01T08:30:00Z' };
        const log = await openManager(page, { 'POST /api/games/2/add-score-tokens': { status: 201, json: created } });
        await page.getByRole('button', { name: 'Create token' }).click();
        await expect(toastText(page, 'Token 249 created. Its link is at the top of the list.')).toBeVisible();
        await expect(page.locator('li[data-token-id]').first()).toContainText('Token 249');
        await expect(page.locator('li[data-token-id]')).toHaveCount(3);
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/games/2/add-score-tokens', body: {} }]);
    });

    test('creates a token with an expiry time as a UTC timestamp', async ({ page }) => {
        const created = { ...TOKEN_245, id: 250, 'expiry-time': '2099-01-01T00:00:00.000Z' };
        const log = await openManager(page, { 'POST /api/games/2/add-score-tokens': { status: 201, json: created } });
        await page.getByLabel('Expiry time').fill('2099-01-01T00:00');
        await page.getByRole('button', { name: 'Create token' }).click();
        await expect(toastText(page, 'Token 250 created.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/games/2/add-score-tokens', body: { 'expiry-time': new Date('2099-01-01T00:00').toISOString() } }]);
    });

    test('rejects an expiry in the past without sending a request', async ({ page }) => {
        const log = await openManager(page);
        await page.getByLabel('Expiry time').fill('2020-01-01T00:00');
        await page.getByRole('button', { name: 'Create token' }).click();
        await expect(page.getByText('Choose a time in the future, or leave it empty for a token that never expires.').first()).toBeVisible();
        expect(log.writes).toEqual([]);
    });

    test('shows a failure to create a token', async ({ page }) => {
        await openManager(page, { 'POST /api/games/2/add-score-tokens': ERROR(500, 'internal-error', 'Failed') });
        await page.getByRole('button', { name: 'Create token' }).click();
        await expect(page.getByText('The token could not be created. Try again.')).toBeVisible();
        await expect(page.locator('li[data-token-id]')).toHaveCount(2);
    });

    test('copies the link, moves the focus back, and confirms in a toast', async ({ page, context }) => {
        await context.grantPermissions(['clipboard-read', 'clipboard-write']);
        await openManager(page);
        const copy = page.getByRole('button', { name: 'Copy link of token 245' });
        await copy.click();
        await expect(toastText(page, 'Link copied to the clipboard.')).toBeVisible();
        await expect(copy).toBeFocused();
        expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(`${new URL(page.url()).origin}/#/games/2?token=7f3a9c1e5b24d8a0`);
    });

    test('tells the user when the link cannot be copied', async ({ page }) => {
        await openManager(page);
        await page.evaluate(() => Object.defineProperty(navigator, 'clipboard', { value: { writeText: () => Promise.reject(new Error('denied')) }, configurable: true }));
        const copy = page.getByRole('button', { name: 'Copy link of token 245' });
        await copy.click();
        await expect(toastText(page, 'The link could not be copied. Select it and copy it by hand.')).toBeVisible();
        await expect(copy).toBeFocused();
    });

    test('asks before it revokes one token, and keeps it on Keep', async ({ page }) => {
        const log = await openManager(page);
        const row = page.locator('li[data-token-id="245"]');
        await row.getByRole('button', { name: 'Revoke token 245' }).click();
        await expect(row.getByText('Revoke this link?')).toBeVisible();
        await row.getByRole('button', { name: 'Keep' }).click();
        await expect(row.getByText('Revoke this link?')).toBeHidden();
        await expect(page.locator('li[data-token-id]')).toHaveCount(2);
        expect(log.writes).toEqual([]);
    });

    test('revokes one token with DELETE and removes its row', async ({ page }) => {
        const log = await openManager(page, { 'DELETE /api/games/2/add-score-tokens/245': { status: 204 } });
        const row = page.locator('li[data-token-id="245"]');
        await row.getByRole('button', { name: 'Revoke token 245' }).click();
        await row.getByRole('button', { name: 'Revoke', exact: true }).click();
        await expect(page.locator('li[data-token-id]')).toHaveCount(1);
        await expect(toastText(page, 'Token 245 revoked. Its link no longer works.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'DELETE', path: '/api/games/2/add-score-tokens/245', body: null }]);
    });

    test('drops a token that is already gone when revoking it', async ({ page }) => {
        await openManager(page, { 'DELETE /api/games/2/add-score-tokens/245': ERROR(404, 'unknown-token', 'No such token') });
        const row = page.locator('li[data-token-id="245"]');
        await row.getByRole('button', { name: 'Revoke token 245' }).click();
        await row.getByRole('button', { name: 'Revoke', exact: true }).click();
        await expect(page.locator('li[data-token-id]')).toHaveCount(1);
    });

    test('revokes all tokens after a confirmation', async ({ page }) => {
        const log = await openManager(page, { 'DELETE /api/games/2/add-score-tokens': { status: 204 } });
        await page.getByRole('button', { name: 'Revoke all' }).click();
        const dialog = page.getByRole('dialog', { name: 'Revoke all 2 tokens?' });
        await expect(dialog).toBeVisible();
        await dialog.getByRole('button', { name: 'Revoke all' }).click();
        await expect(page.getByRole('heading', { name: 'No sharing tokens' })).toBeVisible();
        await expect(toastText(page, 'All sharing links of Snake were revoked.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'DELETE', path: '/api/games/2/add-score-tokens', body: null }]);
    });

    test('keeps the tokens when the revoke-all dialog is cancelled', async ({ page }) => {
        const log = await openManager(page);
        await page.getByRole('button', { name: 'Revoke all' }).click();
        await page.getByRole('dialog').getByRole('button', { name: 'Keep' }).click();
        await expect(page.locator('li[data-token-id]')).toHaveCount(2);
        expect(log.writes).toEqual([]);
    });
});

test.describe('links to the token manager', () => {
    test('My games links each game to its tokens', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games': [SNAKE] });
        await page.goto('/#/my-games');
        await expect(page.getByRole('link', { name: 'Tokens' })).toHaveAttribute('href', '#/games/2/tokens');
    });

    test('the game editor links to the tokens of the game', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games/2': SNAKE });
        await page.goto('/#/games/2/edit');
        await expect(page.getByRole('link', { name: 'Sharing tokens' })).toHaveAttribute('href', '#/games/2/tokens');
    });
});
