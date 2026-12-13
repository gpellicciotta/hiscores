import { expect, test } from '@playwright/test';

const USER = {
    id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'], timezone: 'UTC', 'deletion-time': null
};
const MARKED = { ...USER, 'deletion-time': '2026-11-24T10:15:00.000Z' };

/**
 * Answer the API routes of a test from a table of `METHOD path` keys.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown | ((request: import('@playwright/test').Request) => unknown)>} answers a JSON body, `{status, json}`, or a function returning one of them
 * @returns {Promise<{requests: string[], bodies: unknown[]}>} the requests as `METHOD path|authorization` and the JSON bodies of the writes, filled while the page runs
 */
async function mockApi(page, answers) {
    const log = { requests: [], bodies: [] };
    await page.route('**/api/**', route => {
        const request = route.request();
        const url = new URL(request.url());
        log.requests.push(`${request.method()} ${url.pathname}|${request.headers().authorization ?? ''}`);
        if (request.postData()) {
            log.bodies.push(JSON.parse(request.postData()));
        }
        const answer = answers[`${request.method()} ${url.pathname}`];
        const resolved = typeof answer === 'function' ? answer(request) : answer;
        if (resolved === undefined) {
            return route.fulfill({ status: 404, json: { status: 'error', code: 'not-found', message: 'No route' } });
        }
        return resolved?.status ? route.fulfill(resolved) : route.fulfill({ json: resolved });
    });
    return log;
}

/**
 * Start the page signed in.
 * @param {import('@playwright/test').Page} page the page
 */
async function signIn(page) {
    await page.addInitScript(session => {
        localStorage.setItem('hiscores.session', JSON.stringify(session));
    }, { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user: USER });
}

test('asks a visitor to sign in', async ({ page }) => {
    await page.goto('/#/settings');
    await expect(page.getByRole('heading', { name: 'Settings', level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Appearance', level: 2 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Account', level: 2 })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Sign in' }).first()).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Profile' })).toHaveCount(0);
    await expect(page.locator('[data-account-cards] > section > h2')).toHaveText(['Account', 'Appearance']);
    await page.keyboard.press('Escape');
    await expect(page).toHaveURL(/#\/$/u);
});

test('shows the account card first, then appearance, and the danger zone last', async ({ page }) => {
    await signIn(page);
    await mockApi(page, { 'GET /api/users/me': USER });
    await page.goto('/#/account');
    await expect(page.getByRole('heading', { name: 'Settings', level: 1 })).toBeVisible();
    for (const name of ['Account', 'Appearance', 'Danger zone']) {
        await expect(page.getByRole('heading', { name, level: 2 })).toBeVisible();
    }
    await expect(page.locator('[data-account-cards] > section > h2')).toHaveText(['Account', 'Appearance', 'Danger zone']);
    // Tab order follows the cards: the account fields come before the theme switch and the danger zone.
    const order = await page.evaluate(() => ['#account-time-zone', '[data-theme-switch] input', '.danger-zone button']
        .map(selector => document.querySelector(selector))
        .every((element, index, all) => index === 0 || (all[index - 1].compareDocumentPosition(element) & Node.DOCUMENT_POSITION_FOLLOWING) !== 0));
    expect(order).toBe(true);
    await expect(page.getByLabel('Name')).toHaveValue('Hilde Jansen');
    await expect(page.getByLabel('Name')).toHaveAttribute('readonly', '');
    await expect(page.getByLabel('Email')).toHaveValue('hilde@example.com');
    await expect(page.getByLabel('Email')).toHaveAttribute('readonly', '');
    await expect(page.getByLabel('Time zone')).toHaveValue('UTC');
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
});

test('separates the cards with a gap', async ({ page }) => {
    await signIn(page);
    await mockApi(page, { 'GET /api/users/me': USER });
    await page.goto('/#/account');
    const boxes = await page.locator('[data-account-cards] > section').evaluateAll(cards => cards.map(card => card.getBoundingClientRect()));
    expect(boxes).toHaveLength(3);
    for (let index = 1; index < boxes.length; index++) {
        expect(boxes[index].top - boxes[index - 1].bottom).toBeGreaterThan(8);
    }
});

test('saves the time zone with PUT /api/users/me', async ({ page }) => {
    await signIn(page);
    const log = await mockApi(page, { 'GET /api/users/me': USER, 'PUT /api/users/me': { ...USER, timezone: 'Europe/Brussels' } });
    await page.goto('/#/account');
    await expect(page.getByRole('button', { name: 'Save profile' })).toBeDisabled();
    await page.getByLabel('Time zone').selectOption('Europe/Brussels');
    await page.getByRole('button', { name: 'Save profile' }).click();
    await expect(page.locator('.toast__text', { hasText: 'Profile saved.' })).toBeVisible();
    expect(log.requests).toContain('PUT /api/users/me|Bearer session-token');
    expect(log.bodies).toEqual([{ timezone: 'Europe/Brussels' }]);
    await expect(page.getByRole('button', { name: 'Save profile' })).toBeDisabled();
});

test('shows a failed save and keeps the form editable', async ({ page }) => {
    await signIn(page);
    await mockApi(page, { 'GET /api/users/me': USER, 'PUT /api/users/me': { status: 400, json: { status: 'error', code: 'invalid-body', message: 'Bad zone' } } });
    await page.goto('/#/account');
    await page.getByLabel('Time zone').selectOption('Asia/Tokyo');
    await page.getByRole('button', { name: 'Save profile' }).click();
    await expect(page.locator('.banner--danger')).toContainText('could not be saved');
    await expect(page.getByRole('button', { name: 'Save profile' })).toBeEnabled();
});

test('switches the theme', async ({ page }) => {
    await signIn(page);
    await mockApi(page, { 'GET /api/users/me': USER });
    await page.goto('/#/account');
    await page.getByLabel('Dark').check();
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
    await page.getByLabel('System').check();
    await expect(page.locator('html')).not.toHaveAttribute('data-theme', /.+/);
});

test('signs out from the Session card, the only place that offers it', async ({ page }) => {
    await signIn(page);
    const log = await mockApi(page, { 'GET /api/users/me': USER, 'DELETE /api/auth-token': { status: 204, body: '' } });
    await page.goto('/#/account');
    await page.getByRole('button', { name: 'Hilde Jansen' }).click();
    await expect(page.getByRole('menuitem', { name: 'Settings' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Sign out' })).toHaveCount(0);
    await page.keyboard.press('Escape');
    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page.getByRole('button', { name: 'Sign in' }).first()).toBeVisible();
    expect(log.requests).toContain('DELETE /api/auth-token|Bearer session-token');
    expect(await page.evaluate(() => localStorage.getItem('hiscores.session'))).toBeNull();
});

test('marks the account for deletion after a confirmation and undoes it', async ({ page }) => {
    await signIn(page);
    let marked = false;
    const log = await mockApi(page, {
        'GET /api/users/me': () => (marked ? MARKED : USER),
        'PUT /api/users/me': request => {
            marked = JSON.parse(request.postData()).delete === true;
            return marked ? MARKED : USER;
        }
    });
    await page.goto('/#/account');
    await page.getByRole('button', { name: 'Delete account' }).click();
    await expect(page.getByText('Mark your account for deletion?')).toBeVisible();
    await page.getByRole('button', { name: 'Keep' }).click();
    expect(log.bodies).toEqual([]);
    await page.getByRole('button', { name: 'Delete account' }).click();
    await page.getByRole('button', { name: 'Mark for deletion' }).click();
    await expect(page.getByText('Your account is marked for deletion and will be removed on 2026-12-24.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Delete account' })).toHaveCount(0);
    await expect(page.getByLabel('Time zone')).toBeDisabled();
    expect(log.bodies).toEqual([{ delete: true }]);
    await page.getByRole('button', { name: 'Undo deletion' }).click();
    await expect(page.getByText('marked for deletion')).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Delete account' })).toBeVisible();
    expect(log.bodies).toEqual([{ delete: true }, { 'undo-delete': true }]);
});

test('shows a marked account with the recovery notice on load', async ({ page }) => {
    await signIn(page);
    await mockApi(page, { 'GET /api/users/me': MARKED });
    await page.goto('/#/account');
    await expect(page.getByText('will be removed on 2026-12-24')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Undo deletion' })).toBeVisible();
    await expect(page.locator('[data-account-cards] > section > h2')).toHaveText(['Account', 'Appearance']);
});

test('offers a retry when the profile cannot be loaded', async ({ page }) => {
    await signIn(page);
    let failing = true;
    await mockApi(page, { 'GET /api/users/me': () => (failing ? { status: 500, json: { status: 'error', code: 'server-error', message: 'Oops' } } : USER) });
    await page.goto('/#/account');
    await expect(page.locator('.banner--danger')).toContainText('could not be loaded');
    failing = false;
    await page.getByRole('button', { name: 'Retry' }).click();
    await expect(page.getByLabel('Name')).toHaveValue('Hilde Jansen');
});
