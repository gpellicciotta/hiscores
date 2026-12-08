import { expect, test } from '@playwright/test';

const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const ERROR = (status, code, message) => ({ status, json: { status: 'error', code, message } });
/** A `Result` body, which the mock must send as a `200` because its own `status` field is no HTTP status. */
const RESULT = message => ({ status: 200, json: { status: 'ok', message } });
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

test.describe('inbox', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/inbox');
        await expect(page.getByRole('heading', { name: 'Sign in to see your inbox' })).toBeVisible();
    });

    test('lists each notification as a card with its title, message, time, and unread mark', async ({ page }) => {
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

    test('shows an empty state and no Danger zone without notifications', async ({ page }) => {
        await openInbox(page, {}, []);
        await expect(page.getByRole('heading', { name: 'No notifications' })).toBeVisible();
        await expect(page.getByText('Messages about your games and scores show here.')).toBeVisible();
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toBeHidden();
    });

    test('offers a retry when the inbox cannot be loaded', async ({ page }) => {
        await openInbox(page, { 'GET /api/notifications': ERROR(500, 'internal-error', 'Failed') });
        await expect(page.getByText('The inbox could not be loaded. Try again.')).toBeVisible();
        await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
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

    test('offers no Open link for a notification without an action-url', async ({ page }) => {
        await openInbox(page);
        await expect(card(page, 85).getByRole('link')).toHaveCount(0);
        await expect(card(page, 85).getByRole('button', { name: 'Mark read: Welcome to Hiscores' })).toBeVisible();
    });

    test('marks a notification read without leaving the inbox', async ({ page }) => {
        const log = await openInbox(page, { 'POST /api/notifications/85/read': readResult(PLAIN) });
        await card(page, 85).getByRole('button', { name: 'Mark read: Welcome to Hiscores' }).click();
        await expect(card(page, 85).locator('[data-inbox-unread-badge]')).toHaveCount(0);
        await expect(page.getByText('2 unread · 4 total')).toBeVisible();
        await expect(page).toHaveURL(/#\/inbox$/);
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/notifications/85/read', query: '', body: null }]);
    });

    test('keeps the notification unread and says so when marking it read fails', async ({ page }) => {
        await openInbox(page, { 'POST /api/notifications/85/read': ERROR(500, 'internal-error', 'Failed') });
        await card(page, 85).getByRole('button', { name: 'Mark read: Welcome to Hiscores' }).click();
        await expect(toastText(page, 'Welcome to Hiscores could not be marked read. Try again.')).toBeVisible();
        await expect(card(page, 85).locator('[data-inbox-unread-badge]')).toHaveText('Unread');
    });

    test('discards one notification and moves the focus to the next card', async ({ page }) => {
        const log = await openInbox(page, { 'DELETE /api/notifications/88': RESULT('Notification #88 has been discarded') });
        await card(page, 88).getByRole('button', { name: 'Discard: New score on Snake' }).click();
        await expect(card(page, 88)).toHaveCount(0);
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(3);
        await expect(page.getByText('2 unread · 3 total')).toBeVisible();
        await expect(card(page, 87).locator('[data-inbox-action]').first()).toBeFocused();
        expect(log.writes).toEqual([{ method: 'DELETE', path: '/api/notifications/88', query: '', body: null }]);
    });

    test('keeps the notification and says so when discarding fails', async ({ page }) => {
        await openInbox(page, { 'DELETE /api/notifications/88': ERROR(500, 'internal-error', 'Failed') });
        await card(page, 88).getByRole('button', { name: 'Discard: New score on Snake' }).click();
        await expect(toastText(page, 'New score on Snake could not be discarded. Try again.')).toBeVisible();
        await expect(card(page, 88)).toBeVisible();
    });

    test('drops a notification that is already gone', async ({ page }) => {
        await openInbox(page, { 'DELETE /api/notifications/88': ERROR(404, 'unknown-notification', 'Unknown') });
        await card(page, 88).getByRole('button', { name: 'Discard: New score on Snake' }).click();
        await expect(card(page, 88)).toHaveCount(0);
        await expect(toastText(page, 'New score on Snake is no longer in your inbox.')).toBeVisible();
    });

    test('marks the selected notifications read and discards them in bulk', async ({ page }) => {
        const log = await openInbox(page, {
            'POST /api/notifications/88/read': readResult(SCORE),
            'POST /api/notifications/87/read': readResult(REMOVED),
            'DELETE /api/notifications/86': RESULT('Discarded')
        });
        await page.getByLabel('Select New score on Snake').check();
        await page.getByLabel('Select Score removed').check();
        await page.getByRole('button', { name: 'Mark read', exact: true }).first().click();
        await expect(page.getByText('1 unread · 4 total')).toBeVisible();
        await page.getByLabel('Select Game moved to the recycle bin').check();
        await page.getByRole('group', { name: 'Bulk actions' }).getByRole('button', { name: 'Discard' }).click();
        await expect(card(page, 86)).toHaveCount(0);
        expect(log.writes.map(write => `${write.method} ${write.path}`).sort()).toEqual([
            'DELETE /api/notifications/86', 'POST /api/notifications/87/read', 'POST /api/notifications/88/read'
        ]);
    });

    test('clears all notifications from the Danger zone after a confirmation', async ({ page }) => {
        const log = await openInbox(page, { 'POST /api/notifications/clear-all': RESULT('4 notifications discarded') });
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toBeVisible();
        await page.getByRole('button', { name: 'Clear all' }).click();
        const dialog = page.getByRole('dialog', { name: 'Clear the inbox?' });
        await expect(dialog).toContainText('4 notifications');
        await dialog.getByRole('button', { name: 'Clear all' }).click();
        await expect(toastText(page, '4 notifications discarded.')).toBeVisible();
        await expect(page.getByRole('heading', { name: 'No notifications' })).toBeVisible();
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toBeHidden();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/notifications/clear-all', query: '', body: null }]);
    });

    test('keeps everything when clearing is cancelled', async ({ page }) => {
        const log = await openInbox(page);
        await page.getByRole('button', { name: 'Clear all' }).click();
        await page.getByRole('dialog').getByRole('button', { name: 'Keep' }).click();
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(4);
        expect(log.writes).toEqual([]);
    });

    test('keeps the notifications and says so when clearing fails', async ({ page }) => {
        await openInbox(page, { 'POST /api/notifications/clear-all': ERROR(500, 'internal-error', 'Failed') });
        await page.getByRole('button', { name: 'Clear all' }).click();
        await page.getByRole('dialog').getByRole('button', { name: 'Clear all' }).click();
        await expect(toastText(page, 'The inbox could not be cleared. Try again.')).toBeVisible();
        await expect(page.locator('li[data-inbox-item]')).toHaveCount(4);
    });
});
