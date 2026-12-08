import { expect, test } from '@playwright/test';

const AUTH_SIGN_IN = 'https://auth.pellicciotta.com/sign-in**';
const ADMIN = { id: 1, name: 'Alex North', email: 'alex@example.com', realms: ['admin', 'owner'] };
const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const NAV = ['Overview', 'Users', 'Games', 'Tokens', 'Logs', 'Changelog'];

/**
 * Collect console errors, page errors, failed requests, and error responses of a page.
 * @param {import('@playwright/test').Page} page the page to watch
 * @returns {{problems: string[], urls: string[]}} the problems and every requested URL, filled while the page runs
 */
function watch(page) {
    const seen = { problems: [], urls: [] };
    page.on('console', message => {
        if (message.type() === 'error') {
            seen.problems.push(message.text());
        }
    });
    page.on('pageerror', error => seen.problems.push(error.message));
    page.on('requestfailed', request => seen.problems.push(`failed ${request.url()}`));
    page.on('request', request => seen.urls.push(request.url()));
    page.on('response', response => {
        if (response.status() >= 400) {
            seen.problems.push(`${response.status()} ${response.url()}`);
        }
    });
    return seen;
}

/**
 * Store a signed-in session before the page loads.
 * @param {import('@playwright/test').Page} page the page
 * @param {object} user the signed-in user
 * @returns {Promise<void>} resolves once the script is registered
 */
function signedInAs(page, user) {
    return page.addInitScript(session => {
        if (!localStorage.getItem('hiscores.session')) {
            localStorage.setItem('hiscores.session', JSON.stringify(session));
        }
    }, { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user });
}

/**
 * Answer the API: record each request and fulfill the sign-in routes.
 * @param {import('@playwright/test').Page} page the page
 * @param {object} [user] the user the server reports for `GET /api/users/me`
 * @returns {Promise<Array<{line: string, headers: Record<string, string>}>>} the requests the page made
 */
async function mockApi(page, user = ADMIN) {
    const requests = [];
    await page.route('**/api/**', route => {
        const request = route.request();
        const { pathname } = new URL(request.url());
        const line = `${request.method()} ${pathname}`;
        requests.push({ line, headers: request.headers() });
        const answers = {
            'GET /api/auth-token/callback': { email: user.email, 'one-time-passcode': 'k7Qp2xYw' },
            'POST /api/auth-token': { id: 91, 'user-id': user.id, email: user.email, 'bearer-token': 'fresh-token', 'expiration-time': '2099-01-01T00:00:00Z' },
            'GET /api/users/me': user
        };
        if (request.method() === 'DELETE') {
            return route.fulfill({ status: 204 });
        }
        return answers[line] === undefined
            ? route.fulfill({ status: 404, json: { status: 'error', code: 'not-found', message: 'No route' } })
            : route.fulfill({ json: answers[line] });
    });
    return requests;
}

test('asks a signed-out visitor to sign in and offers Sign in', async ({ page }) => {
    const seen = watch(page);
    const response = await page.goto('/admin/');
    expect(response.status()).toBe(200);
    await expect(page.getByRole('button', { name: 'Sign in', exact: true })).toBeVisible();
    await expect(page.getByText('Sign in with an administrator account to use the Admin Console.')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Overview' })).toBeVisible();
    expect(seen.problems).toEqual([]);
});

test('shows the shell with the neutral look, the six screens, and no errors for an admin', async ({ page }, testInfo) => {
    const seen = watch(page);
    await signedInAs(page, ADMIN);
    await mockApi(page);
    await page.goto('/admin');
    await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();
    await expect(page).toHaveTitle('Overview · Hiscores Admin');
    const nav = page.getByRole('navigation', { name: 'Main' });
    await expect(nav.getByRole('link')).toHaveText([...NAV, 'Back to Hiscores']);
    await expect(nav.getByRole('link', { name: 'Overview' })).toHaveAttribute('aria-current', 'page');
    await expect(page.locator('[data-admin-placeholder="overview"]')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Alex North' })).toBeVisible();
    await page.evaluate(() => document.fonts.ready);
    const ground = await page.evaluate(() => {
        const probe = document.createElement('div');
        probe.style.backgroundColor = 'var(--color-bg)';
        document.body.append(probe);
        const expected = getComputedStyle(probe).backgroundColor;
        probe.remove();
        return { expected, actual: getComputedStyle(document.body).backgroundColor };
    });
    expect(ground.actual).toBe(ground.expected);
    expect(ground.actual).not.toBe('rgba(0, 0, 0, 0)');
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow).toBeLessThanOrEqual(0);
    expect(seen.urls.some(url => url.includes('/looks/neutral/'))).toBe(true);
    expect(seen.urls.some(url => url.includes('/looks/bright/'))).toBe(false);
    await page.screenshot({ path: testInfo.outputPath('overview.png') });
    expect(seen.problems).toEqual([]);
});

test('routes each screen, a user id, and an unknown route', async ({ page }) => {
    await signedInAs(page, ADMIN);
    await mockApi(page);
    await page.goto('/admin/#/users');
    for (const name of NAV) {
        await page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name, exact: true }).click();
        await expect(page.getByRole('heading', { name, level: 1 })).toBeVisible();
        await expect(page).toHaveURL(new RegExp(`#/${name.toLowerCase()}$`, 'u'));
        await expect(page.locator(`[data-admin-placeholder="${name.toLowerCase()}"]`)).toBeVisible();
    }
    await page.goto('/admin/#/users/42');
    await expect(page.getByRole('heading', { name: 'Users', level: 1 })).toBeVisible();
    await expect(page.getByText('Selected user: 42.')).toBeVisible();
    await page.goto('/admin/#/nowhere');
    await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();
    await page.goto('/admin/users');
    await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();
});

test('shows the account menu with the name, a link back to Hiscores, and Sign out', async ({ page }) => {
    await signedInAs(page, ADMIN);
    await mockApi(page);
    await page.goto('/admin/');
    await page.getByRole('button', { name: 'Alex North' }).click();
    const menu = page.getByRole('menu');
    await expect(menu).toContainText('Alex North');
    await expect(menu.getByRole('menuitem', { name: 'Hiscores' })).toHaveAttribute('href', '/');
    await expect(menu.getByRole('menuitem', { name: 'Sign out', exact: true })).toBeVisible();
});

test('refuses a user without the admin realm and links back to Hiscores', async ({ page }) => {
    const seen = watch(page);
    await signedInAs(page, OWNER);
    await mockApi(page, OWNER);
    await page.goto('/admin/');
    await expect(page.getByText('Hilde Jansen does not have the admin role, so the Admin Console is not available.')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Back to Hiscores' })).toHaveAttribute('href', '/');
    await expect(page.getByRole('link', { name: 'Overview' })).toHaveCount(0);
    expect(seen.problems).toEqual([]);
});

test('signs in through Auth, identifies as hiscores.admin, and returns to the route it started from', async ({ page }) => {
    const seen = watch(page);
    await page.route(AUTH_SIGN_IN, route => {
        const url = new URL(route.request().url());
        const back = new URL(url.searchParams.get('app-redirect-url'));
        expect(back.pathname).toMatch(/^\/admin\/?$/u);
        back.hash = `#/auth-callback?authorization-code=code-1&state=${encodeURIComponent(url.searchParams.get('app-state'))}`;
        return route.fulfill({ status: 302, headers: { location: back.toString() } });
    });
    const requests = await mockApi(page);
    await page.goto('/admin/#/logs');
    // Leaving for Auth aborts requests still under way, which the watcher would report as failures.
    await page.waitForLoadState('networkidle');
    await page.getByRole('button', { name: 'Sign in', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Logs', level: 1 })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Alex North' })).toBeVisible();
    await expect(page).toHaveURL(/\/admin\/#\/logs$/u);
    expect(requests.map(request => request.line)).toEqual(['GET /api/auth-token/callback', 'POST /api/auth-token', 'GET /api/users/me']);
    expect(requests.every(request => request.headers['client-version'] === 'hiscores.admin/0.1.0')).toBe(true);
    expect(requests[2].headers.authorization).toBe('Bearer fresh-token');
    expect(seen.urls.some(url => url.includes('authorization-code') && !url.includes('auth.pellicciotta.com') && !url.includes('/api/'))).toBe(false);
    const stored = await page.evaluate(() => JSON.parse(localStorage.getItem('hiscores.session')));
    expect(stored).toMatchObject({ token: 'fresh-token', user: { id: 1 } });
    await page.reload();
    await expect(page.getByRole('button', { name: 'Alex North' })).toBeVisible();
    expect(seen.problems).toEqual([]);
});

test('rejects a sign-in whose state does not match and says why', async ({ page }) => {
    await page.route(AUTH_SIGN_IN, route => {
        const back = new URL(new URL(route.request().url()).searchParams.get('app-redirect-url'));
        back.hash = '#/auth-callback?authorization-code=code-1&state=forged';
        return route.fulfill({ status: 302, headers: { location: back.toString() } });
    });
    const requests = await mockApi(page);
    await page.goto('/admin/');
    await page.getByRole('button', { name: 'Sign in', exact: true }).click();
    await expect(page.getByText('The sign-in did not start in this browser tab.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Sign in', exact: true })).toBeVisible();
    expect(requests).toEqual([]);
    expect(await page.evaluate(() => localStorage.getItem('hiscores.session'))).toBeNull();
});

test('signs out: revokes the token on the server, forgets it, and shows the signed-out shell', async ({ page }) => {
    await signedInAs(page, ADMIN);
    const requests = await mockApi(page);
    await page.goto('/admin/');
    await page.getByRole('button', { name: 'Alex North' }).click();
    await page.getByRole('menuitem', { name: 'Sign out', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Sign in', exact: true })).toBeVisible();
    await expect(page.getByText('You are signed out.')).toBeVisible();
    await expect.poll(() => requests.map(request => request.line)).toContain('DELETE /api/auth-token');
    const revoke = requests.find(request => request.line === 'DELETE /api/auth-token');
    expect(revoke.headers.authorization).toBe('Bearer session-token');
    expect(revoke.headers['client-version']).toBe('hiscores.admin/0.1.0');
    expect(await page.evaluate(() => localStorage.getItem('hiscores.session'))).toBeNull();
});

test('forgets a session the server rejects with 401 and asks to sign in again', async ({ page }) => {
    await signedInAs(page, ADMIN);
    await mockApi(page);
    await page.goto('/admin/');
    await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();
    // A second console in a spare host stands in for a screen whose request the server answers with 401.
    const answer = await page.evaluate(async () => {
        const { initAdmin } = await import('/admin/js/main.js');
        const host = document.createElement('div');
        document.body.append(host);
        const rejecting = async () => new Response(JSON.stringify({ status: 'error', code: 'unauthorized', message: 'Expired' }), { status: 401 });
        const { api, started } = initAdmin(document, { fetch: rejecting, root: host });
        await started;
        await api.listUsers().catch(() => {});
        return { text: host.textContent, session: localStorage.getItem('hiscores.session') };
    });
    expect(answer.text).toContain('Your session ended. Sign in again.');
    expect(answer.session).toBeNull();
});
