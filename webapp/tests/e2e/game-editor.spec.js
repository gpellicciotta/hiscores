import { expect, test } from '@playwright/test';

const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const OTHER = { id: 9, name: 'Nora Visser', email: 'nora@example.com', realms: ['owner'] };
const SNAKE = {
    id: 2, name: 'Snake', description: 'Classic arcade snake', 'score-count': 25, 'owner-id': 3, 'owner-name': 'Hilde Jansen', 'deletion-time': null, revision: 4
};
const ERROR = (status, code, message, extra = {}) => ({ status, json: { status: 'error', code, message, ...extra } });

/**
 * Answer the API routes of a test from a table of `METHOD path` keys.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown | ((request: import('@playwright/test').Request) => unknown)>} answers a JSON body, `{status, json}`, or a function returning one of them
 * @returns {Promise<{requests: string[], writes: Array<{method: string, path: string, ifMatch: string | undefined, body: unknown}>}>} what the page sent, filled while it runs
 */
async function mockApi(page, answers) {
    const log = { requests: [], writes: [] };
    await page.route('**/api/**', route => {
        const request = route.request();
        const url = new URL(request.url());
        log.requests.push(`${request.method()} ${url.pathname}${url.search}`);
        if (request.postData()) {
            log.writes.push({ method: request.method(), path: url.pathname, ifMatch: request.headers()['if-match'], body: JSON.parse(request.postData()) });
        }
        const answer = answers[`${request.method()} ${url.pathname}`];
        const resolved = typeof answer === 'function' ? answer(request) : answer;
        if (resolved === undefined) {
            return route.fulfill(ERROR(404, 'not-found', 'No route'));
        }
        return resolved?.status ? route.fulfill(resolved) : route.fulfill({ json: resolved });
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

test.describe('new game', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/games/new');
        await expect(page.getByRole('heading', { name: 'Sign in to create a game' })).toBeVisible();
    });

    test('shows the empty form without a Danger zone', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, {});
        await page.goto('/#/games/new');
        await expect(page.getByRole('heading', { name: 'New game', level: 1 })).toBeVisible();
        await expect(page.getByLabel('Name')).toHaveValue('');
        await expect(page.getByLabel('Description')).toHaveValue('');
        await expect(page.getByLabel('Score count')).toHaveValue('25');
        await expect(page.getByRole('button', { name: 'Create game' })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Create game' })).toBeDisabled();
        await expect(page.locator('[data-nav="My games"]').first()).toHaveAttribute('aria-current', 'page');
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toHaveCount(0);
        await expect(page.getByRole('link', { name: 'Cancel' })).toHaveAttribute('href', '#/my-games');
    });

    test('shows errors on the fields and sends nothing while invalid', async ({ page }) => {
        await signInAs(page);
        const log = await mockApi(page, {});
        await page.goto('/#/games/new');
        await page.getByLabel('Name').fill('Pong');
        await page.getByLabel('Score count').fill('2000');
        await page.getByRole('button', { name: 'Create game' }).click();
        await expect(page.getByText('Score count must be a whole number from 3 to 1000.').first()).toBeVisible();
        expect(log.writes).toEqual([]);
    });

    test('shows the Score count message for a decimal entry', async ({ page }) => {
        await signInAs(page);
        const log = await mockApi(page, {});
        await page.goto('/#/games/new');
        await page.getByLabel('Name').fill('Pong');
        await page.getByLabel('Score count').fill('12.5');
        await page.getByRole('button', { name: 'Create game' }).click();
        await expect(page.getByText('Score count must be a whole number from 3 to 1000.').first()).toBeVisible();
        await expect(page.getByLabel('Score count')).toHaveAttribute('aria-invalid', 'true');
        expect(log.writes).toEqual([]);
    });

    test('creates the game with POST /api/games and opens its leaderboard', async ({ page }) => {
        await signInAs(page);
        const created = { ...SNAKE, id: 7, name: 'Pong', description: null, 'score-count': 10, revision: 1 };
        const log = await mockApi(page, {
            'POST /api/games': { status: 201, json: created },
            'GET /api/games/7': created,
            'GET /api/games/7/scores': []
        });
        await page.goto('/#/games/new');
        await page.getByLabel('Name').fill(' Pong ');
        await page.getByLabel('Score count').fill('10');
        await page.getByRole('button', { name: 'Create game' }).click();
        await expect(page).toHaveURL(/#\/games\/7$/u);
        await expect(toastText(page, 'Pong was created.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'POST', path: '/api/games', ifMatch: undefined, body: { name: 'Pong', 'score-count': 10 } }]);
    });

    test('shows a duplicate name on the Name field', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'POST /api/games': ERROR(409, 'duplicate-game-name', 'A game with this name exists') });
        await page.goto('/#/games/new');
        await page.getByLabel('Name').fill('Pong');
        await page.getByRole('button', { name: 'Create game' }).click();
        await expect(page.getByText('A game named Pong already exists.').first()).toBeVisible();
        await expect(page.getByLabel('Name')).toHaveAttribute('aria-invalid', 'true');
        await expect(page).toHaveURL(/#\/games\/new$/u);
    });
});

test.describe('edit game', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/games/2/edit');
        await expect(page.getByRole('heading', { name: 'Sign in to edit a game' })).toBeVisible();
    });

    test('shows a notice for a game that does not exist', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games/7': ERROR(404, 'unknown-game', 'No such game') });
        await page.goto('/#/games/7/edit');
        await expect(page.getByRole('heading', { name: 'This game does not exist' })).toBeVisible();
    });

    test('keeps another user out of the editor', async ({ page }) => {
        await signInAs(page, OTHER);
        await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': [{}, {}], 'GET /api/games/2/add-score-tokens': [{}] });
        await page.goto('/#/games/2/edit');
        await expect(page.getByRole('heading', { name: 'You cannot edit this game' })).toBeVisible();
        await expect(page.getByLabel('Name')).toHaveCount(0);
    });

    test('shows the game with its Danger zone', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': [{}, {}], 'GET /api/games/2/add-score-tokens': [{}] });
        await page.goto('/#/games/2/edit');
        await expect(page.getByRole('heading', { name: 'Edit game', level: 1 })).toBeVisible();
        await expect(page.getByLabel('Name')).toHaveValue('Snake');
        await expect(page.getByLabel('Description')).toHaveValue('Classic arcade snake');
        await expect(page.getByLabel('Score count')).toHaveValue('25');
        await expect(page.getByRole('button', { name: 'Save game' })).toBeVisible();
        await expect(page.getByRole('heading', { name: 'Danger zone' })).toBeVisible();
        await expect(page.getByText('Moves Snake to the recycle bin with its 2 scores and 1 sharing token.', { exact: false })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Delete game' })).toHaveClass(/button--danger/u);
        await expect(page.getByRole('link', { name: 'Sharing tokens' })).toHaveCount(0);
        await expect(page.locator('[data-nav="My games"]').first()).toHaveAttribute('aria-current', 'page');
        await expect(page.getByRole('link', { name: 'Cancel' })).toHaveAttribute('href', '#/games/2');
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    });

    test('saves only the changed fields with PUT and If-Match', async ({ page }) => {
        await signInAs(page);
        const saved = { ...SNAKE, name: 'Snake Deluxe', revision: 5 };
        const log = await mockApi(page, { 'GET /api/games/2': SNAKE, 'PUT /api/games/2': saved, 'GET /api/games/2/scores': [] });
        await page.goto('/#/games/2/edit');
        await page.getByLabel('Name').fill('Snake Deluxe');
        await page.getByRole('button', { name: 'Save game' }).click();
        await expect(page).toHaveURL(/#\/games\/2$/u);
        await expect(toastText(page, 'Snake Deluxe was saved.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'PUT', path: '/api/games/2', ifMatch: '"4"', body: { name: 'Snake Deluxe' } }]);
    });

    test('shows a duplicate name on the Name field', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games/2': SNAKE, 'PUT /api/games/2': ERROR(409, 'duplicate-game-name', 'A game with this name exists') });
        await page.goto('/#/games/2/edit');
        await page.getByLabel('Name').fill('Pong');
        await page.getByRole('button', { name: 'Save game' }).click();
        await expect(page.getByText('A game named Pong already exists.').first()).toBeVisible();
        await expect(page).toHaveURL(/#\/games\/2\/edit$/u);
    });

    test('offers the latest version after a stale revision', async ({ page }) => {
        await signInAs(page);
        const current = { ...SNAKE, name: 'Snake HD', revision: 6 };
        let loads = 0;
        await mockApi(page, {
            'GET /api/games/2': () => (loads++ === 0 ? SNAKE : current),
            'PUT /api/games/2': ERROR(412, 'stale-revision', 'The game changed', { game: current })
        });
        await page.goto('/#/games/2/edit');
        await page.getByLabel('Description').fill('Changed here');
        await page.getByRole('button', { name: 'Save game' }).click();
        await expect(page.getByText('This game was changed elsewhere. Load the latest version and apply your change again.')).toBeVisible();
        await page.getByRole('button', { name: 'Load latest' }).click();
        await expect(page.getByLabel('Name')).toHaveValue('Snake HD');
        await expect(page.getByLabel('Description')).toHaveValue('Classic arcade snake');
        await expect(page.getByText('This game was changed elsewhere.')).toHaveCount(0);
    });

    test('warns before a lower score count prunes scores and asks to confirm', async ({ page }) => {
        await signInAs(page);
        const log = await mockApi(page, { 'GET /api/games/2': SNAKE, 'PUT /api/games/2': { ...SNAKE, 'score-count': 10, revision: 5 }, 'GET /api/games/2/scores': [] });
        await page.goto('/#/games/2/edit');
        await expect(page.getByText('Saving keeps only the top')).toHaveCount(0);
        await page.getByLabel('Score count').fill('10');
        await expect(page.getByText('Saving keeps only the top 10 scores and removes the lowest ones. This cannot be undone.')).toBeVisible();
        await page.getByRole('button', { name: 'Save game' }).click();
        const dialog = page.getByRole('dialog', { name: 'Remove the lowest scores?' });
        await expect(dialog).toBeVisible();
        await dialog.getByRole('button', { name: 'Keep scores' }).click();
        await expect(dialog).toBeHidden();
        expect(log.writes).toEqual([]);
        await page.getByRole('button', { name: 'Save game' }).click();
        await dialog.getByRole('button', { name: 'Save and remove scores' }).click();
        await expect(page).toHaveURL(/#\/games\/2$/u);
        expect(log.writes).toEqual([{ method: 'PUT', path: '/api/games/2', ifMatch: '"4"', body: { 'score-count': 10 } }]);
    });

    test('does not ask when the score count grows', async ({ page }) => {
        await signInAs(page);
        const log = await mockApi(page, { 'GET /api/games/2': SNAKE, 'PUT /api/games/2': { ...SNAKE, 'score-count': 100, revision: 5 }, 'GET /api/games/2/scores': [] });
        await page.goto('/#/games/2/edit');
        await page.getByLabel('Score count').fill('100');
        await page.getByRole('button', { name: 'Save game' }).click();
        await expect(page).toHaveURL(/#\/games\/2$/u);
        expect(log.writes).toHaveLength(1);
    });

    test('closes an open confirmation when the user leaves the editor', async ({ page }) => {
        await signInAs(page);
        const log = await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games': [] });
        await page.goto('/#/games/2/edit');
        await page.getByRole('button', { name: 'Delete game' }).click();
        await expect(page.getByRole('dialog', { name: 'Move Snake to the recycle bin?' })).toBeVisible();
        await page.evaluate(() => {
            location.hash = '#/my-games';
        });
        await expect(page.getByRole('heading', { name: 'My games', level: 1 })).toBeVisible();
        await expect(page.locator('dialog[open]')).toHaveCount(0);
        await expect(page.locator('dialog')).toHaveCount(0);
        expect(log.writes).toEqual([]);
    });

    test('moves the game to the recycle bin after a confirmation and offers Undo', async ({ page }) => {
        await signInAs(page);
        const log = await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'GET /api/games': [],
            'PUT /api/games/2': request => (request.postDataJSON().delete ? { ...SNAKE, 'deletion-time': '2026-12-08T10:00:00Z', revision: 5 } : { ...SNAKE, revision: 6 })
        });
        await page.goto('/#/games/2/edit');
        await page.getByRole('button', { name: 'Delete game' }).click();
        const dialog = page.getByRole('dialog', { name: 'Move Snake to the recycle bin?' });
        await expect(dialog).toBeVisible();
        await dialog.getByRole('button', { name: 'Keep' }).click();
        expect(log.writes).toEqual([]);
        await page.getByRole('button', { name: 'Delete game' }).click();
        await dialog.getByRole('button', { name: 'Move to recycle bin' }).click();
        await expect(page).toHaveURL(/#\/my-games$/u);
        await expect(toastText(page, 'Snake moved to the recycle bin.')).toBeVisible();
        expect(log.writes).toEqual([{ method: 'PUT', path: '/api/games/2', ifMatch: '"4"', body: { delete: true } }]);
        await page.getByRole('button', { name: 'Undo' }).click();
        await expect.poll(() => log.writes.length).toBe(2);
        expect(log.writes[1]).toEqual({ method: 'PUT', path: '/api/games/2', ifMatch: '"5"', body: { 'undo-delete': true } });
    });
});

test.describe('my games buttons', () => {
    const GAMES = [SNAKE, { ...SNAKE, id: 5, name: 'Pong', description: null, 'score-count': 100 }];

    test('shows the bottom add bar and an Edit link per game on a wide screen', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games': GAMES });
        await page.setViewportSize({ width: 1280, height: 800 });
        await page.goto('/#/my-games');
        await expect(page.getByRole('link', { name: 'New game' })).toHaveCount(0);
        await expect(page.getByRole('searchbox', { name: 'Search or add a game' })).toBeVisible();
        const edits = page.getByRole('link', { name: 'Edit', exact: true });
        await expect(edits).toHaveCount(2);
        await expect(edits.first()).toHaveAttribute('href', '#/games/2/edit');
        await expect(edits.last()).toHaveAttribute('href', '#/games/5/edit');
    });

    test('shows the add bar instead of a floating button on a phone', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games': GAMES });
        await page.setViewportSize({ width: 390, height: 844 });
        await page.goto('/#/my-games');
        await expect(page.locator('.fab')).toHaveCount(0);
        const bar = page.locator('.app__action-bar');
        await expect(bar.getByRole('searchbox', { name: 'Search or add a game' })).toBeVisible();
        const box = await bar.boundingBox();
        expect(box.y + box.height).toBeGreaterThan(844 / 2);
    });

    test('offers the add bar in the empty state', async ({ page }) => {
        await signInAs(page);
        await mockApi(page, { 'GET /api/games': [] });
        await page.goto('/#/my-games');
        await expect(page.getByRole('searchbox', { name: 'Search or add a game' })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Add', exact: true })).toBeDisabled();
    });
});
