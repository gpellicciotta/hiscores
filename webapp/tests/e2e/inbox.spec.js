import { expect, test } from '@playwright/test';

const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const ERROR = (status, code, message) => ({ status, json: { status: 'error', code, message } });
const minutesAgo = minutes => new Date(Date.now() - minutes * 60_000).toISOString().replace(/\.\d+Z$/, 'Z');

const SCORE = {
    id: 88, title: 'New score on Snake', message: 'Nora scored 4,310 and took rank 1.', type: 'info', source: 'score-submitted',
    'action-url': '/#/games/2', 'creation-time': minutesAgo(10), 'read-time': null, read: false
};
const REMOVED = {
    id: 87, title: 'Score removed', message: 'Your score of 3,100 in Pong was removed by the owner.', type: 'warning', source: 'score-removed',
    'action-url': '/#/my-scores', 'creation-time': minutesAgo(120), 'read-time': null, read: false
};
const GAME = {
    id: 86, title: 'Game moved to the recycle bin', message: 'An administrator moved your game Tetris to the recycle bin.', type: 'warning', source: 'game-removed',
    'action-url': '/#/bin', 'creation-time': minutesAgo(60 * 24 + 30), 'read-time': minutesAgo(60 * 20), read: true
};
const PLAIN = {
    id: 85, title: 'Welcome to Hiscores', message: 'Create a game to start collecting scores.', type: 'info', source: 'score-submitted',
    'action-url': null, 'creation-time': minutesAgo(60 * 24 * 8), 'read-time': null, read: false
};
const NOTES = [SCORE, REMOVED, GAME, PLAIN];

/**
 * Answer the API routes of a test from a table of `METHOD path` keys.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown | ((request: import('@playwright/test').Request) => unknown)>} answers a JSON body, `{status, json}`, `{status}`, or a function returning one of them
 * @returns {Promise<{requests: string[], writes: Array<{method: string, path: string, query: string, body: unknown}>}>} what the page sent, filled while it runs
 */
async function mockApi(page, answers) {
    const log = { requests: [], writes: [] };
    await page.route('**/api/**', route => {
        const request = route.request();
        const url = new URL(request.url());
        log.requests.push(`${request.method()} ${url.pathname}${url.search}`);
        if (request.method() !== 'GET') {
            log.writes.push({ method: request.method(), path: url.pathname, query: url.search, body: request.postData() ? JSON.parse(request.postData()) : null });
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
 */
async function signInAs(page) {
    await page.addInitScript(session => {
        localStorage.setItem('hiscores.session', JSON.stringify(session));
    }, { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user: OWNER });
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
 * Show the inbox with notifications.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown>} [extra] more answers of the mocked API
 * @param {object[]} [notes] the notifications the server lists
 * @returns {Promise<{requests: string[], writes: object[]}>} the log of the mocked API
 */
async function openInbox(page, extra = {}, notes = NOTES) {
    await signInAs(page);
    const log = await mockApi(page, { 'GET /api/notifications': notes, ...extra });
    await page.goto('/#/inbox');
    return log;
}

const card = (page, id) => page.locator(`li[data-inbox-item="${id}"]`);
const readResult = note => ({ ...note, 'read-time': '2026-11-24T10:30:00Z', read: true });
const toolbar = page => page.locator('.inbox-view__toolbar');
const bulk = page => page.getByRole('group', { name: 'Bulk actions' });

test.describe('inbox', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/inbox');
        await expect(page.getByRole('heading', { name: 'Sign in to see your inbox' })).toBeVisible();
    });

    test('lists each notification as a card with its title, message, time, unread mark, and only Open', async ({ page }) => {
        const log = await openInbox(page);
        await expect(page.getByRole('heading', { name: 'Inbox', level: 1 })).toBeVisible();
        await expect(page.getByText('3 unread · 4 total')).toBeVisible();
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(4);
        await expect(card(page, 88)).toContainText('New score on Snake');
        await expect(card(page, 88)).toContainText('Nora scored 4,310 and took rank 1.');
        await expect(card(page, 88)).toContainText('10 minutes ago');
        await expect(card(page, 88).locator('[data-inbox-unread-badge]')).toHaveText('Unread');
        await expect(card(page, 87)).toContainText('2 hours ago');
        await expect(card(page, 86)).toContainText('yesterday');
        await expect(card(page, 86).locator('[data-inbox-unread-badge]')).toHaveCount(0);
        await expect(card(page, 85)).toContainText('last week');
        await expect(card(page, 88).locator('[data-inbox-source]')).toHaveCount(0);
        await expect(card(page, 88).getByRole('button')).toHaveCount(0);
        await expect(card(page, 88).getByRole('link', { name: 'Open: New score on Snake' })).toBeVisible();
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toHaveCount(0);
        await expect(page.getByRole('button', { name: /Discard all|Clear all/ })).toHaveCount(0);
        await expect(page.getByRole('button', { name: 'Close the inbox' })).toBeVisible();
        expect(log.requests).toContain('GET /api/notifications');
        expect(log.writes).toEqual([]);
    });

    test('puts a gap between the cards and never widens the screen', async ({ page }) => {
        await openInbox(page);
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(4);
        const gap = await page.locator('.inbox__list').evaluate(list => Number.parseFloat(getComputedStyle(list).rowGap));
        expect(gap).toBeGreaterThan(0);
        const first = await card(page, 88).evaluate(item => item.getBoundingClientRect());
        const second = await card(page, 87).evaluate(item => item.getBoundingClientRect());
        expect(second.top - first.bottom).toBeGreaterThan(0);
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    });

    test('heads the cards with a sticky toolbar that holds Select all, the count, and the bulk actions', async ({ page }) => {
        await openInbox(page);
        await expect(toolbar(page)).toBeVisible();
        expect(await toolbar(page).evaluate(element => getComputedStyle(element).position)).toBe('sticky');
        await expect(toolbar(page).getByRole('checkbox', { name: 'Select all' })).toBeVisible();
        await expect(toolbar(page)).toContainText('0 selected');
        await expect(bulk(page)).toBeHidden();
        await card(page, 88).getByRole('checkbox').check();
        await expect(toolbar(page)).toContainText('1 selected');
        await expect(bulk(page).getByRole('button')).toHaveText(['Mark read', 'Discard']);
        const before = await toolbar(page).evaluate(element => Boolean(element.compareDocumentPosition(document.querySelector('[data-inbox-list]')) & Node.DOCUMENT_POSITION_FOLLOWING));
        expect(before).toBe(true);
    });

    test('shows an empty state and no toolbar without notifications', async ({ page }) => {
        await openInbox(page, {}, []);
        await expect(page.getByRole('heading', { name: 'No notifications' })).toBeVisible();
        await expect(page.getByText('Messages about your games and scores show here.')).toBeVisible();
        await expect(toolbar(page)).toBeHidden();
    });

    test('offers a retry when the inbox cannot be loaded', async ({ page }) => {
        await openInbox(page, { 'GET /api/notifications': ERROR(500, 'internal-error', 'Failed') });
        await expect(page.getByText('The inbox could not be loaded. Try again.')).toBeVisible();
        await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
    });

    test('does not refresh the inbox in the background after it could not be loaded', async ({ page }) => {
        await page.clock.install();
        const log = await openInbox(page, { 'GET /api/notifications': ERROR(500, 'internal-error', 'Failed') });
        await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
        const reads = () => log.requests.filter(request => request === 'GET /api/notifications').length;
        const before = reads();
        await page.clock.runFor(61_000);
        // Only the unread count of the top bar polls; the failed inbox waits for Retry.
        await expect.poll(reads).toBe(before + 1);
        await page.clock.runFor(1_000);
        expect(reads()).toBe(before + 1);
    });

    test('opens a notification: marks it read and follows its action-url', async ({ page }) => {
        const log = await openInbox(page, { 'POST /api/notifications/88/read': readResult(SCORE), 'GET /api/games/2': { id: 2, name: 'Snake' } });
        await card(page, 88).getByRole('link', { name: 'Open: New score on Snake' }).click();
        await expect(page).toHaveURL(/#\/games\/2$/);
        await expect.poll(() => log.writes).toEqual([{ method: 'POST', path: '/api/notifications/88/read', query: '', body: null }]);
    });

    test('opens a read notification without marking it read again', async ({ page }) => {
        const log = await openInbox(page);
        await card(page, 86).getByRole('link', { name: 'Open: Game moved to the recycle bin' }).click();
        await expect(page).toHaveURL(/#\/bin$/);
        expect(log.writes).toEqual([]);
    });

    test('follows the action-url even when marking the notification read fails', async ({ page }) => {
        await openInbox(page, { 'POST /api/notifications/87/read': ERROR(500, 'internal-error', 'Failed') });
        await card(page, 87).getByRole('link', { name: 'Open: Score removed' }).click();
        await expect(page).toHaveURL(/#\/my-scores$/);
    });

    test('offers no action on a card without an action-url', async ({ page }) => {
        await openInbox(page);
        await expect(card(page, 85).getByRole('link')).toHaveCount(0);
        await expect(card(page, 85).getByRole('button')).toHaveCount(0);
        await expect(card(page, 85).getByRole('checkbox', { name: 'Select Welcome to Hiscores' })).toBeVisible();
    });

    test('marks the selected unread notifications read in one batch', async ({ page }) => {
        const log = await openInbox(page, { 'POST /api/notifications/read': { read: [readResult(SCORE), readResult(PLAIN)], failed: [] } });
        await card(page, 88).getByRole('checkbox').check();
        await card(page, 86).getByRole('checkbox').check();
        await card(page, 85).getByRole('checkbox').check();
        await bulk(page).getByRole('button', { name: 'Mark read' }).click();
        await expect(page.getByText('1 unread · 4 total')).toBeVisible();
        await expect(card(page, 88).locator('[data-inbox-unread-badge]')).toHaveCount(0);
        await expect(toolbar(page)).toContainText('0 selected');
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/notifications/read', query: '', body: { ids: [88, 85] } }]);
    });

    test('discards selected notifications in one batch', async ({ page }) => {
        const log = await openInbox(page, { 'POST /api/notifications/discard': { discarded: [88, 87], failed: [] } });
        await card(page, 88).getByRole('checkbox').check();
        await card(page, 87).getByRole('checkbox').check();
        await bulk(page).getByRole('button', { name: 'Discard' }).click();
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(2);
        await expect(page.getByText('1 unread · 2 total')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/notifications/discard', query: '', body: { ids: [88, 87] } }]);
    });

    test('discards every notification without a question when all are selected', async ({ page }) => {
        const log = await openInbox(page, { 'POST /api/notifications/discard': { discarded: [88, 87, 86, 85], failed: [] } });
        await toolbar(page).getByRole('checkbox', { name: 'Select all' }).check();
        await bulk(page).getByRole('button', { name: 'Discard' }).click();
        await expect(page.getByRole('heading', { name: 'No notifications' })).toBeVisible();
        await expect(page.getByRole('dialog')).toHaveCount(0);
        await expect(toastText(page, '4 notifications discarded.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/notifications/discard', query: '', body: { ids: [88, 87, 86, 85] } }]);
    });

    test('drops notifications that are already gone and keeps those that failed', async ({ page }) => {
        await openInbox(page, {
            'POST /api/notifications/discard': { discarded: [], failed: [{ id: 88, code: 'unknown-notification', message: 'No such notification' }] }
        });
        await card(page, 88).getByRole('checkbox').check();
        await bulk(page).getByRole('button', { name: 'Discard' }).click();
        await expect(card(page, 88)).toHaveCount(0);
        await expect(toastText(page, 'New score on Snake is no longer in your inbox.')).toBeVisible();
    });

    test('keeps the notifications and says so when discarding fails', async ({ page }) => {
        await openInbox(page, { 'POST /api/notifications/discard': ERROR(500, 'internal-error', 'Failed') });
        await card(page, 88).getByRole('checkbox').check();
        await card(page, 87).getByRole('checkbox').check();
        await bulk(page).getByRole('button', { name: 'Discard' }).click();
        await expect(toastText(page, '2 notifications could not be discarded. Try again.')).toBeVisible();
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(4);
    });

    test('shows new notifications while it stays open, keeping the selection', async ({ page }) => {
        await page.clock.install();
        let notes = [REMOVED, GAME];
        await openInbox(page, { 'GET /api/notifications': () => notes });
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(2);
        await card(page, 86).getByRole('checkbox').check();
        notes = [SCORE, REMOVED, GAME];
        await page.clock.runFor(61_000);
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(3);
        await expect(page.getByText('2 unread · 3 total')).toBeVisible();
        await expect(card(page, 86).getByRole('checkbox')).toBeChecked();
        await expect(toolbar(page)).toContainText('1 selected');
    });
});
