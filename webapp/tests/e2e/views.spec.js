import { expect, test } from '@playwright/test';

const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const OTHER = { id: 9, name: 'Nora Visser', email: 'nora@example.com', realms: ['owner'] };
const SNAKE = {
    id: 2, name: 'Snake', description: 'Classic arcade snake', 'score-count': 25, 'owner-id': 3, 'owner-name': 'Hilde Jansen', revision: 4
};
const SCORES = [
    { id: 12, 'game-id': 2, 'game-name': 'Snake', 'player-id': 3, 'player-name': 'Hilde', score: 4310, rank: 1, 'achievement-time': '2026-11-24T10:15:00.000Z' },
    { id: 13, 'game-id': 2, 'game-name': 'Snake', 'player-id': null, 'player-name': 'Anton', score: 3650, rank: 2, 'achievement-time': '2026-11-12T08:00:00.000Z' }
];

/**
 * Answer the API routes of a test from a table of `METHOD path` keys.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown | ((request: import('@playwright/test').Request) => unknown)>} answers a JSON body, `{status, json}`, or a function returning one of them
 * @returns {Promise<string[]>} the requests the page made, as `METHOD path?query|authorization|x-add-score-token`, filled while the page runs
 */
async function mockApi(page, answers) {
    const requests = [];
    await page.route('**/api/**', route => {
        const request = route.request();
        const url = new URL(request.url());
        requests.push(`${request.method()} ${url.pathname}${url.search}|${request.headers().authorization ?? ''}|${request.headers()['x-add-score-token'] ?? ''}`);
        const answer = answers[`${request.method()} ${url.pathname}`];
        const resolved = typeof answer === 'function' ? answer(request) : answer;
        if (resolved === undefined) {
            return route.fulfill({ status: 404, json: { status: 'error', code: 'not-found', message: 'No route' } });
        }
        return resolved?.status ? route.fulfill(resolved) : route.fulfill({ json: resolved });
    });
    return requests;
}

/**
 * Start the page signed in as a user.
 * @param {import('@playwright/test').Page} page the page
 * @param {object} user the user of the session
 */
async function signInAs(page, user) {
    await page.addInitScript(session => {
        localStorage.setItem('hiscores.session', JSON.stringify(session));
    }, { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user });
}

test.describe('dashboard', () => {
    test('lets a visitor search without adding', async ({ page }) => {
        await mockApi(page, { 'GET /api/games': [SNAKE] });
        await page.goto('/');
        const search = page.getByRole('searchbox', { name: 'Search games' });
        await search.fill('snake');
        await search.press('Enter');
        await expect(page.getByRole('link', { name: 'Snake' })).toBeVisible();
        await search.fill('Pong');
        await search.press('Enter');
        await expect(page.getByRole('heading', { name: 'No games match' })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Add', exact: true })).toHaveCount(0);
        await search.press('Escape');
        await expect(search).toHaveValue('');
    });

    for (const route of ['/', '/#/my-games']) {
        test(`creates a game from ${route}`, async ({ page }) => {
            await signInAs(page, OWNER);
            const pong = { ...SNAKE, id: 5, name: 'Pong' };
            let posted;
            await mockApi(page, {
                'GET /api/games': [SNAKE], 'GET /api/games/name-availability': request => ({ available: new URL(request.url()).searchParams.get('name') !== 'Snake' }), 'POST /api/games': request => {
                    posted = request.postDataJSON();
                    return pong;
                }, 'GET /api/games/5': pong
            });
            await page.goto(route);
            const search = page.getByRole('searchbox', { name: 'Search or add a game' });
            await expect(page.getByText('Enter a game name.')).toBeVisible();
            await search.fill('Snake');
            await expect(page.getByText('A game with this name already exists.')).toBeVisible();
            await expect(page.getByRole('button', { name: 'Add', exact: true })).toBeDisabled();
            await search.fill('Pong');
            await search.press('Enter');
            await expect(page).toHaveURL(/#\/games\/5\/edit$/u);
            await expect(page.getByRole('textbox', { name: 'Name' })).toHaveValue('Pong');
            expect(posted).toEqual({ name: 'Pong' });
        });
    }

    test('reports a duplicate rejected by the server and keeps the entered name', async ({ page }) => {
        await signInAs(page, OWNER);
        await mockApi(page, {
            'GET /api/games': [], 'GET /api/games/name-availability': { available: true },
            'POST /api/games': { status: 409, json: { code: 'duplicate-game-name', message: 'Already used' } }
        });
        await page.goto('/');
        const search = page.getByRole('searchbox', { name: 'Search or add a game' });
        await search.fill('Pong');
        const add = page.getByRole('button', { name: 'Add', exact: true });
        await expect(add).toBeEnabled();
        await add.click();
        await expect(page.getByText('A game with this name already exists.')).toBeVisible();
        await expect(search).toHaveValue('Pong');
        await expect(add).toBeDisabled();
        await search.press('Escape');
        await expect(search).toHaveValue('');
    });

    test('disables Add for a reserved name absent from the visible list', async ({ page }) => {
        await signInAs(page, OWNER);
        await mockApi(page, {
            'GET /api/games': [], 'GET /api/games/name-availability': { available: false }
        });
        await page.goto('/#/my-games');
        await page.getByRole('searchbox', { name: 'Search or add a game' }).fill('Deleted game');
        await expect(page.getByText('A game with this name already exists.')).toBeVisible();
        await expect(page.getByRole('button', { name: 'Add', exact: true })).toBeDisabled();
    });

    test('retries a failed availability check with the visible control', async ({ page }) => {
        await signInAs(page, OWNER);
        let checks = 0;
        const pong = { ...SNAKE, id: 5, name: 'Pong' };
        await mockApi(page, {
            'GET /api/games': [],
            'GET /api/games/name-availability': () => (++checks === 1
                ? { status: 503, json: { code: 'unavailable' } } : { available: true }),
            'POST /api/games': pong, 'GET /api/games/5': pong
        });
        await page.goto('/');
        const search = page.getByRole('searchbox', { name: 'Search or add a game' });
        await search.fill('Pong');
        await expect(page.getByText('Could not check the game name. Try again.')).toBeVisible();
        await expect(search).toHaveValue('Pong');
        await page.getByRole('button', { name: 'Retry', exact: true }).click({ timeout: 3000 });
        await expect(page.getByRole('button', { name: 'Add', exact: true })).toBeEnabled();
        await page.getByRole('button', { name: 'Add', exact: true }).click();
        await expect(page).toHaveURL(/#\/games\/5\/edit$/u);
        expect(checks).toBe(2);
    });

    test('retries a failed creation with the visible control', async ({ page }) => {
        await signInAs(page, OWNER);
        let writes = 0;
        const pong = { ...SNAKE, id: 5, name: 'Pong' };
        await mockApi(page, {
            'GET /api/games': [], 'GET /api/games/name-availability': { available: true },
            'POST /api/games': () => (++writes === 1 ? { status: 503, json: { code: 'unavailable' } } : pong),
            'GET /api/games/5': pong
        });
        await page.goto('/#/my-games');
        const search = page.getByRole('searchbox', { name: 'Search or add a game' });
        await search.fill('Pong');
        const add = page.getByRole('button', { name: 'Add', exact: true });
        await expect(add).toBeEnabled();
        await add.click();
        await expect(page.getByText('The game could not be created. Try again.')).toBeVisible();
        await expect(search).toHaveValue('Pong');
        await page.getByRole('button', { name: 'Retry', exact: true }).click({ timeout: 3000 });
        await expect(page).toHaveURL(/#\/games\/5\/edit$/u);
        expect(writes).toBe(2);
    });

    test('links every game to its leaderboard', async ({ page }) => {
        await mockApi(page, { 'GET /api/games': [SNAKE], 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': SCORES });
        await page.goto('/');
        await page.getByRole('link', { name: 'Snake' }).click();
        await expect(page).toHaveURL(/#\/games\/2$/u);
        await expect(page.getByRole('heading', { name: 'Snake', level: 1 })).toBeVisible();
    });
});

test.describe('leaderboard', () => {
    test('deletes and restores an own score, while visitors cannot delete', async ({ page }) => {
        let deleted = false;
        await signInAs(page, OWNER);
        const requests = await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'GET /api/games/2/scores': () => deleted ? [SCORES[1]] : SCORES,
            'DELETE /api/games/2/scores/12': () => {
                deleted = true;
                return { status: 204 };
            },
            'POST /api/games/2/scores/12/restore': () => {
                deleted = false;
                return SCORES[0];
            }
        });
        await page.goto('/#/games/2');
        await page.getByRole('button', { name: 'Delete score for Hilde' }).click();
        await page.getByRole('button', { name: 'Move to recycle bin' }).click();
        await expect(page.getByText('Hilde', { exact: true })).toHaveCount(0);
        await page.getByRole('button', { name: 'Snake actions' }).click();
        await page.getByRole('menuitem', { name: 'Show top 10' }).click();
        await expect.poll(() => requests.filter(request => request.startsWith('GET /api/games/2/scores?limit=10')).length).toBe(1);
        await page.getByRole('button', { name: 'Undo' }).click();
        await expect(page.getByText('Hilde', { exact: true })).toBeVisible();
        await expect.poll(() => requests.filter(request => request.startsWith('GET /api/games/2/scores?limit=10')).length).toBe(2);
    });

    test('keeps the selected size when a pending deletion finishes', async ({ page }) => {
        await signInAs(page, OWNER);
        const requests = await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': SCORES });
        let finishDelete;
        const pending = new Promise(resolve => {
            finishDelete = resolve;
        });
        await page.route('**/api/games/2/scores/12', async route => {
            await pending;
            await route.fulfill({ status: 204 });
        });
        await page.goto('/#/games/2');
        await page.getByRole('button', { name: 'Delete score for Hilde' }).click();
        await page.getByRole('button', { name: 'Move to recycle bin' }).click();
        await page.getByRole('button', { name: 'Snake actions' }).click();
        await page.getByRole('menuitem', { name: 'Show top 10' }).click();
        await expect.poll(() => requests.filter(request => request.startsWith('GET /api/games/2/scores?limit=10')).length).toBe(1);
        finishDelete();
        await expect(page.getByRole('button', { name: 'Undo' })).toBeVisible();
        await expect.poll(() => requests.filter(request => request.startsWith('GET /api/games/2/scores?limit=10')).length).toBe(2);
    });
    test('shows the ranked scores of a game to a visitor', async ({ page }) => {
        const requests = await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': SCORES });
        await page.goto('/#/games/2');
        await expect(page.getByRole('heading', { name: 'Snake', level: 1 })).toBeVisible();
        await expect(page.getByText('Top 25 · Classic arcade snake · by Hilde Jansen')).toBeVisible();
        const rows = page.getByRole('table', { name: 'Snake leaderboard' }).locator('tbody tr');
        await expect(rows).toHaveCount(2);
        await expect(rows.first()).toContainText('1');
        await expect(rows.first()).toContainText('Hilde');
        await expect(rows.first()).toContainText('4,310');
        await expect(rows.nth(1)).toContainText('Anton');
        await expect(page.getByText('Have a sharing link for this game?')).toBeVisible();
        await expect(page.getByRole('link', { name: 'Add score' })).toHaveCount(0);
        await expect(page.getByRole('button', { name: /Delete score/u })).toHaveCount(0);
        await expect(page.getByText('null', { exact: true })).toHaveCount(0);
        expect(requests.some(request => request.startsWith('GET /api/games/2/scores?limit=25'))).toBe(true);
    });

    test('loads another size from the Show list', async ({ page }) => {
        const requests = await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': SCORES });
        await page.goto('/#/games/2');
        await expect(page.getByRole('table', { name: 'Snake leaderboard' })).toBeVisible();
        await page.getByRole('button', { name: 'Snake actions' }).click();
        await page.getByRole('menuitem', { name: 'Show top 10' }).click();
        await expect.poll(() => requests.some(request => request.startsWith('GET /api/games/2/scores?limit=10'))).toBe(true);
    });

    test('offers Add score to the owner only', async ({ page }) => {
        await signInAs(page, OWNER);
        await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': SCORES });
        await page.goto('/#/games/2');
        await page.getByRole('button', { name: 'Snake actions' }).click();
        await expect(page.getByRole('menuitem', { name: 'Add score' })).toHaveAttribute('href', '#/games/2/add-score');
        await expect(page.getByText('Have a sharing link for this game?')).toHaveCount(0);
    });

    test('hides Add score from another signed-in user', async ({ page }) => {
        await signInAs(page, OTHER);
        await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': SCORES });
        await page.goto('/#/games/2');
        await expect(page.getByRole('table', { name: 'Snake leaderboard' })).toBeVisible();
        await expect(page.getByRole('link', { name: 'Add score' })).toHaveCount(0);
    });

    test('shows a notice for a game without scores', async ({ page }) => {
        await mockApi(page, { 'GET /api/games/2': SNAKE, 'GET /api/games/2/scores': [] });
        await page.goto('/#/games/2');
        await expect(page.getByRole('heading', { name: 'No scores yet' })).toBeVisible();
    });

    test('shows a notice for an unknown game', async ({ page }) => {
        await mockApi(page, { 'GET /api/games/7': { status: 404, json: { status: 'error', code: 'unknown-game', message: 'No such game' } } });
        await page.goto('/#/games/7');
        await expect(page.getByRole('heading', { name: 'Game not found', level: 1 })).toBeVisible();
        await expect(page.getByRole('link', { name: 'All games' })).toBeVisible();
    });

    test('offers a retry when the scores cannot be loaded', async ({ page }) => {
        let fail = true;
        await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'GET /api/games/2/scores': () => (fail ? { status: 500, json: { status: 'error', code: 'internal-error', message: 'x' } } : SCORES)
        });
        await page.goto('/#/games/2');
        await expect(page.getByText('The scores could not be loaded.')).toBeVisible();
        fail = false;
        await page.getByRole('button', { name: 'Retry' }).click();
        await expect(page.getByRole('table', { name: 'Snake leaderboard' })).toBeVisible();
    });
});

test.describe('token score submission', () => {
    test('submits a score with the sharing link and shows its rank', async ({ page }) => {
        let body = null;
        const requests = await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'POST /api/games/2/scores': request => {
                body = request.postDataJSON();
                return { status: 201, json: { ...SCORES[0], id: 14, 'player-id': null, 'player-name': 'Hilde', score: 3650, rank: 3 } };
            }
        });
        await page.goto('/#/games/2?token=secret-1');
        await expect(page.getByRole('heading', { name: 'Snake', level: 1 })).toBeVisible();
        await expect(page.getByText('You are submitting with a sharing link.')).toBeVisible();
        await page.getByLabel('Player name').fill('Hilde');
        await page.getByLabel('Score').fill('3650');
        await page.getByRole('button', { name: 'Submit score' }).click();
        await expect(page.getByText('Your score of 3,650 placed #3 on the Snake leaderboard.')).toBeVisible();
        expect(body).toEqual({ 'player-name': 'Hilde', score: 3650 });
        expect(requests).toContain('POST /api/games/2/scores|Bearer secret-1|');
        await expect(page.getByRole('link', { name: 'View leaderboard' })).toHaveAttribute('href', '#/games/2');
    });

    test('sends the achievement time as UTC', async ({ page }) => {
        let body = null;
        await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'POST /api/games/2/scores': request => {
                body = request.postDataJSON();
                return { status: 201, json: { ...SCORES[0], rank: 1 } };
            }
        });
        await page.goto('/#/games/2?token=secret-1');
        await page.getByLabel('Player name').fill('Hilde');
        await page.getByLabel('Score').fill('10');
        await page.getByLabel('Achievement time').fill('2026-11-24T10:15');
        await page.getByRole('button', { name: 'Submit score' }).click();
        await expect(page.getByText('placed #1')).toBeVisible();
        expect(body['achievement-time']).toMatch(/^2026-11-24T\d\d:15:00\.000Z$/u);
    });

    test('says when the score did not place', async ({ page }) => {
        await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'POST /api/games/2/scores': { status: 202, json: { status: 'ignored', rank: 31, 'score-count': 25 } }
        });
        await page.goto('/#/games/2?token=secret-1');
        await page.getByLabel('Player name').fill('Hilde');
        await page.getByLabel('Score').fill('1200');
        await page.getByRole('button', { name: 'Submit score' }).click();
        await expect(page.getByText('Not placed. 25 scores rank above 1,200, so it was not saved.')).toBeVisible();
    });

    test('requires a valid player and score before submission', async ({ page }) => {
        const requests = await mockApi(page, { 'GET /api/games/2': SNAKE });
        await page.goto('/#/games/2?token=secret-1');
        const submit = page.getByRole('button', { name: 'Submit score' });
        await expect(submit).toBeDisabled();
        await page.getByLabel('Player name').fill('Hilde');
        await page.getByLabel('Score').fill('abc');
        await expect(submit).toBeDisabled();
        await page.getByLabel('Score').fill('10');
        await expect(submit).toBeEnabled();
        expect(requests.some(request => request.startsWith('POST'))).toBe(false);
    });

    test('blocks the form when the sharing link is not valid any more', async ({ page }) => {
        await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'POST /api/games/2/scores': { status: 401, json: { status: 'error', code: 'unauthorized', message: 'Unknown token' } }
        });
        await page.goto('/#/games/2?token=revoked');
        await page.getByLabel('Player name').fill('Hilde');
        await page.getByLabel('Score').fill('10');
        await page.getByRole('button', { name: 'Submit score' }).click();
        await expect(page.getByText('This sharing link is not valid any more. Ask the game owner for a new one.')).toBeVisible();
        await expect(page.getByLabel('Player name')).toBeDisabled();
        await expect(page.getByRole('button', { name: 'Submit score' })).toBeDisabled();
    });

    test('saves the score under the account of a signed-in user and sends both tokens', async ({ page }) => {
        await signInAs(page, OTHER);
        let body = null;
        const requests = await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'POST /api/games/2/scores': request => {
                body = request.postDataJSON();
                return { status: 201, json: { ...SCORES[0], 'player-id': 9, 'player-name': 'Nora Visser', score: 500, rank: 4 } };
            }
        });
        await page.goto('/#/games/2?token=secret-1');
        await expect(page.getByLabel('Player')).toHaveValue('Nora Visser');
        await expect(page.getByLabel('Player')).toHaveAttribute('readonly', '');
        await expect(page.getByText('null', { exact: true })).toHaveCount(0);
        await page.getByLabel('Score').fill('500');
        await page.getByRole('button', { name: 'Submit score' }).click();
        await expect(page.getByText('placed #4')).toBeVisible();
        expect(body).toEqual({ score: 500 });
        expect(requests).toContain('POST /api/games/2/scores|Bearer session-token|secret-1');
    });
});

test.describe('add score as signed-in user', () => {
    test('lets the owner submit without a sharing link', async ({ page }) => {
        await signInAs(page, OWNER);
        const requests = await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'POST /api/games/2/scores': { status: 201, json: { ...SCORES[0], rank: 1, score: 99 } }
        });
        await page.goto('/#/games/2/add-score');
        await expect(page.getByRole('heading', { name: 'Snake', level: 1 })).toBeVisible();
        await expect(page.getByLabel('Player')).toHaveValue('Hilde Jansen');
        await page.getByLabel('Score').fill('99');
        await page.getByRole('button', { name: 'Submit score' }).click();
        await expect(page.getByText('placed #1')).toBeVisible();
        expect(requests).toContain('POST /api/games/2/scores|Bearer session-token|');
    });

    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, { 'GET /api/games/2': SNAKE });
        await page.goto('/#/games/2/add-score');
        await expect(page.getByRole('heading', { name: 'Sign in to add a score' })).toBeVisible();
    });

    test('tells a user who may not submit', async ({ page }) => {
        await signInAs(page, OTHER);
        await mockApi(page, {
            'GET /api/games/2': SNAKE,
            'POST /api/games/2/scores': { status: 403, json: { status: 'error', code: 'forbidden', message: 'No' } }
        });
        await page.goto('/#/games/2/add-score');
        await page.getByLabel('Score').fill('99');
        await page.getByRole('button', { name: 'Submit score' }).click();
        await expect(page.getByText('Only the owner of this game and administrators can add scores here.')).toBeVisible();
    });
});

test.describe('my games', () => {
    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/my-games');
        await expect(page.getByRole('heading', { name: 'Sign in to see your games' })).toBeVisible();
    });

    test('lists the games of the user', async ({ page }) => {
        await signInAs(page, OWNER);
        const requests = await mockApi(page, { 'GET /api/games': [SNAKE, { ...SNAKE, id: 5, name: 'Tetris Clone', description: null, 'score-count': 100 }] });
        await page.goto('/#/my-games');
        await expect(page.getByRole('heading', { name: 'My games', level: 1 })).toBeVisible();
        await expect(page.getByText('2 games')).toBeVisible();
        await expect(page.locator('#main').getByRole('link', { name: 'Snake' })).toHaveAttribute('href', '#/games/2');
        await expect(page.getByText('Top 100')).toBeVisible();
        expect(requests.some(request => request.startsWith('GET /api/games?owner-id=me|Bearer session-token'))).toBe(true);
    });

    test('shows a notice without games', async ({ page }) => {
        await signInAs(page, OWNER);
        await mockApi(page, { 'GET /api/games': [] });
        await page.goto('/#/my-games');
        await expect(page.getByRole('heading', { name: 'You have no games yet' })).toBeVisible();
    });
});

test.describe('my scores', () => {
    const PONG = { id: 20, 'game-id': 5, 'game-name': 'Pong', 'player-id': 3, 'player-name': 'Hilde', score: 2200, rank: 2, 'achievement-time': '2026-11-21T09:00:00.000Z' };

    test('asks a visitor to sign in', async ({ page }) => {
        await mockApi(page, {});
        await page.goto('/#/my-scores');
        await expect(page.getByRole('heading', { name: 'Sign in to see your scores' })).toBeVisible();
    });

    test('groups the scores of the user by game', async ({ page }) => {
        await signInAs(page, OWNER);
        const requests = await mockApi(page, {
            'GET /api/users/me/scores': { elements: [PONG, SCORES[0], { ...SCORES[0], id: 99, rank: 7, score: 2450 }], 'page-size': 50, 'start-bookmark': null, 'end-bookmark': null }
        });
        await page.goto('/#/my-scores');
        await expect(page.getByText('3 scores in 2 games')).toBeVisible();
        await expect(page.getByRole('link', { name: 'Pong' })).toHaveAttribute('href', '#/games/5');
        await expect(page.getByRole('table', { name: 'Snake scores' }).locator('tbody tr')).toHaveCount(2);
        await expect(page.getByRole('table', { name: 'Pong scores' })).toContainText('2,200');
        expect(requests.some(request => request.startsWith('GET /api/users/me/scores?page=first'))).toBe(true);
    });

    test('loads the next page on request', async ({ page }) => {
        await signInAs(page, OWNER);
        const requests = await mockApi(page, {
            'GET /api/users/me/scores': request => (new URL(request.url()).searchParams.get('page') === 'next'
                ? { elements: [SCORES[0]], 'page-size': 1, 'start-bookmark': 'b2', 'end-bookmark': null }
                : { elements: [PONG], 'page-size': 1, 'start-bookmark': null, 'end-bookmark': 'b1' })
        });
        await page.goto('/#/my-scores');
        await expect(page.getByRole('table', { name: 'Pong scores' })).toBeVisible();
        await page.getByRole('button', { name: 'Load more' }).click();
        await expect(page.getByRole('table', { name: 'Snake scores' })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Load more' })).toHaveCount(0);
        expect(requests.some(request => request.includes('page=next') && request.includes('page-bookmark=b1'))).toBe(true);
    });

    test('shows a notice without scores', async ({ page }) => {
        await signInAs(page, OWNER);
        await mockApi(page, { 'GET /api/users/me/scores': { elements: [], 'page-size': 50, 'start-bookmark': null, 'end-bookmark': null } });
        await page.goto('/#/my-scores');
        await expect(page.getByRole('heading', { name: 'No scores yet' })).toBeVisible();
    });
});

test.describe('navigation', () => {
    test('shows visitors Games in the wide side bar and no bottom bar', async ({ page }) => {
        await mockApi(page, { 'GET /api/games': [] });
        await page.goto('/');
        await expect(page.locator('.app__bottom-nav')).toHaveCount(0);
        await expect(page.locator('.app__sidebar a')).toHaveText(['Games']);
        const wide = await page.evaluate(() => window.innerWidth >= 1024);
        await expect(page.getByRole('navigation', { name: 'Main' })).toHaveCount(wide ? 1 : 0);
    });

    test('reaches My games and My scores from the navigation', async ({ page }) => {
        await signInAs(page, OWNER);
        await mockApi(page, {
            'GET /api/games': [],
            'GET /api/users/me/scores': { elements: [], 'page-size': 50, 'start-bookmark': null, 'end-bookmark': null }
        });
        await page.goto('/');
        const nav = page.getByRole('navigation', { name: 'Main' });
        await nav.getByRole('link', { name: 'My games' }).click();
        await expect(page).toHaveURL(/#\/my-games$/u);
        await expect(page.getByRole('heading', { name: 'My games', level: 1 })).toBeVisible();
        await nav.getByRole('link', { name: 'My scores' }).click();
        await expect(page).toHaveURL(/#\/my-scores$/u);
        await expect(nav.getByRole('link', { name: 'My scores' })).toHaveAttribute('aria-current', 'page');
    });
});
