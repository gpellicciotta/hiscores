import { expect, test } from '@playwright/test';
import { ADMIN, mockApi, signedInAs, watch } from './support.js';

/**
 * Open a screen of the console as the admin, with every request answered by the mock API.
 * @param {import('@playwright/test').Page} page the page
 * @param {string} hash the route, such as `#/users`
 * @param {object} [options] the options of `mockApi`
 * @returns {Promise<{seen: {problems: string[], urls: string[]}, requests: Array<{line: string, headers: Record<string, string>, body: unknown}>, data: Record<string, unknown>}>} the watcher, the requests, and the data
 */
async function open(page, hash, options = {}) {
    const seen = watch(page);
    await signedInAs(page, ADMIN);
    const { requests, data } = await mockApi(page, options);
    await page.goto(`/admin/${hash}`);
    return { seen, requests, data };
}

/**
 * Tell how far the page is scrolled sideways beyond its width.
 * @param {import('@playwright/test').Page} page the page
 * @returns {Promise<number>} the overflow in pixels, zero or less when none
 */
const overflow = page => page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);

/**
 * Find the confirm button of an inline confirmation, which is named like its trigger and sits in a group with the confirmation's label.
 * @param {import('@playwright/test').Page | import('@playwright/test').Locator} scope where the confirmation is
 * @param {string} label the accessible name of the confirmation group
 * @returns {import('@playwright/test').Locator} the button that confirms
 */
const confirmButton = (scope, label) => scope.getByRole('group', { name: label }).locator('[data-inline-confirm-answer="yes"]');

test.describe('Overview', () => {
    test('shows the server facts of GET /api/status and links the version to the changelog', async ({ page }, testInfo) => {
        const { seen, requests } = await open(page, '#/overview');
        const facts = page.locator('[data-admin-overview] .list--facts');
        await expect(facts).toContainText('Running');
        await expect(facts).toContainText('1 day');
        await expect(facts).toContainText('test');
        await expect(facts).toContainText('Connected');
        await expect(facts).toContainText('version 0.1.0');
        await expect(page.locator('[data-fact="logged-in-sessions"]')).toHaveText('4');
        await expect(facts).toContainText('http://localhost:8080/api');
        await expect(page.getByText('Active sessions')).toBeVisible();
        expect(requests.filter(request => request.line === 'GET /api/status')).toHaveLength(1);
        expect(await overflow(page)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: testInfo.outputPath('overview.png') });
        await facts.getByRole('link', { name: '0.1.0-pre' }).click();
        await expect(page).toHaveURL(/#\/changelog$/u);
        await expect(page.getByRole('heading', { name: 'Changelog', level: 1 })).toBeVisible();
        expect(seen.problems).toEqual([]);
    });

    test('polls the status every 30 seconds while visible', async ({ page }) => {
        await page.clock.install();
        const { requests } = await open(page, '#/overview');
        await expect(page.locator('[data-fact="logged-in-sessions"]')).toHaveText('4');
        await page.clock.fastForward(30_500);
        await expect.poll(() => requests.filter(request => request.line === 'GET /api/status').length).toBe(2);
    });

    test('warns when the database is not connected', async ({ page }) => {
        const { data } = await mockApi(page);
        data.status['repository-status'] = 'not connected';
        data.status['repository-version'] = null;
        await signedInAs(page, ADMIN);
        await page.goto('/admin/#/overview');
        await expect(page.getByText('The database is not connected.')).toBeVisible();
        await expect(page.locator('[data-fact="repository"]')).toContainText('Not connected');
    });
});

test.describe('Users', () => {
    test('lists every account with its roles, last activity, and state', async ({ page }, testInfo) => {
        const { seen, requests } = await open(page, '#/users');
        const rows = page.locator('[data-admin-users-row]');
        await expect(rows).toHaveCount(3);
        await expect(page.getByRole('columnheader')).toHaveText(['ID', 'Name', 'Email', 'Roles', 'Last active', 'Status']);
        await expect(rows.nth(0)).toContainText('Alex North');
        await expect(rows.nth(0)).toContainText('admin');
        await expect(rows.nth(1)).toContainText('hilde@example.com');
        await expect(rows.nth(2)).toContainText('Marked for deletion');
        await expect(rows.nth(2)).toContainText('Never');
        expect(requests.find(request => request.line === 'GET /api/users')).toBeTruthy();
        expect(await overflow(page)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: testInfo.outputPath('users.png') });
        expect(seen.problems).toEqual([]);
    });

    test('sets the name on the text line of the other cells and starts it at the header', async ({ page }) => {
        await open(page, '#/users');
        const rows = page.locator('[data-admin-users-row]');
        await expect(rows).toHaveCount(3);
        const { tops, left } = await page.evaluate(() => {
            // The box of the first text of a cell, not of the cell: a padded link button moves its text, not its box.
            const textRange = cell => {
                const range = document.createRange();
                range.selectNodeContents(cell);
                const walker = document.createTreeWalker(cell, NodeFilter.SHOW_TEXT, { acceptNode: node => (node.textContent.trim() ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_REJECT) });
                range.selectNodeContents(walker.nextNode());
                return range;
            };
            const top = cell => textRange(cell).getBoundingClientRect().top;
            const left = cell => textRange(cell).getBoundingClientRect().left;
            const header = [...document.querySelectorAll('[role="columnheader"], th')].find(cell => cell.textContent.trim() === 'Name');
            return {
                tops: [...document.querySelectorAll('[data-admin-users-row]')].map(row => [...row.children].map(top)),
                left: [left(header), ...[...document.querySelectorAll('[data-admin-users-row]')].map(row => left(row.children[1]))]
            };
        });
        for (const row of tops) {
            // The name (second cell) shares the text line of the ID and the email.
            expect(Math.abs(row[1] - row[0])).toBeLessThanOrEqual(3);
            expect(Math.abs(row[1] - row[2])).toBeLessThanOrEqual(3);
        }
        for (const edge of left.slice(1)) {
            expect(Math.abs(edge - left[0])).toBeLessThanOrEqual(1);
        }
    });

    test('filters the loaded rows in the browser by text and state', async ({ page }) => {
        const { requests } = await open(page, '#/users');
        const rows = page.locator('[data-admin-users-row]');
        await expect(rows).toHaveCount(3);
        const before = requests.length;
        await page.getByRole('searchbox', { name: 'Filter users' }).fill('hilde');
        await expect(rows).toHaveCount(1);
        await page.getByRole('searchbox', { name: 'Filter users' }).fill('');
        await page.getByLabel('Status', { exact: true }).selectOption('marked');
        await expect(rows).toHaveCount(1);
        await expect(rows.first()).toContainText('Morgan Lee');
        await page.getByRole('searchbox', { name: 'Filter users' }).fill('zzz');
        await expect(page.getByText('No user matches these filters.')).toBeVisible();
        expect(requests.length).toBe(before);
    });

    test('edits a profile in the side panel with PUT /api/users/{id}', async ({ page }) => {
        const { seen, requests } = await open(page, '#/users');
        await page.getByRole('link', { name: 'Hilde Jansen' }).click();
        await expect(page).toHaveURL(/#\/users\/3/u);
        const panel = page.locator('[data-admin-users-panel]');
        await expect(panel.getByRole('heading', { name: 'Hilde Jansen', level: 2 })).toBeVisible();
        await panel.getByLabel('Name').fill('Hilde J.');
        await panel.getByRole('button', { name: 'Save changes' }).click();
        await expect(panel.getByText('Changes saved.')).toBeVisible();
        const put = requests.find(request => request.line === 'PUT /api/users/3');
        expect(put.body).toEqual({ name: 'Hilde J.' });
        await expect(page.locator('[data-admin-users-row][data-user-id="3"]')).toContainText('Hilde J.');
        expect(seen.problems).toEqual([]);
    });

    test('marks an account for deletion behind a confirmation, and restores it', async ({ page }) => {
        const { requests } = await open(page, '#/users/3');
        const panel = page.locator('[data-admin-users-panel]');
        await expect(panel.getByRole('heading', { name: 'Danger zone' })).toBeVisible();
        await panel.getByRole('button', { name: 'Mark for deletion' }).click();
        expect(requests.some(request => request.line === 'PUT /api/users/3')).toBe(false);
        await confirmButton(panel, 'Confirm marking for deletion').click();
        await expect.poll(() => requests.find(request => request.line === 'PUT /api/users/3')?.body).toEqual({ delete: true });
        await panel.getByRole('button', { name: 'Restore account' }).click();
        await confirmButton(panel, 'Confirm restoring account').click();
        await expect.poll(() => requests.filter(request => request.line === 'PUT /api/users/3').map(request => request.body)).toEqual([{ delete: true }, { 'undo-delete': true }]);
    });

    test('deletes an account for good behind a confirmation', async ({ page }) => {
        const { requests } = await open(page, '#/users/4');
        const panel = page.locator('[data-admin-users-panel]');
        await panel.getByRole('button', { name: 'Delete permanently' }).click();
        await confirmButton(panel, 'Confirm permanent deletion').click();
        await expect.poll(() => requests.some(request => request.line === 'DELETE /api/users/4')).toBe(true);
        await expect(page.locator('[data-admin-users-row]')).toHaveCount(2);
    });

    test('never lets an admin mark or delete their own account', async ({ page }) => {
        await open(page, '#/users/1');
        const panel = page.locator('[data-admin-users-panel]');
        await expect(panel.getByRole('heading', { name: 'Alex North', level: 2 })).toBeVisible();
        await expect(panel.getByRole('button', { name: 'Mark for deletion' })).toBeDisabled();
        await expect(panel.getByRole('button', { name: 'Delete permanently' })).toBeDisabled();
        await expect(panel.getByText('You cannot mark or delete your own account.')).toBeVisible();
    });
});

test.describe('Games', () => {
    test('lists the games of all owners with their score counts', async ({ page }, testInfo) => {
        const { seen, requests } = await open(page, '#/games');
        const rows = page.locator('[data-admin-games-row]');
        await expect(rows).toHaveCount(3);
        await expect(page.getByRole('columnheader')).toHaveText(['ID', 'Name', 'Owner', 'Score count', 'Created', 'Details']);
        await expect(rows.nth(0)).toContainText('Snake');
        await expect(rows.nth(0)).toContainText('Hilde Jansen');
        await expect(rows.nth(0).locator('td').nth(2)).toHaveText('25');
        expect(requests.find(request => request.line === 'GET /api/games')).toBeTruthy();
        expect(await overflow(page)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: testInfo.outputPath('games.png') });
        expect(seen.problems).toEqual([]);
    });

    test('filters the loaded rows in the browser by game or owner name', async ({ page }) => {
        const { requests } = await open(page, '#/games');
        const rows = page.locator('[data-admin-games-row]');
        await expect(rows).toHaveCount(3);
        const before = requests.length;
        await page.getByRole('searchbox', { name: 'Filter games' }).fill('morgan');
        await expect(rows).toHaveCount(1);
        await expect(rows.first()).toContainText('Pong');
        await page.getByRole('searchbox', { name: 'Filter games' }).fill('zzz');
        await expect(page.getByText('No game or owner name matches this filter.')).toBeVisible();
        await page.getByRole('button', { name: 'Clear filter' }).click();
        await expect(rows).toHaveCount(3);
        expect(requests.length).toBe(before);
    });

    test('opens a panel with the facts and the add-score tokens, without showing their secrets', async ({ page }, testInfo) => {
        const { seen, requests } = await open(page, '#/games');
        await page.getByRole('button', { name: 'Details of Snake' }).click();
        const panel = page.locator('[data-admin-games-panel]');
        await expect(panel.getByRole('heading', { name: 'Snake', level: 2 })).toBeVisible();
        await expect(panel.locator('[data-admin-games-section="facts"]')).toContainText('Hilde Jansen');
        await expect(panel.locator('[data-admin-games-section="tokens"]')).toContainText('Token 245');
        await expect(panel.locator('[data-admin-games-section="tokens"]')).toContainText('Last used');
        await expect(panel.locator('[data-admin-games-section="tokens"]')).toContainText('Token 249');
        await expect(panel.locator('[data-admin-games-section="tokens"]')).toContainText('Never used');
        await expect(panel.getByText('secret-245')).toHaveCount(0);
        await expect(panel.getByRole('link', { name: 'Manage in Tokens' })).toHaveAttribute('href', '#/tokens');
        expect(requests.some(request => request.line === 'GET /api/games/2/add-score-tokens')).toBe(true);
        await page.screenshot({ path: testInfo.outputPath('games-details.png') });
        await panel.getByRole('button', { name: 'Close game details' }).click();
        await expect(panel).toHaveCount(0);
        await expect(page.getByRole('button', { name: 'Details of Snake' })).toBeFocused();
        expect(seen.problems).toEqual([]);
    });

    test('says when a game has no add-score tokens', async ({ page }) => {
        await open(page, '#/games');
        await page.getByRole('button', { name: 'Details of Pong' }).click();
        await expect(page.getByText('This game has no sharing tokens.')).toBeVisible();
    });

    test('deletes a game for good from the Danger zone behind a confirmation', async ({ page }) => {
        const { seen, requests } = await open(page, '#/games');
        await page.getByRole('button', { name: 'Details of Snake' }).click();
        const panel = page.locator('[data-admin-games-panel]');
        const danger = panel.locator('[data-admin-games-section="danger"]');
        await expect(danger.getByRole('heading', { name: 'Danger zone' })).toBeVisible();
        await danger.getByRole('button', { name: 'Delete permanently' }).click();
        await expect(danger).toContainText('Delete Snake permanently? This cannot be undone.');
        expect(requests.some(request => request.line === 'DELETE /api/games/2')).toBe(false);
        await confirmButton(danger, 'Confirm permanent deletion').click();
        await expect.poll(() => requests.some(request => request.line === 'DELETE /api/games/2')).toBe(true);
        await expect(panel).toHaveCount(0);
        await expect(page.locator('[data-admin-games-row]')).toHaveCount(2);
        await expect(page.getByRole('link', { name: 'Snake' })).toHaveCount(0);
        expect(seen.problems).toEqual([]);
    });
});

test.describe('Tokens', () => {
    test('lists session and add-score tokens, naming an add-score token after its game', async ({ page }, testInfo) => {
        const { seen, requests } = await open(page, '#/tokens');
        const rows = page.locator('[data-admin-sessions-row]');
        await expect(rows).toHaveCount(4);
        await expect(page.locator('[data-token-id="245"][data-admin-sessions-row]')).toContainText('Snake (game 2)');
        await expect(page.locator('[data-token-id="245"][data-admin-sessions-row]')).toContainText('add-score');
        await expect(page.locator('[data-token-id="92"][data-admin-sessions-row]')).toContainText('Hilde Jansen');
        await expect(page.locator('[data-token-id="199"][data-admin-sessions-row]')).toContainText('Expired');
        expect(requests.find(request => request.line === 'GET /api/tokens')).toBeTruthy();
        expect(await overflow(page)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: testInfo.outputPath('tokens.png') });
        expect(seen.problems).toEqual([]);
    });

    test('marks the own session as Your session and disables its Revoke button', async ({ page }) => {
        await open(page, '#/tokens');
        const own = page.locator('[data-token-id="91"][data-admin-sessions-row]');
        await expect(own).toContainText('Your session');
        await expect(own.getByRole('button', { name: 'Revoke token 91' })).toBeDisabled();
        await expect(page.getByRole('button', { name: 'Revoke token 92' })).toBeEnabled();
    });

    test('filters by type and state in the browser', async ({ page }) => {
        await open(page, '#/tokens');
        const rows = page.locator('[data-admin-sessions-row]');
        await expect(rows).toHaveCount(4);
        await page.getByLabel('Type', { exact: true }).selectOption('add-score');
        await expect(rows).toHaveCount(2);
        await page.getByLabel('State', { exact: true }).selectOption('expired');
        await expect(rows).toHaveCount(1);
        await expect(rows.first()).toContainText('Pong (game 3)');
    });

    test('revokes a token in place with DELETE /api/tokens/{id} after a confirmation', async ({ page }) => {
        const { seen, requests } = await open(page, '#/tokens');
        await page.getByRole('button', { name: 'Revoke token 245' }).click();
        expect(requests.some(request => request.line === 'DELETE /api/tokens/245')).toBe(false);
        await confirmButton(page, 'Confirm revoking token 245').click();
        await expect.poll(() => requests.some(request => request.line === 'DELETE /api/tokens/245')).toBe(true);
        await expect(page.locator('[data-token-id="245"][data-admin-sessions-row]')).toHaveCount(0);
        expect(seen.problems).toEqual([]);
    });
});

test.describe('Logs', () => {
    test('shows the log entries newest first with severity, logger, and message', async ({ page }, testInfo) => {
        const { seen, requests } = await open(page, '#/logs');
        const entries = page.locator('[data-admin-logs-list] > li');
        await expect(entries).toHaveCount(3);
        await expect(entries.nth(0)).toContainText('Connection pool exhausted');
        await expect(entries.nth(0)).toContainText('hiscores.database');
        await expect(entries.nth(0)).toContainText(/error/iu);
        await expect(entries.nth(1)).toContainText('rank 31 is beyond score-count 25');
        expect(requests.filter(request => request.line === 'GET /api/logs')).toHaveLength(1);
        expect(await overflow(page)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: testInfo.outputPath('logs.png') });
        expect(seen.problems).toEqual([]);
    });

    test('filters the whole buffer by level and by text', async ({ page }) => {
        await open(page, '#/logs');
        const entries = page.locator('[data-admin-logs-list] > li');
        await expect(entries).toHaveCount(3);
        await page.getByLabel('Level').selectOption('warning');
        await expect(entries).toHaveCount(1);
        await expect(entries.first()).toContainText('rank 31');
        await page.getByLabel('Level').selectOption('');
        await page.getByRole('searchbox', { name: 'Filter logs' }).fill('SERVER');
        await expect(entries).toHaveCount(1);
        await expect(entries.first()).toContainText('Server started');
        await page.getByRole('searchbox', { name: 'Filter logs' }).fill('nothing like this');
        await expect(page.getByText('No log entry matches these filters.')).toBeVisible();
    });
});

test.describe('Changelog', () => {
    test('shows each release with its status, date, and entries grouped by category', async ({ page }, testInfo) => {
        const { seen, requests } = await open(page, '#/changelog');
        const body = page.locator('[data-admin-changelog]');
        await expect(body).toContainText('0.1.0-pre');
        await expect(body).toContainText('In development');
        await expect(body).toContainText('Added the MariaDB schema.');
        await expect(body).toContainText('BackEnd');
        await expect(body).toContainText('0.0.9');
        await expect(body).toContainText('Released');
        await expect(body).toContainText('2026-11-01');
        expect(requests.some(request => request.line === 'GET /api/changelog')).toBe(true);
        expect(await overflow(page)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: testInfo.outputPath('changelog.png') });
        expect(seen.problems).toEqual([]);
    });

    test('says when the server has no CHANGELOG.md', async ({ page }) => {
        const { seen } = await open(page, '#/changelog', { noChangelog: true });
        await expect(page.getByText('This server has no CHANGELOG.md.')).toBeVisible();
        // The 404 is the expected answer of a server without a changelog; the browser logs it as a failed resource.
        expect(seen.problems.filter(problem => !problem.includes('404'))).toEqual([]);
    });
});
