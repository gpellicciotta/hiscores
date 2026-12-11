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
    test('gives a signed-out visitor Sign in and a visitor menu with Settings and Help, with no bell', async ({ page }) => {
        const problems = watch(page);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/status': STATUS, 'GET /api/changelog': { releases: [] } });
        await page.goto('/');
        await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
        await expect(page.locator('.app__notifications-button')).toHaveCount(0);
        await expect(page.locator('.app__bottom-nav')).toHaveCount(0);

        await page.getByRole('button', { name: 'Visitor' }).click();
        await expect(page.getByRole('menuitem')).toHaveText(['Settings', 'Help']);
        await page.getByRole('menuitem', { name: 'Help' }).click();
        await expect(page).toHaveURL(/#\/help$/u);
        await expect(page.getByRole('heading', { name: 'Help', level: 1 })).toBeVisible();

        await page.getByRole('button', { name: 'Visitor' }).click();
        await page.getByRole('menuitem', { name: 'Settings' }).click();
        await expect(page).toHaveURL(/#\/settings$/u);
        await expect(page.getByRole('heading', { name: 'Sign in to manage your account' })).toBeVisible();
        await page.getByRole('button', { name: 'Visitor' }).click();
        await expect(page.getByRole('menuitem', { name: 'Settings' })).toHaveAttribute('aria-current', 'page');
        await page.keyboard.press('Escape');

        const wide = await page.evaluate(() => window.innerWidth >= 1024);
        const games = page.locator('.app__sidebar').getByRole('link', { name: 'Games', exact: true });
        if (wide) {
            await expect(games).toBeVisible();
            await expect(page.locator('.app__sidebar').getByRole('link')).toHaveText(['Games']);
        }
        else {
            await expect(page.locator('.app__nav-toggle')).toBeHidden();
            await expect(games).toBeHidden();
        }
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

test.describe('side bar', () => {
    test('cycles open, rail, and hidden on wide screens and remembers the state after a reload', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES });
        await page.goto('/');
        const wide = await page.evaluate(() => window.innerWidth >= 1024);
        const toggle = page.locator('.app__nav-toggle');
        const sidebar = page.locator('.app__sidebar');
        if (!wide) {
            await expect(toggle).toBeHidden();
            await expect(page.locator('.app__bottom-nav').getByRole('link')).toHaveText(['Games', 'My games', 'My scores']);
            expect(problems).toEqual([]);
            return;
        }
        await expect(toggle).toHaveAttribute('aria-label', 'Collapse navigation');
        await expect(sidebar).toBeVisible();
        const openWidth = (await sidebar.boundingBox()).width;

        await toggle.click();
        await expect(toggle).toHaveAttribute('aria-label', 'Hide navigation');
        await expect(toggle).toHaveAttribute('aria-expanded', 'false');
        await expect(sidebar).toBeVisible();
        expect((await sidebar.boundingBox()).width).toBeLessThan(openWidth / 2);

        await page.reload();
        await expect(toggle).toHaveAttribute('aria-label', 'Hide navigation');
        expect((await sidebar.boundingBox()).width).toBeLessThan(openWidth / 2);

        await toggle.click();
        await expect(toggle).toHaveAttribute('aria-label', 'Show navigation');
        await expect(sidebar).toBeHidden();
        await page.reload();
        await expect(sidebar).toBeHidden();

        await toggle.click();
        await expect(toggle).toHaveAttribute('aria-label', 'Collapse navigation');
        await expect(sidebar).toBeVisible();
        expect(problems).toEqual([]);
    });

    test('lists the owned games under My games and marks the shown game current', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        const requests = await mockApi(page, {
            'GET /api/games': GAMES,
            'GET /api/notifications': NOTES,
            'GET /api/games/2': GAMES[0],
            'GET /api/games/2/scores': { elements: [], 'page-size': 25, 'start-bookmark': null, 'end-bookmark': null }
        });
        await page.goto('/#/games/2');
        const sidebar = page.locator('.app__sidebar');
        // Phones hide the side bar, so CSS locators, which include hidden elements, check it at every width.
        await expect(sidebar.locator('a')).toHaveText(['Games', 'My games', 'SSnake', 'My scores']);
        // The side bar holds only its lists: no stray text such as a "null" left by an absent end list.
        expect(await sidebar.evaluate(nav => [...nav.childNodes].map(node => node.nodeName))).toEqual(['UL']);
        const snake = sidebar.locator('a[data-nav-game="2"]');
        await expect(snake).toHaveAttribute('href', '#/games/2');
        await expect(snake).toHaveAttribute('aria-current', 'page');
        await expect(snake.locator('.nav-item__mark')).toHaveAttribute('aria-hidden', 'true');
        await expect(sidebar.locator('a[data-nav="Games"]')).not.toHaveAttribute('aria-current', 'page');
        if (await page.evaluate(() => window.innerWidth >= 1024)) {
            await expect(sidebar.getByRole('link', { name: 'Snake' })).toBeVisible();
        }
        else {
            await expect(page.locator('.app__bottom-nav a[data-nav="Games"]')).toHaveAttribute('aria-current', 'page');
        }
        expect(requests).toContain('GET /api/games');
        expect(problems).toEqual([]);
    });

    test('names owned games and entries in rail tooltips without the monogram', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES });
        await page.goto('/');
        const sidebar = page.locator('.app__sidebar');
        await expect(sidebar.locator('a[data-nav-game="2"]')).toHaveAttribute('title', 'Snake');
        await expect(sidebar.locator('a[data-nav="My games"]')).toHaveAttribute('title', 'My games');
        if (await page.evaluate(() => window.innerWidth < 1024)) {
            expect(problems).toEqual([]);
            return;
        }
        await page.locator('.app__nav-toggle').click();
        await expect(page.locator('.app__nav-toggle')).toHaveAttribute('aria-label', 'Hide navigation');
        await sidebar.locator('a[data-nav-game="2"]').hover();
        await expect(page.locator('.tooltip--label').filter({ hasText: 'Snake' })).toBeVisible();
        await expect(page.locator('.tooltip--label').filter({ hasText: 'S Snake' })).toHaveCount(0);
        expect(problems).toEqual([]);
    });

    test('resizes the open side bar with the keyboard and keeps the width after a reload', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES });
        await page.goto('/');
        const separator = page.getByRole('separator', { name: 'Resize navigation sidebar' });
        if (await page.evaluate(() => window.innerWidth < 1024)) {
            await expect(separator).toBeHidden();
            expect(problems).toEqual([]);
            return;
        }
        const sidebar = page.locator('.app__sidebar');
        const before = (await sidebar.boundingBox()).width;
        await separator.focus();
        await page.keyboard.press('ArrowRight');
        await page.keyboard.press('ArrowRight');
        await expect.poll(async () => Math.round((await sidebar.boundingBox()).width - before)).toBe(32);
        await page.reload();
        await expect.poll(async () => Math.round((await sidebar.boundingBox()).width - before)).toBe(32);
        await separator.focus();
        await page.keyboard.press('Enter');
        await expect.poll(async () => Math.round((await sidebar.boundingBox()).width)).toBe(Math.round(before));
        expect(problems).toEqual([]);
    });
});

test.describe('view close button and view menu slot', () => {
    test('closes a utility view from the top bar or with Escape, back to the last primary view', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, {
            'GET /api/games': GAMES,
            'GET /api/notifications': NOTES,
            'GET /api/status': STATUS,
            'GET /api/changelog': { releases: [] },
            'GET /api/users/me/scores': { elements: [], 'page-size': 50, 'start-bookmark': null, 'end-bookmark': null }
        });
        await page.goto('/#/my-scores');
        await expect(page.getByRole('button', { name: /^Close/u })).toHaveCount(0);

        await page.goto('/#/help');
        const close = page.getByRole('button', { name: 'Close Help' });
        await expect(close).toBeVisible();
        const closeBox = await close.boundingBox();
        const accountBox = await page.getByRole('button', { name: 'Hilde Jansen' }).boundingBox();
        expect(closeBox.x).toBeLessThan(accountBox.x);
        await close.click();
        await expect(page).toHaveURL(/#\/my-scores$/u);
        await expect(page.getByRole('button', { name: /^Close/u })).toHaveCount(0);
        // Move the pointer off the close button's spot so reopening it does not open a label tooltip that takes Escape first.
        await page.mouse.move(0, 0);

        await page.goto('/#/inbox');
        await expect(page.getByRole('button', { name: 'Close the inbox' })).toBeVisible();
        await page.locator('body').press('Escape');
        await expect(page).toHaveURL(/#\/my-scores$/u);
        expect(problems).toEqual([]);
    });

    test('places the visitor close button between Sign in and the visitor menu, and closes with it or Escape', async ({ page }) => {
        const problems = watch(page);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/status': STATUS, 'GET /api/changelog': { releases: [] } });
        await page.goto('/#/help');
        const close = page.getByRole('button', { name: 'Close Help' });
        await expect(close).toBeVisible();
        const signIn = await page.getByRole('button', { name: 'Sign in' }).boundingBox();
        const closeBox = await close.boundingBox();
        const visitor = await page.getByRole('button', { name: 'Visitor' }).boundingBox();
        expect(closeBox.x).toBeGreaterThan(signIn.x + signIn.width - 1);
        expect(closeBox.x + closeBox.width).toBeLessThanOrEqual(visitor.x + 1);
        await expect(close).not.toHaveAttribute('title');
        await close.hover();
        await expect(page.locator('.tooltip--label').filter({ hasText: 'Close Help' })).toBeVisible();
        await close.click();
        await expect(page).toHaveURL(/#\/$/u);
        await page.mouse.move(0, 0);

        await page.goto('/#/settings');
        await expect(page.getByRole('button', { name: 'Close Settings' })).toBeVisible();
        await page.locator('body').press('Escape');
        await expect(page).toHaveURL(/#\/$/u);
        expect(problems).toEqual([]);
    });

    test('keeps Escape for an open menu instead of closing the view', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES, 'GET /api/status': STATUS, 'GET /api/changelog': { releases: [] } });
        await page.goto('/#/help');
        await page.getByRole('button', { name: 'Hilde Jansen' }).click();
        await expect(page.getByRole('menu')).toBeVisible();
        await page.keyboard.press('Escape');
        await expect(page.getByRole('menu')).toBeHidden();
        await expect(page).toHaveURL(/#\/help$/u);
        expect(problems).toEqual([]);
    });

    test('fills the view menu slot before the account button and empties it when the view leaves', async ({ page }) => {
        const problems = watch(page);
        await signInAs(page, USER);
        await mockApi(page, { 'GET /api/games': GAMES, 'GET /api/notifications': NOTES });
        await page.goto('/');
        const slot = page.locator('[data-view-actions]');
        await expect(slot).toBeHidden();
        await page.evaluate(async () => {
            const { createViewMenu } = await import('./js/view-actions.js');
            window.chosen = [];
            window.viewMenu = createViewMenu(document, document.querySelector('[data-view-actions]'), {
                label: 'Games actions',
                items: [{ label: 'Refresh', onSelect: () => window.chosen.push('refresh') }, { label: 'My games', href: '#/my-games' }]
            });
        });
        const more = page.getByRole('button', { name: 'Games actions' });
        await expect(slot).toBeVisible();
        await expect(more.locator('use')).toHaveAttribute('href', 'img/icons.svg#icon-more-vertical');
        expect((await more.boundingBox()).x).toBeLessThan((await page.getByRole('button', { name: 'Hilde Jansen' }).boundingBox()).x);
        await more.click();
        await expect(page.getByRole('menu', { name: 'Games actions' }).getByRole('menuitem')).toHaveText(['Refresh', 'My games']);
        await page.getByRole('menuitem', { name: 'Refresh' }).click();
        expect(await page.evaluate(() => window.chosen)).toEqual(['refresh']);
        await page.evaluate(() => window.viewMenu.destroy());
        await expect(slot).toBeHidden();
        await expect(more).toHaveCount(0);
        expect(problems).toEqual([]);
    });
});
