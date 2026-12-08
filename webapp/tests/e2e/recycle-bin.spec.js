import { expect, test } from '@playwright/test';

const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const TETRIS = { type: 'game', id: 5, 'game-id': 5, description: 'Tetris', 'deletion-time': '2026-11-20T08:00:00Z', 'purge-time': '2026-12-20T08:00:00Z' };
const HILDE = { type: 'score', id: 12, 'game-id': 2, description: 'Hilde · 4,200 in Snake', 'deletion-time': '2026-11-24T10:20:00Z', 'purge-time': '2026-12-24T10:20:00Z' };
const ANTON = { type: 'score', id: 14, 'game-id': 2, description: 'Anton · 3,650 in Snake', 'deletion-time': '2026-11-23T09:00:00Z', 'purge-time': '2026-12-23T09:00:00Z' };
const ERROR = (status, code, message) => ({ status, json: { status: 'error', code, message } });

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
 * Show the recycle bin with entries.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown>} [extra] more answers of the mocked API
 * @param {object[]} [entries] the entries the server lists
 * @returns {Promise<{requests: string[], writes: object[]}>} the log of the mocked API
 */
async function openBin(page, extra = {}, entries = [HILDE, ANTON, TETRIS]) {
    await signInAs(page);
    const log = await mockApi(page, { 'GET /api/recycle-bin': entries, ...extra });
    await page.goto('/#/bin');
    return log;
}

const row = (page, type, id) => page.locator(`li[data-bin-type="${type}"][data-bin-id="${id}"]`);

test.describe('recycle bin', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/bin');
        await expect(page.getByRole('heading', { name: 'Sign in to see your recycle bin' })).toBeVisible();
    });

    test('lists the deleted games and scores with their deletion and purge days', async ({ page }) => {
        const log = await openBin(page);
        await expect(page.getByRole('heading', { name: 'Recycle bin', level: 1 })).toBeVisible();
        await expect(page.getByText('3 entries · deleted games and scores stay here for 30 days')).toBeVisible();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(3);
        await expect(row(page, 'game', 5)).toContainText('Tetris');
        await expect(row(page, 'game', 5)).toContainText('Game');
        await expect(row(page, 'game', 5)).toContainText('Purged on');
        await expect(row(page, 'score', 12)).toContainText('Hilde · 4,200 in Snake');
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toBeVisible();
        expect(log.requests).toContain('GET /api/recycle-bin');
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    });

    test('starts the second line of a row at the same position as the first', async ({ page }) => {
        await openBin(page);
        const main = row(page, 'score', 12).locator('.row__main');
        const left = locator => locator.evaluate(element => element.getBoundingClientRect().left);
        expect(await left(main.locator('strong'))).toBe(await left(main.locator('.row-meta')));
    });

    test('shows an empty state and no Danger zone for an empty bin', async ({ page }) => {
        await openBin(page, {}, []);
        await expect(page.getByRole('heading', { name: 'The recycle bin is empty' })).toBeVisible();
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toHaveCount(0);
    });

    test('offers a retry when the bin cannot be loaded', async ({ page }) => {
        await openBin(page, { 'GET /api/recycle-bin': ERROR(500, 'internal-error', 'Failed') });
        await expect(page.getByText('The recycle bin could not be loaded. Try again.')).toBeVisible();
        await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
    });

    test('filters the entries by type', async ({ page }) => {
        await openBin(page);
        await page.getByLabel('Games', { exact: true }).check();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(1);
        await expect(row(page, 'game', 5)).toBeVisible();
        await page.getByLabel('Scores', { exact: true }).check();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(2);
        await page.getByLabel('All', { exact: true }).check();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(3);
    });

    test('restores a game with undo-delete and removes its row', async ({ page }) => {
        const log = await openBin(page, { 'PUT /api/games/5': { id: 5, name: 'Tetris', 'deletion-time': null } });
        await row(page, 'game', 5).getByRole('button', { name: 'Restore Tetris' }).click();
        await expect(toastText(page, 'Tetris restored. It is back in My games.')).toBeVisible();
        await expect(row(page, 'game', 5)).toHaveCount(0);
        expect(log.writes).toEqual([{ method: 'PUT', path: '/api/games/5', query: '', body: { 'undo-delete': true } }]);
    });

    test('restores a score with POST restore and removes its row', async ({ page }) => {
        const log = await openBin(page, { 'POST /api/games/2/scores/12/restore': { id: 12, rank: 2 } });
        await row(page, 'score', 12).getByRole('button', { name: 'Restore Hilde · 4,200 in Snake' }).click();
        await expect(toastText(page, 'Hilde · 4,200 in Snake restored. It is back on the leaderboard.')).toBeVisible();
        await expect(row(page, 'score', 12)).toHaveCount(0);
        await expect(page.getByText('2 entries · deleted games and scores stay here for 30 days')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/games/2/scores/12/restore', query: '', body: null }]);
    });

    test('reports does-not-place in a toast and keeps the row', async ({ page }) => {
        await openBin(page, { 'POST /api/games/2/scores/14/restore': ERROR(409, 'does-not-place', 'Does not place') });
        await row(page, 'score', 14).getByRole('button', { name: 'Restore Anton · 3,650 in Snake' }).click();
        await expect(toastText(page, 'Anton · 3,650 in Snake could not be restored: it no longer places on the leaderboard of its game.')).toBeVisible();
        await expect(row(page, 'score', 14)).toBeVisible();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(3);
    });

    test('keeps the row and says so when the game of a score is deleted', async ({ page }) => {
        await openBin(page, { 'POST /api/games/2/scores/12/restore': ERROR(409, 'game-deleted', 'Game deleted') });
        await row(page, 'score', 12).getByRole('button', { name: 'Restore Hilde · 4,200 in Snake' }).click();
        await expect(toastText(page, 'its game is in the recycle bin. Restore the game first.')).toBeVisible();
        await expect(row(page, 'score', 12)).toBeVisible();
    });

    test('keeps the entry when its deletion is confirmed away', async ({ page }) => {
        const log = await openBin(page);
        const target = row(page, 'game', 5);
        await target.getByRole('button', { name: 'Delete Tetris permanently' }).click();
        await expect(target.getByText('Delete this for good?')).toBeVisible();
        await target.getByRole('button', { name: 'Keep' }).click();
        await expect(target.getByText('Delete this for good?')).toBeHidden();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(3);
        expect(log.writes).toEqual([]);
    });

    test('deletes a game for good after an inline confirmation', async ({ page }) => {
        const log = await openBin(page, { 'DELETE /api/recycle-bin/games/5': { games: 1, scores: 4 } });
        const target = row(page, 'game', 5);
        await target.getByRole('button', { name: 'Delete Tetris permanently' }).click();
        await target.getByRole('button', { name: 'Delete', exact: true }).click();
        await expect(toastText(page, 'Tetris deleted permanently.')).toBeVisible();
        await expect(target).toHaveCount(0);
        expect(log.writes).toEqual([{ method: 'DELETE', path: '/api/recycle-bin/games/5', query: '', body: null }]);
    });

    test('deletes a score for good after an inline confirmation', async ({ page }) => {
        const log = await openBin(page, { 'DELETE /api/recycle-bin/scores/12': { games: 0, scores: 1 } });
        const target = row(page, 'score', 12);
        await target.getByRole('button', { name: 'Delete Hilde · 4,200 in Snake permanently' }).click();
        await target.getByRole('button', { name: 'Delete', exact: true }).click();
        await expect(toastText(page, 'Hilde · 4,200 in Snake deleted permanently.')).toBeVisible();
        await expect(target).toHaveCount(0);
        expect(log.writes).toEqual([{ method: 'DELETE', path: '/api/recycle-bin/scores/12', query: '', body: null }]);
    });

    test('keeps the row and reports a failed permanent deletion', async ({ page }) => {
        await openBin(page, { 'DELETE /api/recycle-bin/scores/12': ERROR(500, 'internal-error', 'Failed') });
        const target = row(page, 'score', 12);
        await target.getByRole('button', { name: 'Delete Hilde · 4,200 in Snake permanently' }).click();
        await target.getByRole('button', { name: 'Delete', exact: true }).click();
        await expect(toastText(page, 'Hilde · 4,200 in Snake could not be deleted. Try again.')).toBeVisible();
        await expect(target).toBeVisible();
    });

    test('empties the bin from the Danger zone after a confirmation', async ({ page }) => {
        let emptied = false;
        const log = await openBin(page, {
            'GET /api/recycle-bin': () => (emptied ? [] : [HILDE, ANTON, TETRIS]),
            'DELETE /api/recycle-bin': () => {
                emptied = true;
                return { games: 1, scores: 2 };
            }
        });
        await page.getByRole('button', { name: 'Empty recycle bin' }).click();
        const dialog = page.getByRole('dialog', { name: 'Empty the recycle bin?' });
        await expect(dialog).toContainText('1 game and 2 scores');
        await dialog.getByRole('button', { name: 'Delete all' }).click();
        await expect(toastText(page, 'Recycle bin emptied: 1 game and 2 scores deleted permanently.')).toBeVisible();
        await expect(page.getByRole('heading', { name: 'The recycle bin is empty' })).toBeVisible();
        expect(log.writes).toEqual([{ method: 'DELETE', path: '/api/recycle-bin', query: '?before=2026-11-24T10%3A20%3A01Z', body: null }]);
    });

    test('keeps everything when emptying is cancelled', async ({ page }) => {
        const log = await openBin(page);
        await page.getByRole('button', { name: 'Empty recycle bin' }).click();
        await page.getByRole('dialog').getByRole('button', { name: 'Keep' }).click();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(3);
        expect(log.writes).toEqual([]);
    });

    test('the account menu links to the recycle bin', async ({ page }) => {
        await openBin(page);
        await page.locator('.account-menu__button').click();
        await page.getByRole('menuitem', { name: 'Recycle bin' }).click();
        await expect(page).toHaveURL(/#\/bin$/);
    });
});
