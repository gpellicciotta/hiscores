/* Client of the Hiscores REST API: one method per route of docs/specs/rest-api-spec.md, relative to the page's own origin. */

/** Name and version this client reports in `Client-Version`; keep the version equal to the one in package.json. */
export const CLIENT_NAME = 'hiscores.webapp';
export const CLIENT_VERSION = '0.2.1';

/** The most items one request of a batch route takes; the client splits longer lists. */
const BATCH_LIMIT = 200;

/** A failed API call: an error answer of the server, or `status` 0 and code `network` when it cannot be reached. */
export class ApiError extends Error {
    /**
     * Create the error.
     * @param {number} status the HTTP status, or 0 without an answer
     * @param {string} code the stable error code of the server, `http-error` without one, or `network`
     * @param {string} message the message for people
     * @param {string | null} [details] the optional details of the server
     */
    constructor(status, code, message, details = null) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
        this.code = code;
        this.details = details;
    }
}

/**
 * Encode `user:password` for a Basic header, UTF-8 safe.
 * @param {string} user the user
 * @param {string} password the password
 * @returns {string} the header value
 */
function basic(user, password) {
    const bytes = new TextEncoder().encode(`${user}:${password}`);
    return `Basic ${btoa(String.fromCharCode(...bytes))}`;
}

/**
 * Build a query string from the parameters that have a value.
 * @param {Record<string, string | number | boolean | undefined | null> | undefined} query the parameters
 * @returns {string} the string with its leading `?`, or an empty string
 */
function queryString(query) {
    const params = new URLSearchParams();
    for (const [key, value] of Object.entries(query ?? {})) {
        if (value !== undefined && value !== null && value !== '') {
            params.set(key, String(value));
        }
    }
    const text = params.toString();
    return text ? `?${text}` : '';
}

/**
 * Create the API client.
 * @param {object} [options] the options
 * @param {typeof fetch} [options.fetch] the fetch function, replaceable in tests
 * @param {string} [options.baseUrl] the origin of the API without a trailing slash, empty for the page's own
 * @param {string} [options.clientName] the name sent in `Client-Version`, such as `hiscores.admin` for the Admin Console
 * @param {string} [options.clientVersion] the version sent in `Client-Version`
 * @param {() => string | null} [options.getToken] returns the session token, or null when signed out
 * @param {(error: ApiError) => void} [options.onUnauthorized] called when a request that carried a session token gets `401`
 * @returns {Record<string, Function>} the client, one method per route
 */
export function createApiClient({ fetch: fetchImpl, baseUrl = '', clientName = CLIENT_NAME, clientVersion = CLIENT_VERSION, getToken = () => null, onUnauthorized = () => {} } = {}) {
    const doFetch = fetchImpl ?? globalThis.fetch.bind(globalThis);

    /**
     * Send one request and return its JSON answer.
     * @param {string} method the HTTP method
     * @param {string} path the path below the base URL
     * @param {object} [options] the options
     * @param {Record<string, unknown>} [options.query] the query parameters
     * @param {unknown} [options.body] the JSON body
     * @param {Record<string, string>} [options.headers] extra headers; an `Authorization` here replaces the session token
     * @returns {Promise<unknown>} the parsed JSON, or null for `204 No Content`
     * @throws {ApiError} when the server answers an error or cannot be reached
     */
    async function request(method, path, { query, body, headers = {} } = {}) {
        const sessionToken = getToken();
        const sent = {
            Accept: 'application/json',
            'Client-Version': `${clientName}/${clientVersion}`,
            ...(sessionToken ? { Authorization: `Bearer ${sessionToken}` } : {}),
            ...headers
        };
        const init = { method, headers: sent };
        if (body !== undefined) {
            sent['Content-Type'] = 'application/json; charset=utf-8';
            init.body = JSON.stringify(body);
        }
        let response;
        try {
            response = await doFetch(`${baseUrl}/api${path}${queryString(query)}`, init);
        }
        catch (cause) {
            throw new ApiError(0, 'network', cause?.message ?? 'The server cannot be reached');
        }
        if (response.status === 204) {
            return null;
        }
        const answer = await response.json().catch(() => undefined);
        if (!response.ok) {
            const error = new ApiError(response.status, answer?.code ?? 'http-error', answer?.message ?? `The server answered ${response.status}`, answer?.details ?? null);
            if (response.status === 401 && sent.Authorization === `Bearer ${sessionToken}` && sessionToken) {
                onUnauthorized(error);
            }
            throw error;
        }
        return answer;
    }

    /**
     * Send a batch route once per `BATCH_LIMIT` items, in order, and merge the answers.
     * @param {string} path the route
     * @param {'entries' | 'ids'} field the body field that holds the items
     * @param {unknown[]} items the items
     * @returns {Promise<Record<string, unknown>>} the answers, with counts added up and lists joined
     */
    async function batch(path, field, items) {
        const merged = {};
        for (let start = 0; start < items.length; start += BATCH_LIMIT) {
            const answer = await request('POST', path, { body: { [field]: items.slice(start, start + BATCH_LIMIT) } });
            for (const [key, value] of Object.entries(answer ?? {})) {
                merged[key] = Array.isArray(value) ? [...(merged[key] ?? []), ...value] : (merged[key] ?? 0) + value;
            }
        }
        return merged;
    }

    const get = (path, query) => request('GET', path, { query });
    const post = (path, body) => request('POST', path, { body });
    const put = (path, body, headers) => request('PUT', path, { body, headers });
    const del = path => request('DELETE', path);
    const game = id => `/games/${encodeURIComponent(id)}`;

    return {
        request,
        // Operations and diagnostics
        getApi: () => get(''),
        getVersion: () => get('/version'),
        getStatus: () => get('/status'),
        getChangelog: () => get('/changelog'),
        /** List the in-memory log entries, newest first; the Admin Console reads the whole buffer. */
        listLogs: query => get('/logs', query),
        // Tokens of all users and games (Admin)
        listTokens: query => get('/tokens', query),
        revokeToken: id => del(`/tokens/${encodeURIComponent(id)}`),
        // Authentication and sessions
        completeSignIn: code => get('/auth-token/callback', { 'authorization-code': code }),
        openSession: (email, passcode) => request('POST', '/auth-token', { headers: { Authorization: basic(email, passcode) } }),
        signOut: () => del('/auth-token'),
        // Users
        listUsers: query => get('/users', query),
        getUser: (id = 'me') => get(`/users/${encodeURIComponent(id)}`),
        updateUser: (id, body) => put(`/users/${encodeURIComponent(id)}`, body),
        deleteUser: id => del(`/users/${encodeURIComponent(id)}`),
        listUserScores: (id, query) => get(`/users/${encodeURIComponent(id)}/scores`, query),
        // Games
        listGames: query => get('/games', query),
        checkGameName: name => get('/games/name-availability', { name }),
        createGame: body => post('/games', body),
        getGame: id => get(game(id)),
        /** Update a game; `revision` becomes `If-Match`, so a stale edit fails with `412 stale-revision`. */
        updateGame: (id, body, { revision } = {}) => put(game(id), body, revision === undefined ? {} : { 'If-Match': `"${revision}"` }),
        deleteGame: id => del(game(id)),
        // Add-score tokens
        listAddScoreTokens: id => get(`${game(id)}/add-score-tokens`),
        createAddScoreToken: (id, body) => post(`${game(id)}/add-score-tokens`, body),
        getAddScoreToken: (id, tokenId) => get(`${game(id)}/add-score-tokens/${encodeURIComponent(tokenId)}`),
        revokeAddScoreToken: (id, tokenId) => del(`${game(id)}/add-score-tokens/${encodeURIComponent(tokenId)}`),
        revokeAddScoreTokens: id => del(`${game(id)}/add-score-tokens`),
        // Scores
        listScores: (id, query) => get(`${game(id)}/scores`, query),
        /** Submit a score; a sharing token is the credential without a session, and `X-Add-Score-Token` beside one. */
        submitScore: (id, body, { addScoreToken } = {}) => {
            const headers = {};
            if (addScoreToken) {
                headers[getToken() ? 'X-Add-Score-Token' : 'Authorization'] = getToken() ? addScoreToken : `Bearer ${addScoreToken}`;
            }
            return request('POST', `${game(id)}/scores`, { body, headers });
        },
        getScore: (id, scoreId) => get(`${game(id)}/scores/${encodeURIComponent(scoreId)}`),
        deleteScore: (id, scoreId) => del(`${game(id)}/scores/${encodeURIComponent(scoreId)}`),
        restoreScore: (id, scoreId) => post(`${game(id)}/scores/${encodeURIComponent(scoreId)}/restore`),
        // Recycle bin
        getRecycleBin: () => get('/recycle-bin'),
        purgeBinGame: id => del(`/recycle-bin/games/${encodeURIComponent(id)}`),
        purgeBinScore: id => del(`/recycle-bin/scores/${encodeURIComponent(id)}`),
        /** Empty the bin; `before` limits it to the entries deleted before that UTC timestamp, which defaults to now. */
        emptyRecycleBin: before => request('DELETE', '/recycle-bin', { query: { before } }),
        /** Restore `{type, id}` entries; each fails on its own in `failed`. */
        restoreBinEntries: entries => batch('/recycle-bin/restore', 'entries', entries),
        /** Delete `{type, id}` entries for good; each fails on its own in `failed`. */
        purgeBinEntries: entries => batch('/recycle-bin/purge', 'entries', entries),
        // Notifications
        listNotifications: () => get('/notifications'),
        markNotificationRead: id => post(`/notifications/${encodeURIComponent(id)}/read`),
        markNotificationsRead: ids => batch('/notifications/read', 'ids', ids),
        discardNotifications: ids => batch('/notifications/discard', 'ids', ids),
        discardNotification: id => del(`/notifications/${encodeURIComponent(id)}`),
        clearNotifications: () => post('/notifications/clear-all')
    };
}
