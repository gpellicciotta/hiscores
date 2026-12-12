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
const find = page => page.getByRole('searchbox', { name: 'Find in the recycle bin' });
const menuButton = page => page.getByRole('button', { name: 'Recycle bin actions' });

// Days ago and days left count calendar days, so the clock and the time zone are fixed.
test.use({ timezoneId: 'UTC' });
test.beforeEach(async ({ page }) => {
    await page.clock.setFixedTime(new Date('2026-11-25T12:00:00Z'));
});

test.describe('recycle bin', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/bin');
        await expect(page.getByRole('heading', { name: 'Sign in to see your recycle bin' })).toBeVisible();
    });

    test('lists the deleted games and scores with the days left, and no Danger zone', async ({ page }) => {
        const log = await openBin(page);
        await expect(page.getByRole('heading', { name: 'Recycle bin', level: 1 })).toBeVisible();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(3);
        await expect(page.locator('.bin__info')).toContainText('3 entries');
        await expect(page.locator('.bin__note')).toHaveText('Deleted games and scores stay here for 30 days.');
        await expect(row(page, 'game', 5)).toContainText('Tetris');
        await expect(row(page, 'game', 5)).toContainText('25 days left');
        await expect(row(page, 'score', 12)).toContainText('29 days left');
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toHaveCount(0);
        await expect(page.getByRole('button', { name: 'Close the recycle bin' })).toBeVisible();
        expect(log.requests).toContain('GET /api/recycle-bin');
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    });

    test('shows the deletion day beside the days left on a wide screen only', async ({ page }, testInfo) => {
        await openBin(page);
        const deleted = row(page, 'game', 5).locator('.bin-row__deleted');
        if (testInfo.project.name.startsWith('mobile')) {
            await expect(deleted).toBeHidden();
        }
        else {
            await expect(deleted).toHaveText('Deleted 5 days ago · ');
        }
    });

    test('shows an empty state and no menu for an empty bin', async ({ page }) => {
        await openBin(page, {}, []);
        await expect(page.getByText('The recycle bin is empty.')).toBeVisible();
        await expect(find(page)).toBeHidden();
        await expect(menuButton(page)).toHaveCount(0);
    });

    test('offers a retry when the bin cannot be loaded', async ({ page }) => {
        await openBin(page, { 'GET /api/recycle-bin': ERROR(500, 'internal-error', 'Failed') });
        await expect(page.getByText('The recycle bin could not be loaded. Try again.')).toBeVisible();
        await expect(page.getByRole('button', { name: 'Retry' })).toBeVisible();
    });

    test('finds entries by text, counts the matches, and resets', async ({ page }) => {
        await openBin(page);
        await find(page).fill('snake');
        await expect(page.locator('li[data-bin-id]')).toHaveCount(2);
        await expect(page.locator('.bin__info')).toContainText('2 of 3 entries');
        await find(page).fill('pacman');
        await expect(page.getByText('Nothing in the recycle bin matches "pacman".')).toBeVisible();
        await page.getByRole('button', { name: 'Reset' }).click();
        await expect(page.locator('li[data-bin-id]')).toHaveCount(3);
        await expect(find(page)).toHaveValue('');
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

    test('filters entries and restores a selection in one batch', async ({ page }) => {
        let restored = false;
        const log = await openBin(page, {
            'GET /api/recycle-bin': () => (restored ? [TETRIS] : [HILDE, ANTON, TETRIS]),
            'POST /api/recycle-bin/restore': () => {
                restored = true;
                return { games: 0, scores: 2, restored: [{ type: 'score', id: 12 }, { type: 'score', id: 14 }], failed: [] };
            }
        });
        await find(page).fill('snake');
        await expect(page.locator('li[data-bin-id]')).toHaveCount(2);
        await page.getByRole('checkbox', { name: 'Select all' }).check();
        await expect(page.getByText('2 selected')).toBeVisible();
        await expect(row(page, 'score', 12).getByRole('button', { name: /^Restore/ })).toHaveCount(0);
        await page.getByRole('button', { name: 'Restore 2' }).click();
        await expect(toastText(page, 'Restored 2 scores.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/recycle-bin/restore', query: '', body: { entries: [{ type: 'score', id: 12 }, { type: 'score', id: 14 }] } }]);
    });

    test('restores the matches of the filter without a selection', async ({ page }) => {
        const log = await openBin(page, { 'POST /api/recycle-bin/restore': { games: 1, scores: 0, restored: [{ type: 'game', id: 5 }], failed: [] } });
        await page.getByLabel('Games', { exact: true }).check();
        await page.getByRole('button', { name: 'Restore 1' }).click();
        await expect(toastText(page, 'Restored 1 game.')).toBeVisible();
        expect(log.writes[0].body).toEqual({ entries: [{ type: 'game', id: 5 }] });
    });

    test('explains a selected entry that could not be restored', async ({ page }) => {
        await openBin(page, {
            'POST /api/recycle-bin/restore': { games: 0, scores: 1, restored: [{ type: 'score', id: 12 }], failed: [{ type: 'score', id: 14, code: 'does-not-place', message: 'No' }] }
        });
        await row(page, 'score', 12).getByRole('checkbox').check();
        await row(page, 'score', 14).getByRole('checkbox').check();
        await page.getByRole('button', { name: 'Restore 2' }).click();
        await expect(toastText(page, 'Restored 1 score. Anton · 3,650 in Snake could not be restored: it no longer places')).toBeVisible();
    });

    test('selects a range of rows with Shift', async ({ page }) => {
        await openBin(page);
        await row(page, 'score', 12).getByRole('checkbox').check();
        await row(page, 'game', 5).getByRole('checkbox').click({ modifiers: ['Shift'] });
        await expect(page.getByText('3 selected')).toBeVisible();
        await expect(page.getByRole('checkbox', { name: 'Select all' })).toBeChecked();
    });

    test('deletes a selection in one batch after an inline question', async ({ page }) => {
        const log = await openBin(page, { 'POST /api/recycle-bin/purge': { games: 1, scores: 5, purged: [{ type: 'game', id: 5 }, { type: 'score', id: 12 }], failed: [] } });
        await row(page, 'game', 5).getByRole('checkbox').check();
        await row(page, 'score', 12).getByRole('checkbox').check();
        await page.getByRole('button', { name: 'Delete 2 permanently' }).click();
        const question = page.getByRole('group', { name: 'Delete the selection permanently' });
        await expect(question).toContainText('Permanently delete 1 game and 1 score? This cannot be undone.');
        await expect(question.getByRole('button', { name: 'Keep' })).toBeFocused();
        await question.getByRole('button', { name: 'Delete all' }).click();
        await expect(toastText(page, 'Deleted 1 game and 5 scores permanently.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/recycle-bin/purge', query: '', body: { entries: [{ type: 'score', id: 12 }, { type: 'game', id: 5 }] } }]);
    });

    test('keeps the selection when the bulk question is answered with Escape', async ({ page }) => {
        const log = await openBin(page);
        await row(page, 'game', 5).getByRole('checkbox').check();
        await page.getByRole('button', { name: 'Delete 1 permanently' }).click();
        await page.keyboard.press('Escape');
        await expect(page.getByRole('group', { name: 'Delete the selection permanently' })).toHaveCount(0);
        await expect(page.getByRole('button', { name: 'Delete 1 permanently' })).toBeFocused();
        await expect(page).toHaveURL(/#\/bin$/);
        expect(log.writes).toEqual([]);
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
        await expect(page.locator('.bin__info')).toContainText('2 entries');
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

    test('fits the row question inside the screen and hides Restore while it asks', async ({ page }) => {
        await openBin(page, {}, [HILDE, ANTON, { ...TETRIS, description: 'Tetris Championship Edition Deluxe' }]);
        const target = row(page, 'score', 12);
        await target.getByRole('button', { name: 'Delete Hilde · 4,200 in Snake permanently' }).click();
        await expect(target.getByText('Delete this for good?')).toBeVisible();
        await expect(target.getByRole('button', { name: 'Restore Hilde · 4,200 in Snake' })).toBeHidden();
        const fit = await page.evaluate(() => {
            const main = document.querySelector('#main');
            const question = document.querySelector('li[data-bin-id="12"] .inline-confirm:not([hidden])');
            const edges = [...question.querySelectorAll('button')].map(answer => answer.getBoundingClientRect());
            return {
                overflow: main.scrollWidth - main.clientWidth,
                inside: edges.every(edge => edge.left >= 0 && edge.right <= window.innerWidth)
            };
        });
        expect(fit).toEqual({ overflow: 0, inside: true });
    });

    test('keeps an open row question and its focus when the rows redraw past midnight', async ({ page }) => {
        await page.clock.install({ time: new Date('2026-11-25T23:59:30Z') });
        await openBin(page);
        const target = row(page, 'game', 5);
        await expect(target).toContainText('25 days left');
        await target.getByRole('button', { name: 'Delete Tetris permanently' }).click();
        const question = target.getByRole('group', { name: 'Delete Tetris permanently' });
        await expect(question).toBeFocused();
        await page.clock.runFor(61_000);
        await expect(target).toContainText('24 days left');
        await expect(question).toBeVisible();
        await expect(question).toBeFocused();
        await target.getByRole('button', { name: 'Keep' }).focus();
        await page.clock.fastForward(86_400_000);
        await expect(target).toContainText('23 days left');
        await expect(target.getByRole('button', { name: 'Keep' })).toBeFocused();
        await page.keyboard.press('Escape');
        await expect(question).toBeHidden();
        await expect(target.getByRole('button', { name: 'Delete Tetris permanently' })).toBeFocused();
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

    test('keeps the row and reports a failed permanent deletion', async ({ page }) => {
        await openBin(page, { 'DELETE /api/recycle-bin/scores/12': ERROR(500, 'internal-error', 'Failed') });
        const target = row(page, 'score', 12);
        await target.getByRole('button', { name: 'Delete Hilde · 4,200 in Snake permanently' }).click();
        await target.getByRole('button', { name: 'Delete', exact: true }).click();
        await expect(toastText(page, 'Hilde · 4,200 in Snake could not be deleted. Try again.')).toBeVisible();
        await expect(target).toBeVisible();
    });

    test('empties the bin from the three-dot menu after an inline question', async ({ page }) => {
        let emptied = false;
        const log = await openBin(page, {
            'GET /api/recycle-bin': () => (emptied ? [] : [HILDE, ANTON, TETRIS]),
            'DELETE /api/recycle-bin': () => {
                emptied = true;
                return { games: 1, scores: 2 };
            }
        });
        await menuButton(page).click();
        await page.getByRole('menuitem', { name: 'Empty recycle bin' }).click();
        const question = page.getByRole('group', { name: 'Empty recycle bin' });
        await expect(question).toContainText('Permanently delete 1 game and 2 scores? This cannot be undone.');
        await question.getByRole('button', { name: 'Delete all' }).click();
        await expect(toastText(page, 'Recycle bin emptied: 1 game and 2 scores deleted permanently.')).toBeVisible();
        await expect(page.getByText('The recycle bin is empty.')).toBeVisible();
        await expect(menuButton(page)).toHaveCount(0);
        expect(log.writes).toEqual([{ method: 'DELETE', path: '/api/recycle-bin', query: '?before=2026-11-24T10%3A20%3A01Z', body: null }]);
    });

    test('keeps everything and returns to the menu button when emptying is kept', async ({ page }) => {
        const log = await openBin(page);
        await menuButton(page).click();
        await page.getByRole('menuitem', { name: 'Empty recycle bin' }).click();
        await page.getByRole('group', { name: 'Empty recycle bin' }).getByRole('button', { name: 'Keep' }).click();
        await expect(page.getByRole('group', { name: 'Empty recycle bin' })).toHaveCount(0);
        await expect(menuButton(page)).toBeFocused();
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
