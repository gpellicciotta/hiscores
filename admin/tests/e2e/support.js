/* Shared helpers of the end-to-end checks: the fixtures, a mock of the REST API, and a watcher for page problems. */

export const ADMIN = { id: 1, name: 'Alex North', email: 'alex@example.com', realms: ['admin', 'owner'] };
export const OWNER = { id: 3, name: 'Hilde Jansen', email: 'hilde@example.com', realms: ['owner'] };

/**
 * Create the data the mock API serves; every call returns fresh copies, so tests can change them.
 * @returns {Record<string, unknown>} the data
 */
export function createData() {
    return {
        status: {
            name: 'Hiscores',
            version: '0.1.0-pre',
            'build-time': '2026-12-01T09:00:00Z',
            environment: 'test',
            'base-url': 'http://localhost:8080/api',
            status: 'running',
            'repository-status': 'connected',
            'repository-version': '0.1.0',
            'uptime-millis': 86_400_000,
            uptime: '1 day',
            'logged-in-session-count': 4
        },
        users: [
            { ...ADMIN, 'creation-time': '2026-11-01T09:00:00Z', 'last-activity-time': '2026-12-08T07:55:00Z', 'deletion-time': null },
            { ...OWNER, 'creation-time': '2026-11-02T09:00:00Z', 'last-activity-time': '2026-12-07T21:40:00Z', 'deletion-time': null },
            { id: 4, name: 'Morgan Lee', email: 'morgan@example.com', realms: ['owner'], 'creation-time': '2026-11-03T09:00:00Z', 'last-activity-time': null, 'deletion-time': '2026-12-01T10:00:00Z' }
        ],
        games: [
            { id: 2, name: 'Snake', description: null, 'score-count': 25, 'owner-id': 3, 'owner-name': 'Hilde Jansen', 'creation-time': '2026-11-20T08:00:00Z', 'last-update-time': '2026-11-24T10:15:01Z', 'deletion-time': null, revision: 4 },
            { id: 3, name: 'Pong', description: null, 'score-count': 3, 'owner-id': 4, 'owner-name': 'Morgan Lee', 'creation-time': '2026-11-21T08:00:00Z', 'last-update-time': '2026-11-21T08:00:00Z', 'deletion-time': null, revision: 1 },
            { id: 5, name: 'Tetris', description: null, 'score-count': 0, 'owner-id': 1, 'owner-name': 'Alex North', 'creation-time': '2026-11-22T08:00:00Z', 'last-update-time': '2026-11-22T08:00:00Z', 'deletion-time': null, revision: 1 }
        ],
        addScoreTokens: {
            2: [
                { id: 245, 'game-id': 2, 'bearer-token': 'secret-245', 'creation-time': '2026-11-24T10:00:00Z', 'last-activity-time': '2026-11-30T08:02:00Z', 'expiry-time': null },
                { id: 249, 'game-id': 2, 'bearer-token': 'secret-249', 'creation-time': '2026-12-01T10:00:00Z', 'last-activity-time': null, 'expiry-time': null }
            ]
        },
        tokens: [
            { id: 91, type: 'session', 'user-id': 1, 'user-email': 'alex@example.com', 'user-name': 'Alex North', 'game-id': null, 'game-name': null, current: true, 'creation-time': '2026-12-08T07:55:00Z', 'last-activity-time': '2026-12-08T08:12:00Z', 'expiry-time': '2099-01-01T00:00:00Z', expired: false },
            { id: 92, type: 'session', 'user-id': 3, 'user-email': 'hilde@example.com', 'user-name': 'Hilde Jansen', 'game-id': null, 'game-name': null, current: false, 'creation-time': '2026-12-05T20:01:00Z', 'last-activity-time': '2026-12-07T21:40:00Z', 'expiry-time': '2099-01-01T00:00:00Z', expired: false },
            { id: 245, type: 'add-score', 'user-id': null, 'user-email': null, 'user-name': null, 'game-id': 2, 'game-name': 'Snake', current: false, 'creation-time': '2026-11-24T10:00:00Z', 'last-activity-time': '2026-11-30T08:02:00Z', 'expiry-time': null, expired: false },
            { id: 199, type: 'add-score', 'user-id': null, 'user-email': null, 'user-name': null, 'game-id': 3, 'game-name': 'Pong', current: false, 'creation-time': '2026-10-02T11:30:00Z', 'last-activity-time': null, 'expiry-time': '2026-11-02T11:30:00Z', expired: true }
        ],
        logs: [
            { id: 3, 'creation-time': '2026-12-08T08:00:03Z', severity: 'error', logger: 'hiscores.database', message: 'Connection pool exhausted' },
            { id: 2, 'creation-time': '2026-12-08T08:00:02Z', severity: 'warning', logger: 'hiscores.scores', message: 'Score of game 2 ignored: rank 31 is beyond score-count 25' },
            { id: 1, 'creation-time': '2026-12-08T08:00:01Z', severity: 'info', logger: 'hiscores.server', message: 'Server started on port 8080' }
        ],
        changelog: {
            releases: [
                { version: '0.1.0-pre', status: 'in-development', date: null, entries: [{ category: 'BackEnd', text: 'Added the MariaDB schema.' }, { category: 'Admin', text: 'Added the Admin Console screens.' }] },
                { version: '0.0.9', status: 'released', date: '2026-11-01', entries: [{ category: 'Other', text: 'First preview.' }] }
            ]
        }
    };
}

/**
 * Collect console errors, page errors, failed requests, and error responses of a page.
 * @param {import('@playwright/test').Page} page the page to watch
 * @returns {{problems: string[], urls: string[]}} the problems and every requested URL, filled while the page runs
 */
export function watch(page) {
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
export function signedInAs(page, user) {
    return page.addInitScript(session => {
        if (!localStorage.getItem('hiscores.session')) {
            localStorage.setItem('hiscores.session', JSON.stringify(session));
        }
    }, { token: 'session-token', expiry: '2099-01-01T00:00:00Z', user });
}

/**
 * Answer the API from the data: record each request, serve the lists as pages when asked, and apply deletions and user changes.
 * @param {import('@playwright/test').Page} page the page
 * @param {object} [options] the options
 * @param {object} [options.user] the user the server reports for `GET /api/users/me`
 * @param {Record<string, unknown>} [options.data] the data, `createData()` by default
 * @param {boolean} [options.noChangelog] answer `404 no-changelog` for the changelog
 * @returns {Promise<{requests: Array<{line: string, headers: Record<string, string>, body: unknown}>, data: Record<string, unknown>}>} what the page requested, and the data
 */
export async function mockApi(page, { user = ADMIN, data = createData(), noChangelog = false } = {}) {
    const requests = [];
    const paged = (request, elements) => (new URL(request.url()).searchParams.has('page')
        ? { elements, 'page-size': 20, 'start-bookmark': null, 'end-bookmark': null }
        : elements);
    await page.route('**/api/**', route => {
        const request = route.request();
        const { pathname } = new URL(request.url());
        const line = `${request.method()} ${pathname}`;
        const body = request.postDataJSON();
        requests.push({ line, headers: request.headers(), body });
        const [, , resource, id, sub] = pathname.split('/');
        const found = list => list.find(item => String(item.id) === id);
        const ok = message => route.fulfill({ json: { status: 'ok', message } });
        const missing = () => route.fulfill({ status: 404, json: { status: 'error', code: 'not-found', message: 'No route' } });
        const method = request.method();

        if (line === 'GET /api/auth-token/callback') {
            return route.fulfill({ json: { email: user.email, 'one-time-passcode': 'k7Qp2xYw' } });
        }
        if (line === 'POST /api/auth-token') {
            return route.fulfill({ json: { id: 91, 'user-id': user.id, email: user.email, 'bearer-token': 'fresh-token', 'expiration-time': '2099-01-01T00:00:00Z' } });
        }
        if (line === 'DELETE /api/auth-token') {
            return route.fulfill({ status: 204 });
        }
        if (line === 'GET /api/users/me') {
            return route.fulfill({ json: user });
        }
        if (line === 'GET /api/status') {
            return route.fulfill({ json: data.status });
        }
        if (line === 'GET /api/changelog') {
            return noChangelog
                ? route.fulfill({ status: 404, json: { status: 'error', code: 'no-changelog', message: 'No CHANGELOG.md' } })
                : route.fulfill({ json: data.changelog });
        }
        if (line === 'GET /api/logs') {
            return route.fulfill({ json: data.logs });
        }
        if (resource === 'users' && !id && method === 'GET') {
            return route.fulfill({ json: paged(request, data.users) });
        }
        if (resource === 'users' && id) {
            const target = found(data.users);
            if (!target) {
                return missing();
            }
            if (method === 'GET') {
                return route.fulfill({ json: target });
            }
            if (method === 'PUT') {
                if (body.delete) {
                    target['deletion-time'] = '2026-12-08T09:00:00Z';
                }
                else if (body['undo-delete']) {
                    target['deletion-time'] = null;
                }
                else {
                    Object.assign(target, body);
                }
                return route.fulfill({ json: target });
            }
            if (method === 'DELETE') {
                data.users = data.users.filter(item => item !== target);
                return ok('Deleted');
            }
        }
        if (resource === 'games' && !id && method === 'GET') {
            return route.fulfill({ json: paged(request, data.games) });
        }
        if (resource === 'games' && id && sub === 'add-score-tokens' && method === 'GET') {
            return route.fulfill({ json: data.addScoreTokens[id] ?? [] });
        }
        if (resource === 'games' && id && !sub && method === 'DELETE') {
            data.games = data.games.filter(item => String(item.id) !== id);
            return ok('Deleted');
        }
        if (resource === 'tokens' && !id && method === 'GET') {
            return route.fulfill({ json: paged(request, data.tokens) });
        }
        if (resource === 'tokens' && id && method === 'DELETE') {
            data.tokens = data.tokens.filter(item => String(item.id) !== id);
            return ok(`Token #${id} has been revoked`);
        }
        return missing();
    });
    return { requests, data };
}
