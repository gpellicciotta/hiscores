import { expect, test } from '@playwright/test';

const USER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };
const ERROR = (status, code, message) => ({ status, json: { status: 'error', code, message } });

const STATUS = {
    name: 'Hiscores',
    version: '0.1.2-pre',
    'build-time': '2026-12-08T10:15:00Z',
    description: 'Top scores across games',
    environment: 'production',
    'base-url': 'https://hiscores.pellicciotta.com/api',
    status: 'running',
    'repository-status': 'connected',
    'repository-version': '0.1',
    'uptime-millis': 86400000,
    uptime: '1 day',
    'min-client-versions': {}
};

const CHANGELOG = {
    releases: [
        {
            version: '0.1.2-pre',
            status: 'in-development',
            date: null,
            entries: [
                { category: 'FrontEnd', text: 'Added the web app Help view at `#/help`.' },
                { category: 'DevOps', text: 'Fixed `devops.py deploy` on Windows.' },
                { category: 'FrontEnd', text: 'Added the web app Inbox view.' }
            ]
        },
        {
            version: '0.1.1',
            status: 'released',
            date: '2026-12-08',
            entries: [
                { category: 'DevOps', text: 'Synced package versions during releases.' }
            ]
        },
        {
            version: '0.1.0',
            status: 'frozen',
            date: '2026-12-01',
            entries: [
                { category: 'BackEnd', text: 'Added the REST API and score ranking.' }
            ]
        },
        {
            version: '0.0.9',
            status: 'broken',
            date: '2026-11-20',
            entries: [
                { category: 'BackEnd', text: '**[breaking]** Renamed `hiscore-count` to `score-count`.' }
            ]
        }
    ]
};

/**
 * Collect console errors, page errors, and failed requests on a page.
 * @param {import('@playwright/test').Page} page the page to watch
 * @returns {string[]} recorded problems
 */
function watchErrors(page) {
    const problems = [];
    page.on('console', message => {
        if (message.type() === 'error') {
            problems.push(message.text());
        }
    });
    page.on('pageerror', error => problems.push(error.message));
    page.on('requestfailed', request => problems.push(`failed ${request.url()}`));
    return problems;
}

/**
 * Answer API routes from a table of `METHOD path` keys.
 * @param {import('@playwright/test').Page} page the page
 * @param {Record<string, unknown | ((request: import('@playwright/test').Request) => unknown)>} answers a JSON body, `{status, json}`, or a function
 * @returns {Promise<{requests: string[]}>} request log
 */
async function mockApi(page, answers) {
    const log = { requests: [] };
    await page.route('**/api/**', route => {
        const request = route.request();
        const url = new URL(request.url());
        log.requests.push(`${request.method()} ${url.pathname}`);
        const answer = answers[`${request.method()} ${url.pathname}`];
        const resolved = typeof answer === 'function' ? answer(request) : answer;
        if (resolved === undefined) {
            return route.fulfill(ERROR(404, 'not-found', 'No route'));
        }
        return resolved?.status && resolved?.json ? route.fulfill(resolved) : route.fulfill({ json: resolved });
    });
    return log;
}

/**
 * Start the page signed in as a regular user.
 * @param {import('@playwright/test').Page} page the page
 */
async function signIn(page) {
    await page.addInitScript(session => {
        localStorage.setItem('hiscores.session', JSON.stringify(session));
    }, { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user: USER });
}

test.describe('help', () => {
    test('closes for a visitor with Escape', async ({ page }) => {
        await mockApi(page, { 'GET /api/status': STATUS, 'GET /api/changelog': { releases: [] } });
        await page.goto('/#/help');
        await expect(page.getByRole('button', { name: 'Close Help' })).toBeVisible();
        await page.keyboard.press('Escape');
        await expect(page).toHaveURL(/#\/$/u);
    });
    test('works signed out and shows the help cards, version from /api/status, and release cards newest first', async ({ page }) => {
        const problems = watchErrors(page);
        const log = await mockApi(page, {
            'GET /api/status': STATUS,
            'GET /api/changelog': CHANGELOG
        });
        await page.goto('/#/help');

        await expect(page.getByRole('heading', { name: 'Help', level: 1 })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Sign in' }).first()).toBeVisible();

        for (const title of ['Application info & support', 'How to play and share scores', 'Sharing links', 'Recycle bin', 'Frequently asked questions']) {
            await expect(page.getByRole('heading', { name: title, level: 2 })).toBeVisible();
        }
        await expect(page.locator('[data-help-version]')).toContainText('Version 0.1.2-pre');
        await expect(page.locator('[data-help-version]')).toContainText('Dec 8, 2026');

        const releases = page.locator('[data-release-notes-release]');
        await expect(releases).toHaveCount(4);
        await expect(releases.nth(0).getByRole('heading', { name: 'v0.1.2-pre', level: 2 })).toBeVisible();
        await expect(releases.nth(0).locator('[data-release-notes-status="in-development"]')).toHaveText('In development');
        await expect(releases.nth(0)).toContainText('No release date');
        await expect(releases.nth(0).locator('[data-release-notes-latest]')).toHaveCount(0);
        await expect(releases.nth(0).locator('[data-release-notes-area="FrontEnd"] li')).toHaveCount(2);
        await expect(releases.nth(0).locator('[data-release-notes-area="DevOps"] li')).toHaveCount(1);
        await expect(releases.nth(0).locator('code', { hasText: '#/help' })).toBeVisible();

        await expect(releases.nth(1).getByRole('heading', { name: 'v0.1.1', level: 2 })).toBeVisible();
        await expect(releases.nth(1).locator('[data-release-notes-status="released"]')).toHaveText('Released');
        await expect(releases.nth(1)).toContainText('2026-12-08');
        await expect(releases.nth(1).locator('[data-release-notes-latest]')).toHaveText('Latest');

        await expect(releases.nth(2).getByRole('heading', { name: 'v0.1.0', level: 2 })).toBeVisible();
        await expect(releases.nth(2).locator('[data-release-notes-status="frozen"]')).toHaveText('Frozen');
        await expect(releases.nth(2).locator('[data-release-notes-latest]')).toHaveCount(0);

        await expect(releases.nth(3).getByRole('heading', { name: 'v0.0.9', level: 2 })).toBeVisible();
        await expect(releases.nth(3).locator('[data-release-notes-status="broken"]')).toHaveClass(/chip--danger/);
        await expect(releases.nth(3).locator('[data-release-notes-breaking]')).toHaveText('Breaking');

        const boxes = await page.locator('[data-help-page-section]').evaluateAll(cards => cards.map(card => card.getBoundingClientRect()));
        expect(boxes.length).toBeGreaterThanOrEqual(6);
        for (let index = 1; index < boxes.length; index++) {
            expect(boxes[index].top - boxes[index - 1].bottom).toBeGreaterThan(8);
        }
        expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
        expect(log.requests).toContain('GET /api/status');
        expect(log.requests).toContain('GET /api/changelog');
        expect(problems).toEqual([]);
    });

    test('works signed in without errors', async ({ page }) => {
        const problems = watchErrors(page);
        await signIn(page);
        await mockApi(page, {
            'GET /api/status': STATUS,
            'GET /api/changelog': CHANGELOG,
            'GET /api/notifications': [],
            'GET /api/games': []
        });
        await page.goto('/#/help');
        await expect(page.getByRole('heading', { name: 'Help', level: 1 })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Hilde Jansen' })).toBeVisible();
        await expect(page.locator('[data-release-notes-release]')).toHaveCount(4);
        expect(problems).toEqual([]);
    });

    test('filters cards by topic chip and applies the initial topic query parameter', async ({ page }) => {
        await mockApi(page, {
            'GET /api/status': STATUS,
            'GET /api/changelog': CHANGELOG
        });
        await page.goto('/#/help');
        await expect(page.locator('[data-release-notes-release]')).toHaveCount(4);

        await page.getByRole('button', { name: 'Release notes' }).click();
        await expect(page.getByRole('heading', { name: 'Sharing links', level: 2 })).toBeHidden();
        await expect(page.locator('[data-release-notes-release]').first()).toBeVisible();

        await page.getByRole('button', { name: 'Sharing links' }).click();
        await expect(page.getByRole('heading', { name: 'Sharing links', level: 2 })).toBeVisible();
        await expect(page.locator('[data-release-notes-release]').first()).toBeHidden();

        await page.getByRole('button', { name: 'All topics' }).click();
        await expect(page.getByRole('heading', { name: 'Application info & support', level: 2 })).toBeVisible();

        await page.goto('/#/help?topic=faq');
        await expect(page.getByRole('button', { name: 'FAQ' })).toHaveAttribute('aria-pressed', 'true');
        await expect(page.getByRole('heading', { name: 'Frequently asked questions', level: 2 })).toBeVisible();
        await expect(page.getByRole('heading', { name: 'Application info & support', level: 2 })).toBeHidden();
    });

    test('searches help cards, expands matching FAQ items, and shows an empty state on no match', async ({ page }) => {
        await mockApi(page, {
            'GET /api/status': STATUS,
            'GET /api/changelog': CHANGELOG
        });
        await page.goto('/#/help');
        await expect(page.locator('[data-release-notes-release]')).toHaveCount(4);

        const search = page.getByLabel('Search help');
        await search.fill('thirty days');
        await expect(page.getByRole('button', { name: 'How long do deleted games and scores stay in the recycle bin?' })).toHaveAttribute('aria-expanded', 'true');
        await expect(page.getByRole('heading', { name: 'Application info & support', level: 2 })).toBeHidden();

        await search.fill('zzznomatch');
        await expect(page.getByRole('heading', { name: 'No matching topics' })).toBeVisible();
        await page.getByRole('button', { name: 'Reset Search' }).click();
        await expect(search).toHaveValue('');
        await expect(page.getByRole('heading', { name: 'Application info & support', level: 2 })).toBeVisible();
    });

    test('toggles FAQ questions individually and with Expand All / Collapse All', async ({ page }) => {
        await mockApi(page, {
            'GET /api/status': STATUS,
            'GET /api/changelog': CHANGELOG
        });
        await page.goto('/#/help');

        const firstQuestion = page.getByRole('button', { name: 'How are scores ranked?' });
        await expect(firstQuestion).toHaveAttribute('aria-expanded', 'false');
        await firstQuestion.click();
        await expect(firstQuestion).toHaveAttribute('aria-expanded', 'true');

        await page.getByRole('button', { name: 'Expand All' }).click();
        await expect(page.getByRole('button', { name: 'Collapse All' })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Why was my score not saved?' })).toHaveAttribute('aria-expanded', 'true');

        await page.getByRole('button', { name: 'Collapse All' }).click();
        await expect(firstQuestion).toHaveAttribute('aria-expanded', 'false');
    });

    test('shows an empty message when the server has no changelog (404)', async ({ page }) => {
        await mockApi(page, {
            'GET /api/status': STATUS,
            'GET /api/changelog': ERROR(404, 'no-changelog', 'No changelog')
        });
        await page.goto('/#/help');

        await expect(page.locator('[data-help-version]')).toContainText('Version 0.1.2-pre');
        await expect(page.getByText('No release notes available.')).toBeVisible();
    });

    test('offers independent retries when status or changelog fails to load', async ({ page }) => {
        let statusFails = true;
        let changelogFails = true;
        await mockApi(page, {
            'GET /api/status': () => (statusFails ? ERROR(500, 'internal-error', 'Status failed') : STATUS),
            'GET /api/changelog': () => (changelogFails ? ERROR(500, 'internal-error', 'Changelog failed') : CHANGELOG)
        });
        await page.goto('/#/help');

        await expect(page.getByText('Application info could not be loaded. Try again.')).toBeVisible();
        await expect(page.getByText('Release notes could not be loaded. Try again.')).toBeVisible();

        statusFails = false;
        await page.locator('[data-help-page-section]').first().getByRole('button', { name: 'Retry' }).click();
        await expect(page.locator('[data-help-version]')).toContainText('Version 0.1.2-pre');
        await expect(page.getByText('Release notes could not be loaded. Try again.')).toBeVisible();

        changelogFails = false;
        await page.locator('[data-help-page-topics="release-notes"]').getByRole('button', { name: 'Retry' }).click();
        await expect(page.locator('[data-release-notes-release]')).toHaveCount(4);
    });
});
