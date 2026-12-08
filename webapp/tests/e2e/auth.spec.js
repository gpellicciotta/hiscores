import { expect, test } from '@playwright/test';

const AUTH_SIGN_IN = 'https://auth.pellicciotta.com/sign-in**';
const USER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };

/**
 * Stand in for the Auth sign-in page and the Hiscores sign-in routes.
 * @param {import('@playwright/test').Page} page the page
 * @param {{returnState?: (sent: string) => string, onApi?: (request: import('@playwright/test').Request) => void}} [options] the state Auth returns, and a spy on API calls
 * @returns {{requests: string[]}} the API requests the page made, as `METHOD path`
 */
async function mockSignIn(page, { returnState = sent => sent } = {}) {
    const requests = [];
    await page.route(AUTH_SIGN_IN, route => {
        const url = new URL(route.request().url());
        const back = new URL(url.searchParams.get('app-redirect-url'));
        back.hash = `#/auth-callback?authorization-code=code-1&state=${encodeURIComponent(returnState(url.searchParams.get('app-state')))}`;
        return route.fulfill({ status: 302, headers: { location: back.toString() } });
    });
    await page.route('**/api/**', route => {
        const request = route.request();
        const { pathname } = new URL(request.url());
        requests.push(`${request.method()} ${pathname}|${request.headers().authorization ?? ''}`);
        const answers = {
            'GET /api/games': [],
            'GET /api/auth-token/callback': { email: USER.email, 'one-time-passcode': 'k7Qp2xYw' },
            'POST /api/auth-token': { id: 91, 'user-id': 3, email: USER.email, 'bearer-token': 'session-token', 'expiration-time': '2099-01-01T00:00:00Z' },
            'GET /api/users/me': USER
        };
        const answer = answers[`${request.method()} ${pathname}`];
        if (request.method() === 'DELETE') {
            return route.fulfill({ status: 204 });
        }
        return answer === undefined ? route.fulfill({ status: 404, json: { status: 'error', code: 'not-found', message: 'No route' } }) : route.fulfill({ json: answer });
    });
    return { requests };
}

test('signs in through Auth and shows the account menu', async ({ page }) => {
    const { requests } = await mockSignIn(page);
    await page.goto('/');
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page.getByRole('button', { name: 'Hilde Jansen' })).toBeVisible();
    await expect(page).toHaveURL(/#\/$/u);
    expect(requests).toContain('GET /api/users/me|Bearer session-token');
    expect(requests.some(request => request.startsWith('POST /api/auth-token|Basic '))).toBe(true);
    expect(requests.some(request => request.includes('authorization-code'))).toBe(false);
    const stored = await page.evaluate(() => JSON.parse(localStorage.getItem('hiscores.session')));
    expect(stored).toMatchObject({ token: 'session-token', user: { id: 3 } });
    await page.reload();
    await expect(page.getByRole('button', { name: 'Hilde Jansen' })).toBeVisible();
});

test('returns to the route the sign-in started from', async ({ page }) => {
    await mockSignIn(page);
    await page.goto('/#/account');
    await page.locator('[data-top-actions]').getByRole('button', { name: 'Sign in' }).click();
    await expect(page.getByRole('button', { name: 'Hilde Jansen' })).toBeVisible();
    await expect(page).toHaveURL(/#\/account$/u);
});

test('refuses a return with a state this tab did not send', async ({ page }) => {
    const { requests } = await mockSignIn(page, { returnState: () => 'forged' });
    await page.goto('/');
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page.getByRole('heading', { name: 'Sign-in failed' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
    expect(requests.some(request => request.includes('/auth-token'))).toBe(false);
    expect(await page.evaluate(() => localStorage.getItem('hiscores.session'))).toBeNull();
    await expect(page).toHaveURL(/#\/auth-callback$/u);
});

test('signs out and forgets the session', async ({ page }) => {
    const { requests } = await mockSignIn(page);
    await page.goto('/');
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page.getByRole('button', { name: 'Hilde Jansen' })).toBeVisible();
    await page.goto('/#/account');
    await page.getByRole('button', { name: 'Sign out' }).click();
    await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible();
    expect(requests).toContain('DELETE /api/auth-token|Bearer session-token');
    expect(await page.evaluate(() => localStorage.getItem('hiscores.session'))).toBeNull();
});

test('tells the user when the session has expired and loads the public page again', async ({ page }) => {
    await page.route('**/api/games**', route => route.fulfill(route.request().headers().authorization
        ? { status: 401, json: { status: 'error', code: 'unauthorized', message: 'Expired' } }
        : { json: [{ id: 2, name: 'Snake', description: null, 'score-count': 25 }] }));
    await page.addInitScript(() => {
        localStorage.setItem('hiscores.session', JSON.stringify({ token: 'old', expiry: '2099-01-01T00:00:00Z', user: { id: 3, name: 'Hilde Jansen', email: 'h@example.com', realms: ['owner'] } }));
    });
    await page.goto('/');
    await expect(page.getByText('Your session has expired')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Sign in' }).first()).toBeVisible();
    await expect(page.getByText('Snake')).toBeVisible();
    expect(await page.evaluate(() => localStorage.getItem('hiscores.session'))).toBeNull();
});
