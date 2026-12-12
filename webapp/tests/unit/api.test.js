import { describe, expect, it } from 'vitest';
import { ApiError, CLIENT_VERSION, createApiClient } from '../../src/js/api.js';

/**
 * Create a fake fetch that records requests and answers from a queue.
 * @param {Array<{status?: number, body?: unknown, headers?: Record<string, string>}>} answers the answers, in order
 * @returns {{fetch: Function, calls: Array<{url: string, options: object}>}} the fetch and its recorded calls
 */
function fakeFetch(answers) {
    const calls = [];
    const fetch = async (url, options) => {
        calls.push({ url, options });
        const answer = answers.shift() ?? {};
        const status = answer.status ?? 200;
        return {
            ok: status >= 200 && status < 300,
            status,
            headers: new Map(Object.entries(answer.headers ?? {})),
            json: async () => {
                if (answer.body === undefined) {
                    throw new SyntaxError('no body');
                }
                return answer.body;
            }
        };
    };
    return { fetch, calls };
}

describe('createApiClient requests', () => {
    it('sends Accept and Client-Version, and no Authorization without a session', async () => {
        const { fetch, calls } = fakeFetch([{ body: [] }]);
        await createApiClient({ fetch }).listGames();
        expect(calls[0].url).toBe('/api/games');
        expect(calls[0].options.method).toBe('GET');
        expect(calls[0].options.headers).toEqual({ Accept: 'application/json', 'Client-Version': `hiscores.webapp/${CLIENT_VERSION}` });
    });

    it('reports the client name and version it is given, so the Admin Console identifies itself', async () => {
        const { fetch, calls } = fakeFetch([{ body: [] }]);
        await createApiClient({ fetch, clientName: 'hiscores.admin', clientVersion: '1.2.3' }).listGames();
        expect(calls[0].options.headers['Client-Version']).toBe('hiscores.admin/1.2.3');
    });

    it('sends the session token as a Bearer credential', async () => {
        const { fetch, calls } = fakeFetch([{ body: {} }]);
        await createApiClient({ fetch, getToken: () => 'abc' }).getUser('me');
        expect(calls[0].url).toBe('/api/users/me');
        expect(calls[0].options.headers.Authorization).toBe('Bearer abc');
    });

    it('encodes query parameters and skips empty ones', async () => {
        const { fetch, calls } = fakeFetch([{ body: [] }]);
        await createApiClient({ fetch }).listGames({ q: 'a b&c', 'owner-id': 'me', page: undefined, extra: '' });
        expect(calls[0].url).toBe('/api/games?q=a+b%26c&owner-id=me');
    });

    it('checks a game name with the session and URL encoding', async () => {
        const { fetch, calls } = fakeFetch([{ body: { available: false } }]);
        expect(await createApiClient({ fetch, getToken: () => 'abc' }).checkGameName('A & B')).toEqual({ available: false });
        expect(calls[0].url).toBe('/api/games/name-availability?name=A+%26+B');
        expect(calls[0].options.headers.Authorization).toBe('Bearer abc');
    });

    it('sends a JSON body with its content type', async () => {
        const { fetch, calls } = fakeFetch([{ status: 201, body: { id: 1 } }]);
        const game = await createApiClient({ fetch }).createGame({ name: 'Snake' });
        expect(game).toEqual({ id: 1 });
        expect(calls[0].options.method).toBe('POST');
        expect(calls[0].options.headers['Content-Type']).toBe('application/json; charset=utf-8');
        expect(calls[0].options.body).toBe('{"name":"Snake"}');
    });

    it('answers null for 204 No Content', async () => {
        const { fetch } = fakeFetch([{ status: 204 }]);
        expect(await createApiClient({ fetch, getToken: () => 't' }).signOut()).toBeNull();
    });

    it('prefixes a base URL', async () => {
        const { fetch, calls } = fakeFetch([{ body: {} }]);
        await createApiClient({ fetch, baseUrl: 'http://x.test' }).getStatus();
        expect(calls[0].url).toBe('http://x.test/api/status');
    });

    it('sends the sharing token as Bearer without a session, and in X-Add-Score-Token with one', async () => {
        const first = fakeFetch([{ status: 201, body: {} }]);
        await createApiClient({ fetch: first.fetch }).submitScore(2, { score: 5 }, { addScoreToken: 'share' });
        expect(first.calls[0].url).toBe('/api/games/2/scores');
        expect(first.calls[0].options.headers.Authorization).toBe('Bearer share');
        expect(first.calls[0].options.headers['X-Add-Score-Token']).toBeUndefined();
        const second = fakeFetch([{ status: 201, body: {} }]);
        await createApiClient({ fetch: second.fetch, getToken: () => 'session' }).submitScore(2, { score: 5 }, { addScoreToken: 'share' });
        expect(second.calls[0].options.headers.Authorization).toBe('Bearer session');
        expect(second.calls[0].options.headers['X-Add-Score-Token']).toBe('share');
    });

    it('sends If-Match with the revision of a game update', async () => {
        const { fetch, calls } = fakeFetch([{ body: {} }]);
        await createApiClient({ fetch, getToken: () => 't' }).updateGame(2, { name: 'Snake 2' }, { revision: 4 });
        expect(calls[0].options.method).toBe('PUT');
        expect(calls[0].options.headers['If-Match']).toBe('"4"');
    });
});

describe('createApiClient errors', () => {
    it('throws an ApiError with status, code, and message from the error body', async () => {
        const { fetch } = fakeFetch([{ status: 404, body: { status: 'error', code: 'unknown-game', message: 'No such game', details: 'id 9' } }]);
        const error = await createApiClient({ fetch }).getGame(9).catch(caught => caught);
        expect(error).toBeInstanceOf(ApiError);
        expect(error).toMatchObject({ status: 404, code: 'unknown-game', message: 'No such game', details: 'id 9' });
    });

    it('throws an ApiError with a generic code when the error has no JSON body', async () => {
        const { fetch } = fakeFetch([{ status: 502 }]);
        const error = await createApiClient({ fetch }).getGame(9).catch(caught => caught);
        expect(error).toMatchObject({ status: 502, code: 'http-error', message: 'The server answered 502' });
    });

    it('throws a network ApiError when the connection fails', async () => {
        const fetch = async () => {
            throw new TypeError('Failed to fetch');
        };
        const error = await createApiClient({ fetch }).getGame(9).catch(caught => caught);
        expect(error).toMatchObject({ status: 0, code: 'network' });
    });

    it('reports an expired session once when a request with a session token gets 401', async () => {
        const seen = [];
        const { fetch } = fakeFetch([{ status: 401, body: { code: 'unauthorized', message: 'Expired' } }]);
        const client = createApiClient({ fetch, getToken: () => 't', onUnauthorized: error => seen.push(error.code) });
        await expect(client.getUser('me')).rejects.toMatchObject({ status: 401 });
        expect(seen).toEqual(['unauthorized']);
    });

    it('does not report an expired session for 401 without a session token', async () => {
        const seen = [];
        const { fetch } = fakeFetch([{ status: 401, body: { code: 'invalid-passcode', message: 'No' } }]);
        const client = createApiClient({ fetch, onUnauthorized: () => seen.push(1) });
        await expect(client.openSession('a@b.test', 'x')).rejects.toMatchObject({ code: 'invalid-passcode' });
        expect(seen).toEqual([]);
    });
});

describe('createApiClient sign-in routes', () => {
    it('completes a sign-in with the authorization code', async () => {
        const { fetch, calls } = fakeFetch([{ body: { email: 'a@b.test', 'one-time-passcode': 'k7' } }]);
        const answer = await createApiClient({ fetch }).completeSignIn('a b');
        expect(calls[0].url).toBe('/api/auth-token/callback?authorization-code=a+b');
        expect(answer).toEqual({ email: 'a@b.test', 'one-time-passcode': 'k7' });
    });

    it('opens a session with Basic credentials built from the email and the passcode', async () => {
        const { fetch, calls } = fakeFetch([{ body: { 'bearer-token': 'tok' } }]);
        await createApiClient({ fetch, getToken: () => 'old' }).openSession('hilde@example.com', 'k7Qp');
        expect(calls[0].url).toBe('/api/auth-token');
        expect(calls[0].options.method).toBe('POST');
        expect(calls[0].options.headers.Authorization).toBe(`Basic ${btoa('hilde@example.com:k7Qp')}`);
    });

    it('encodes non-ASCII credentials as UTF-8', async () => {
        const { fetch, calls } = fakeFetch([{ body: {} }]);
        await createApiClient({ fetch }).openSession('zoë@example.com', 'p');
        const bytes = Uint8Array.from(atob(calls[0].options.headers.Authorization.slice(6)), char => char.charCodeAt(0));
        expect(new TextDecoder().decode(bytes)).toBe('zoë@example.com:p');
    });
});

describe('createApiClient endpoints', () => {
    const cases = [
        ['getApi', [], 'GET', '/api'],
        ['getVersion', [], 'GET', '/api/version'],
        ['getChangelog', [], 'GET', '/api/changelog'],
        ['updateUser', ['me', { timezone: 'UTC' }], 'PUT', '/api/users/me'],
        ['listUserScores', ['me', { page: 'first' }], 'GET', '/api/users/me/scores?page=first'],
        ['deleteGame', [3], 'DELETE', '/api/games/3'],
        ['listAddScoreTokens', [3], 'GET', '/api/games/3/add-score-tokens'],
        ['createAddScoreToken', [3, {}], 'POST', '/api/games/3/add-score-tokens'],
        ['revokeAddScoreToken', [3, 8], 'DELETE', '/api/games/3/add-score-tokens/8'],
        ['revokeAddScoreTokens', [3], 'DELETE', '/api/games/3/add-score-tokens'],
        ['listScores', [3, { limit: 10 }], 'GET', '/api/games/3/scores?limit=10'],
        ['deleteScore', [3, 4], 'DELETE', '/api/games/3/scores/4'],
        ['restoreScore', [3, 4], 'POST', '/api/games/3/scores/4/restore'],
        ['getRecycleBin', [], 'GET', '/api/recycle-bin'],
        ['purgeBinGame', [3], 'DELETE', '/api/recycle-bin/games/3'],
        ['purgeBinScore', [4], 'DELETE', '/api/recycle-bin/scores/4'],
        ['emptyRecycleBin', [], 'DELETE', '/api/recycle-bin'],
        ['emptyRecycleBin', ['2026-11-24T10:20:01Z'], 'DELETE', '/api/recycle-bin?before=2026-11-24T10%3A20%3A01Z'],
        ['listNotifications', [], 'GET', '/api/notifications'],
        ['markNotificationRead', [5], 'POST', '/api/notifications/5/read'],
        ['discardNotification', [5], 'DELETE', '/api/notifications/5'],
        ['clearNotifications', [], 'POST', '/api/notifications/clear-all'],
        ['restoreBinEntries', [[{ type: 'game', id: 5 }]], 'POST', '/api/recycle-bin/restore'],
        ['purgeBinEntries', [[{ type: 'score', id: 12 }]], 'POST', '/api/recycle-bin/purge'],
        ['markNotificationsRead', [[88, 89]], 'POST', '/api/notifications/read'],
        ['discardNotifications', [[88, 89]], 'POST', '/api/notifications/discard'],
        ['listTokens', [{ page: 'first', 'page-size': 20 }], 'GET', '/api/tokens?page=first&page-size=20'],
        ['revokeToken', [91], 'DELETE', '/api/tokens/91'],
        ['listLogs', [], 'GET', '/api/logs'],
        ['listLogs', [{ level: 'warning', q: 'rank' }], 'GET', '/api/logs?level=warning&q=rank']
    ];
    it.each(cases)('%s calls %s %s', async (name, args, method, url) => {
        const { fetch, calls } = fakeFetch([{ body: {} }]);
        await createApiClient({ fetch, getToken: () => 't' })[name](...args);
        expect({ method: calls[0].options.method, url: calls[0].url }).toEqual({ method, url });
    });
});

describe('createApiClient batch routes', () => {
    it('sends the entries and identifiers in the body', async () => {
        const { fetch, calls } = fakeFetch([{ body: { games: 1, scores: 0, restored: [], failed: [] } }, { body: { discarded: [88], failed: [] } }]);
        const api = createApiClient({ fetch, getToken: () => 't' });
        await api.restoreBinEntries([{ type: 'game', id: 5 }]);
        await api.discardNotifications([88]);
        expect(JSON.parse(calls[0].options.body)).toEqual({ entries: [{ type: 'game', id: 5 }] });
        expect(JSON.parse(calls[1].options.body)).toEqual({ ids: [88] });
    });

    it('splits more than 200 items into several requests and merges their answers', async () => {
        const ids = Array.from({ length: 250 }, (_, index) => index + 1);
        const { fetch, calls } = fakeFetch([
            { body: { discarded: ids.slice(0, 200), failed: [] } },
            { body: { discarded: ids.slice(200, 249), failed: [{ id: 250, code: 'unknown-notification', message: 'No such notification' }] } }
        ]);
        const result = await createApiClient({ fetch, getToken: () => 't' }).discardNotifications(ids);
        expect(calls.map(call => JSON.parse(call.options.body).ids.length)).toEqual([200, 50]);
        expect(result.discarded).toHaveLength(249);
        expect(result.failed).toEqual([{ id: 250, code: 'unknown-notification', message: 'No such notification' }]);
    });

    it('adds up the counts of a split purge', async () => {
        const entries = Array.from({ length: 201 }, (_, index) => ({ type: 'score', id: index + 1 }));
        const { fetch } = fakeFetch([
            { body: { games: 0, scores: 200, purged: entries.slice(0, 200), failed: [] } },
            { body: { games: 0, scores: 1, purged: entries.slice(200), failed: [] } }
        ]);
        const result = await createApiClient({ fetch, getToken: () => 't' }).purgeBinEntries(entries);
        expect(result).toMatchObject({ games: 0, scores: 201, failed: [] });
        expect(result.purged).toHaveLength(201);
    });
});
