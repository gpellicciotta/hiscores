import { describe, expect, it } from 'vitest';
import { ApiError } from '/js/api.js';
import { createAdapters, queryOf } from '../../js/adapters.js';

/**
 * Create a recording stand-in for the API client: every method records its arguments and answers from `answers`.
 * @param {Record<string, unknown>} [answers] the answer of each method; a function answers by calling it
 * @returns {{api: Record<string, Function>, calls: Array<[string, ...unknown[]]>}} the client and its recorded calls
 */
function fakeApi(answers = {}) {
    const calls = [];
    const api = new Proxy({}, {
        get: (_target, name) => (...args) => {
            calls.push([name, ...args]);
            const answer = answers[name];
            return typeof answer === 'function' ? answer(...args) : Promise.resolve(answer ?? null);
        }
    });
    return { api, calls };
}

describe('queryOf', () => {
    it('turns the paging parameters of the design system into a query object', () => {
        const params = new URLSearchParams({ page: 'next', 'page-size': '20', 'page-bookmark': 'abc' });
        expect(queryOf(params)).toEqual({ page: 'next', 'page-size': '20', 'page-bookmark': 'abc' });
    });

    it('answers an empty query without parameters', () => {
        expect(queryOf(null)).toEqual({});
        expect(queryOf(undefined)).toEqual({});
    });
});

describe('status adapter', () => {
    it('reads GET /api/status', async () => {
        const { api, calls } = fakeApi({ getStatus: { status: 'running' } });
        expect(await createAdapters(api).status.fetchStatus()).toEqual({ status: 'running' });
        expect(calls).toEqual([['getStatus']]);
    });
});

describe('users adapter', () => {
    it('lists one page with the paging parameters of the table', async () => {
        const { api, calls } = fakeApi({ listUsers: { elements: [] } });
        await createAdapters(api).users.fetchUsers({ params: new URLSearchParams({ page: 'first', 'page-size': '50' }) });
        expect(calls).toEqual([['listUsers', { page: 'first', 'page-size': '50' }]]);
    });

    it('loads one user', async () => {
        const { api, calls } = fakeApi({ getUser: { id: 3 } });
        expect(await createAdapters(api).users.fetchUser('3')).toEqual({ id: 3 });
        expect(calls).toEqual([['getUser', '3']]);
    });

    it('sends only the name, and the email when it changed, since realms are not editable', async () => {
        const { api, calls } = fakeApi();
        const { users } = createAdapters(api);
        await users.updateUser('3', { name: 'Hilde J.', realms: ['owner'] });
        await users.updateUser('3', { name: 'Hilde J.', email: 'new@example.com' });
        expect(calls).toEqual([
            ['updateUser', '3', { name: 'Hilde J.' }],
            ['updateUser', '3', { name: 'Hilde J.', email: 'new@example.com' }]
        ]);
    });

    it('marks, restores, and deletes through the bodies of the REST API', async () => {
        const { api, calls } = fakeApi();
        const { users } = createAdapters(api);
        await users.markUserForDeletion('3');
        await users.restoreUser('3');
        await users.deleteUser('3');
        expect(calls).toEqual([
            ['updateUser', '3', { delete: true }],
            ['updateUser', '3', { 'undo-delete': true }],
            ['deleteUser', '3']
        ]);
    });
});

describe('tokens adapter', () => {
    const session = { id: 91, type: 'session', 'user-name': 'Hilde Jansen', 'user-email': 'hilde@example.com', 'game-id': null, 'game-name': null };
    const addScore = { id: 245, type: 'add-score', 'user-name': null, 'user-email': null, 'game-id': 2, 'game-name': 'Snake' };

    it('lists one page and names an add-score token after its game, so the User column is never empty', async () => {
        const { api, calls } = fakeApi({ listTokens: { elements: [session, addScore], 'end-bookmark': 'b' } });
        const page = await createAdapters(api).tokens.fetchTokens({ params: new URLSearchParams({ page: 'first', 'page-size': '20' }) });
        expect(calls).toEqual([['listTokens', { page: 'first', 'page-size': '20' }]]);
        expect(page['end-bookmark']).toBe('b');
        expect(page.elements[0]).toEqual(session);
        expect(page.elements[1]).toMatchObject({ id: 245, 'user-name': 'Snake (game 2)' });
    });

    it('accepts an unpaged array too', async () => {
        const { api } = fakeApi({ listTokens: [addScore] });
        const list = await createAdapters(api).tokens.fetchTokens({});
        expect(list[0]['user-name']).toBe('Snake (game 2)');
    });

    it('revokes one token by id', async () => {
        const { api, calls } = fakeApi();
        await createAdapters(api).tokens.revokeToken('245');
        expect(calls).toEqual([['revokeToken', '245']]);
    });
});

describe('logs adapter', () => {
    it('fetches the whole buffer and gives each entry the time the design system reads', async () => {
        const entry = { id: 7, 'creation-time': '2026-11-24T10:15:01Z', severity: 'warning', logger: 'hiscores.scores', message: 'Ignored' };
        const { api, calls } = fakeApi({ listLogs: [entry] });
        const entries = await createAdapters(api).logs.fetchLogs();
        expect(calls).toEqual([['listLogs']]);
        expect(entries).toEqual([{ ...entry, time: '2026-11-24T10:15:01Z' }]);
    });
});

describe('changelog adapter', () => {
    it('returns the releases', async () => {
        const releases = [{ version: '0.1.0-pre', status: 'in-development', date: null, entries: [] }];
        const { api } = fakeApi({ getChangelog: { releases } });
        expect(await createAdapters(api).changelog.fetchReleases()).toEqual(releases);
    });

    it('answers no releases when the server has no CHANGELOG.md', async () => {
        const { api } = fakeApi({ getChangelog: () => Promise.reject(new ApiError(404, 'no-changelog', 'No CHANGELOG.md')) });
        expect(await createAdapters(api).changelog.fetchReleases()).toEqual([]);
    });

    it('passes other failures on', async () => {
        const { api } = fakeApi({ getChangelog: () => Promise.reject(new ApiError(500, 'internal-error', 'Broken')) });
        await expect(createAdapters(api).changelog.fetchReleases()).rejects.toMatchObject({ status: 500 });
    });
});

describe('games adapter', () => {
    it('lists one page with the paging parameters of the table', async () => {
        const { api, calls } = fakeApi({ listGames: { elements: [] } });
        await createAdapters(api).games.fetchGames({ params: new URLSearchParams({ page: 'first', 'page-size': '20' }) });
        expect(calls).toEqual([['listGames', { page: 'first', 'page-size': '20' }]]);
    });

    it('lists the add-score tokens of a game, whether the server pages them or not', async () => {
        const { api } = fakeApi({ listAddScoreTokens: { elements: [{ id: 245 }] } });
        expect(await createAdapters(api).games.fetchAddScoreTokens('2')).toEqual([{ id: 245 }]);
        const plain = fakeApi({ listAddScoreTokens: [{ id: 1 }] });
        expect(await createAdapters(plain.api).games.fetchAddScoreTokens('2')).toEqual([{ id: 1 }]);
    });

    it('deletes a game for good', async () => {
        const { api, calls } = fakeApi();
        await createAdapters(api).games.deleteGame('2');
        expect(calls).toEqual([['deleteGame', '2']]);
    });
});
