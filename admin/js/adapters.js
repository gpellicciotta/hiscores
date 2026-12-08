/* The data adapters of the Admin Console: they turn the Hiscores REST API into what the screens of the design system read. */

/**
 * Turn the paging parameters a table builds into the query object of the API client.
 * @param {URLSearchParams | null | undefined} params the parameters, such as `page`, `page-size`, and `page-bookmark`
 * @returns {Record<string, string>} the query
 */
export function queryOf(params) {
    return params ? Object.fromEntries(params) : {};
}

/**
 * Give an add-score token the name of its game where a session token has its user, so the table never shows an empty owner.
 * @param {Record<string, unknown>} token the token of `GET /api/tokens`
 * @returns {Record<string, unknown>} the token, with `user-name` set for an add-score token
 */
function named(token) {
    if (token?.type !== 'add-score' || token['user-name']) {
        return token;
    }
    return { ...token, 'user-name': `${token['game-name'] ?? 'Unknown game'} (game ${token['game-id']})` };
}

/**
 * Apply `named` to a page, or to an unpaged array of tokens.
 * @param {unknown} answer the answer of `GET /api/tokens`
 * @returns {unknown} the answer with named tokens
 */
function nameTokens(answer) {
    if (Array.isArray(answer)) {
        return answer.map(named);
    }
    return answer && Array.isArray(answer.elements) ? { ...answer, elements: answer.elements.map(named) } : answer;
}

/**
 * Unwrap a list answer, which is a page envelope when the request asked for a page.
 * @param {unknown} answer the answer of a list route
 * @returns {unknown[]} the elements
 */
function elementsOf(answer) {
    if (Array.isArray(answer)) {
        return answer;
    }
    return Array.isArray(answer?.elements) ? answer.elements : [];
}

/**
 * Build the adapters of every screen on one API client.
 * @param {Record<string, Function>} api the client of `/js/api.js`, signed in as an administrator
 * @returns {Record<'status' | 'users' | 'tokens' | 'logs' | 'changelog' | 'games', Record<string, Function>>} the adapters, by screen
 */
export function createAdapters(api) {
    return {
        status: {
            fetchStatus: () => api.getStatus()
        },
        users: {
            fetchUsers: ({ params } = {}) => api.listUsers(queryOf(params)),
            fetchUser: id => api.getUser(id),
            // Realms are not editable in Hiscores, so only the profile fields travel.
            updateUser: (id, { name, email }) => api.updateUser(id, email === undefined ? { name } : { name, email }),
            markUserForDeletion: id => api.updateUser(id, { delete: true }),
            restoreUser: id => api.updateUser(id, { 'undo-delete': true }),
            deleteUser: id => api.deleteUser(id)
        },
        tokens: {
            fetchTokens: async ({ params } = {}) => nameTokens(await api.listTokens(queryOf(params))),
            revokeToken: id => api.revokeToken(id)
        },
        logs: {
            // The whole buffer, at most 1000 entries: the screen filters by text and level in the browser.
            fetchLogs: async () => (await api.listLogs()).map(entry => ({ ...entry, time: entry['creation-time'] }))
        },
        changelog: {
            fetchReleases: async () => {
                try {
                    return (await api.getChangelog()).releases;
                }
                catch (error) {
                    if (error?.status === 404) {
                        return [];
                    }
                    throw error;
                }
            }
        },
        games: {
            fetchGames: ({ params } = {}) => api.listGames(queryOf(params)),
            fetchAddScoreTokens: async id => elementsOf(await api.listAddScoreTokens(id)),
            deleteGame: id => api.deleteGame(id)
        }
    };
}
