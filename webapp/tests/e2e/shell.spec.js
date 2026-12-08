import { expect, test } from '@playwright/test';

const AUTH_SIGN_IN = 'https://auth.pellicciotta.com/sign-in**';
const USER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'], timezone: 'UTC', 'deletion-time': null };
const ADMIN = { id: 1, name: 'Alex North', email: 'alex@example.com', realms: ['owner', 'admin'], timezone: 'UTC', 'deletion-time': null };
const GAMES = [{ id: 2, name: 'Snake', description: 'Classic arcade snake', 'score-count': 25 }];
const NOTES = [
    {
        id: 88, title: 'New score on Snake', message: 'Nora scored 4,310.', type: 'info', source: 'score-submitted',
        'action-url': '/#/games/2', 'creation-time': '2026-12-08T10:00:00Z', 'read-time': null, read: false
    },
    {
        id: 87, title: 'Score removed', message: 'Removed by owner.', type: 'warning', source: 'score-removed',
        'action-url': '/#/my-scores', 'creation-time': '2026-12-08T09:00:00Z', 'read-time': null, read: false
    },
    {
        id: 86, title: 'Old note', message: 'Already read.', type: 'info', source: 'score-submitted',
        'action-url': null, 'creation-time': '2026-12-07T09:00:00Z', 'read-time': '2026-12-07T10:00:00Z', read: true
    }
];
const STATUS = {
    name: 'Hiscores', version: '0.1.2-pre', 'build-time': '2026-12-08T10:15:00Z',
    description: 'Top scores across games', environment: 'test', 'base-url': 'http://127.0.0.1/api',
    status: 'running', 'repository-status': 'connected', 'repository-version': '0.1',
    'uptime-millis': 1000, uptime: '1 second', 'min-client-versions': {}
};

/**
 * Collect console errors, page errors, failed requests, and 400+ responses.
 * @param {import('@playwright/test').Page} page the page to watch
 * @returns {string[]} problems collected while the page runs
 */
function watch(page) {
    const problems = [];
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
    return problems;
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

/**
 * Answer API routes from a table of `METHOD path` keys.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown | ((request: import('@playwright/test').Request) => unknown)>} answers route answers
 * @returns {Promise<string[]>} requests recorded as `METHOD path`
 */
async function mockApi(page, answers) {
    const requests = [];
    await page.route('**/api/**', route => {
        const request = route.request();
        const { pathname } = new URL(request.url());
        requests.push(`${request.method()} ${pathname}`);
        const answer = answers[`${request.method()} ${pathname}`];
        const resolved = typeof answer === 'function' ? answer(request) : answer;
        if (resolved === undefined) {
            return route.fulfill({ status: 404, json: { status: 'error', code: 'not-found', message: 'No route' } });
        }
        return typeof resolved?.status === 'number' ? route.fulfill(resolved) : route.fulfill({ json: resolved });
    });
    return requests;
}

test.describe('user menu and notification bell', () => {
    test('shows only Sign in to a signed-out visitor, with no bell, menu, sidebar, or dashboard Settings link', async ({ page }) => {
        const problems = watch(page);
        await mockApi(page, { 'GET /api/games': GAMES });
        await page.goto('/');
        await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
        await expect(page.locator('.app__notifications-button')).toHaveCount(0);
        await expect(page.locator('.account-menu__button')).toHaveCount(0);
        await expect(page.getByRole('navigation', { name: 'Main' })).toHaveCount(0);
        await expect(page.getByRole('link', { name: 'Settings' })).toHaveCount(0);
        expect(problems).toEqual([]);
    });

    test('shows the bell with its unread badge, opens the inbox, and clears the badge when none are unread', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES });
        await page.goto('/');

        const bell = page.getByRole('link', { name: 'Inbox, 2 unread' });
        await expect(bell).toBeVisible();
        await expect(bell.locator('.app__notifications-count')).toHaveText('2');

        await bell.click();
        await expect(page).toHaveURL(/#\/inbox$/u);
        await expect(bell).toHaveAttribute('aria-current', 'page');
        await expect(page.getByRole('heading', { name: 'Inbox', level: 1 })).toBeVisible();
        expect(problems).toEqual([]);
    });

    test('hides the unread badge when all notifications are read', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': [NOTES[2]] });
        await page.goto('/');

        const bell = page.getByRole('link', { name: 'Inbox', exact: true });
        await expect(bell).toBeVisible();
        await expect(bell.locator('.app__notifications-count')).toHaveCount(0);
        expect(problems).toEqual([]);
    });

    test('shows Account, Recycle bin, and Help in the menu for a plain user, with no Admin Console or Sign out', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, {
            'GET /api/games': GAMES,
            'GET /api/notifications': NOTES,
            'GET /api/users/me': USER,
            'GET /api/recycle-bin': [],
            'GET /api/status': STATUS,
            'GET /api/changelog': { releases: [] }
        });
        await page.goto('/');

        await page.getByRole('button', { name: 'Hilde Jansen' }).click();
        const items = page.getByRole('menuitem');
        await expect(items).toHaveText(['Account', 'Recycle bin', 'Help']);
        await expect(page.getByRole('menuitem', { name: 'Admin Console' })).toHaveCount(0);
        await expect(page.getByRole('menuitem', { name: 'Sign out' })).toHaveCount(0);
        await expect(page.locator('.app__sidebar').getByRole('link', { name: 'Admin Console' })).toHaveCount(0);

        await page.getByRole('menuitem', { name: 'Account' }).click();
        await expect(page).toHaveURL(/#\/account$/u);
        await expect(page.getByRole('heading', { name: 'Account', level: 1 })).toBeVisible();

        await page.getByRole('button', { name: 'Hilde Jansen' }).click();
        await expect(page.getByRole('menuitem', { name: 'Account' })).toHaveAttribute('aria-current', 'page');
        await page.getByRole('menuitem', { name: 'Recycle bin' }).click();
        await expect(page).toHaveURL(/#\/bin$/u);
        await expect(page.getByRole('heading', { name: 'Recycle bin', level: 1 })).toBeVisible();

        await page.getByRole('button', { name: 'Hilde Jansen' }).click();
        await page.getByRole('menuitem', { name: 'Help' }).click();
        await expect(page).toHaveURL(/#\/help$/u);
        await expect(page.getByRole('heading', { name: 'Help', level: 1 })).toBeVisible();
        expect(problems).toEqual([]);
    });

    test('shows Admin Console in the menu before Help and at the bottom of the sidebar only for an admin', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, ADMIN);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES });
        await page.goto('/');

        await page.getByRole('button', { name: 'Alex North' }).click();
        const items = page.getByRole('menuitem');
        await expect(items).toHaveText(['Account', 'Recycle bin', 'Admin Console', 'Help']);
        await expect(page.getByRole('menuitem', { name: 'Admin Console' })).toHaveAttribute('href', '/admin/');
        await expect(page.getByRole('menuitem', { name: 'Sign out' })).toHaveCount(0);

        const wide = await page.evaluate(() => window.innerWidth >= 1024);
        if (wide) {
            const sidebarLink = page.locator('.app__sidebar .app__nav-list--end').getByRole('link', { name: 'Admin Console' });
            await expect(sidebarLink).toBeVisible();
            await expect(sidebarLink).toHaveAttribute('href', '/admin/');
            const mainBox = await page.locator('.app__sidebar > .app__nav-list').first().boundingBox();
            const endBox = await sidebarLink.boundingBox();
            expect(endBox.y).toBeGreaterThan(mainBox.y + mainBox.height);
        }
        else {
            await expect(page.locator('.app__sidebar .app__nav-list--end a')).toHaveAttribute('href', '/admin/');
            await expect(page.locator('.app__bottom-nav').getByRole('link', { name: 'Admin Console' })).toHaveCount(0);
        }
        expect(problems).toEqual([]);
    });

    test('keeps the account button at the right edge at 1920 px width', async ({ page }) => {
        const problems = watch(page);
        await page.setViewportSize({ width: 1920, height: 900 });
        await signInAs(page, ADMIN);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES });
        await page.goto('/');

        const accountButton = page.getByRole('button', { name: 'Alex North' });
        await expect(accountButton).toBeVisible();
        const box = await accountButton.boundingBox();
        expect(1920 - (box.x + box.width)).toBeLessThanOrEqual(48);
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
        expect(problems).toEqual([]);
    });

    test('refreshes the bell badge after sign-in', async ({ page }) => {
        const problems = watch(page);
        await page.route(AUTH_SIGN_IN, route => {
            const url = new URL(route.request().url());
            const back = new URL(url.searchParams.get('app-redirect-url'));
            back.hash = `#/auth-callback?authorization-code=code-1&state=${encodeURIComponent(url.searchParams.get('app-state'))}`;
            return route.fulfill({ status: 302, headers: { location: back.toString() } });
        });
        await mockApi(page, {
            'GET /api/games': GAMES,
            'GET /api/auth-token/callback': { email: USER.email, 'one-time-passcode': 'k7Qp2xYw' },
            'POST /api/auth-token': { id: 91, 'user-id': 3, email: USER.email, 'bearer-token': 'session-token', 'expiration-time': '2099-01-01T00:00:00Z' },
            'GET /api/users/me': USER,
            'GET /api/notifications': NOTES
        });
        await page.goto('/');
        await page.getByRole('button', { name: 'Sign in' }).click();
        const bell = page.getByRole('link', { name: 'Inbox, 2 unread' });
        await expect(bell).toBeVisible();
        await expect(bell.locator('.app__notifications-count')).toHaveText('2');
        expect(problems).toEqual([]);
    });

    test('refreshes the unread count every minute while visible', async ({ page }) => {
        await page.clock.install();
        await signInAs(page, USER);
        let calls = 0;
        await mockApi(page, {
            'GET /api/games': GAMES,
            'GET /api/notifications': () => {
                calls += 1;
                return calls === 1 ? [NOTES[0]] : NOTES;
            }
        });
        await page.goto('/');
        await expect(page.getByRole('link', { name: 'Inbox, 1 unread' })).toBeVisible();
        await page.clock.fastForward(60_500);
        await expect(page.getByRole('link', { name: 'Inbox, 2 unread' })).toBeVisible();
        expect(calls).toBe(2);
    });
});
