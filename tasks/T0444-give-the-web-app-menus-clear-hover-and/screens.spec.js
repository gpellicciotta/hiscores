// Screenshot capture for T0444: copy into webapp/tests/e2e, run with SHOT_DIR and SHOT_PREFIX, then remove the copy.
import { expect, test } from '@playwright/test';

const ADMIN = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner', 'admin'], timezone: 'UTC', 'deletion-time': null };
const SNAKE = { id: 2, name: 'Snake', description: 'Classic arcade snake', 'score-count': 25, 'owner-id': 3, 'owner-name': 'Hilde Jansen', revision: 4 };
const SCORES = [
    { id: 12, 'game-id': 2, 'game-name': 'Snake', 'player-id': 3, 'player-name': 'Hilde', score: 4310, rank: 1, 'achievement-time': '2026-11-24T10:15:00.000Z' }
];
const ANSWERS = {
    'GET /api/games': [SNAKE],
    'GET /api/games/2': SNAKE,
    'GET /api/games/2/scores': SCORES,
    'GET /api/notifications': [],
    'GET /api/users/me': ADMIN
};
const dir = process.env.SHOT_DIR;
const prefix = process.env.SHOT_PREFIX ?? 'before';

for (const width of [390, 1280]) {
    for (const scheme of ['light', 'dark']) {
        test(`${width} ${scheme}`, async ({ page }) => {
            const problems = [];
            page.on('console', message => message.type() === 'error' && problems.push(message.text()));
            page.on('pageerror', error => problems.push(error.message));
            page.on('response', response => response.status() >= 400 && problems.push(`${response.status()} ${response.url()}`));
            await page.setViewportSize({ width, height: 844 });
            await page.emulateMedia({ colorScheme: scheme, reducedMotion: 'reduce' });
            await page.addInitScript(session => localStorage.setItem('hiscores.session', JSON.stringify(session)),
                { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user: ADMIN });
            await page.route('**/api/**', route => {
                const request = route.request();
                const answer = ANSWERS[`${request.method()} ${new URL(request.url()).pathname}`];
                return answer === undefined ? route.fulfill({ status: 404, json: { status: 'error', code: 'not-found', message: 'No route' } }) : route.fulfill({ json: answer });
            });
            const name = suffix => `${dir}/${prefix}-${suffix}-${width}-${scheme}.png`;

            await page.goto('/#/settings');
            await expect(page.getByLabel('Time zone')).toBeVisible();
            await page.evaluate(() => document.fonts.ready);
            await page.screenshot({ path: name('settings'), fullPage: true });

            await page.getByRole('button', { name: 'Hilde Jansen' }).click();
            await page.getByRole('menuitem', { name: 'Recycle bin' }).hover();
            await page.screenshot({ path: name('user-menu') });
            await page.keyboard.press('Escape');

            await page.goto('/#/games/2');
            await expect(page.getByRole('table', { name: 'Snake leaderboard' })).toBeVisible();
            await page.getByRole('button', { name: 'Snake actions' }).click();
            await page.getByRole('menuitem', { name: 'Edit game' }).hover();
            await page.screenshot({ path: name('game-menu') });
            expect(problems).toEqual([]);
        });
    }
}
