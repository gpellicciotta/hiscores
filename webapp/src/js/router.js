/* Hash router: maps `#/path?query` to a route with `{{placeholder}}` segments. */

/**
 * Split a location hash into its path and query.
 * @param {string} hash the location hash, such as `#/games/2?token=abc`
 * @returns {{path: string, query: URLSearchParams}} the path without a trailing slash, `/` when empty, and the query
 */
export function parseHash(hash) {
    const text = hash.startsWith('#') ? hash.slice(1) : hash;
    const mark = text.indexOf('?');
    const rawPath = mark < 0 ? text : text.slice(0, mark);
    const path = rawPath.length > 1 && rawPath.endsWith('/') ? rawPath.slice(0, -1) : rawPath;
    return { path: path || '/', query: new URLSearchParams(mark < 0 ? '' : text.slice(mark + 1)) };
}

/**
 * Turn a pattern with `{{placeholder}}` segments into a matcher.
 * @param {string} pattern the pattern, such as `/games/{{game-id}}`
 * @returns {{regex: RegExp, names: string[]}} the matcher
 */
function compile(pattern) {
    const names = [];
    const source = pattern.split('/').map(segment => {
        const placeholder = /^\{\{([a-z0-9-]+)\}\}$/u.exec(segment);
        if (placeholder) {
            names.push(placeholder[1]);
            return '([^/]+)';
        }
        return segment.replaceAll(/[.*+?^${}()|[\]\\]/gu, String.raw`\$&`);
    }).join('/');
    return { regex: new RegExp(`^${source}$`, 'u'), names };
}

/**
 * Find the first route that matches a path.
 * @param {Array<{pattern: string}>} routes the routes in matching order
 * @param {string} path the path
 * @returns {{route: object, params: Record<string, string>} | null} the route with its decoded placeholder values, or null
 */
export function matchRoute(routes, path) {
    for (const route of routes) {
        const { regex, names } = compile(route.pattern);
        const found = regex.exec(path);
        if (found) {
            try {
                return { route, params: Object.fromEntries(names.map((name, index) => [name, decodeURIComponent(found[index + 1])])) };
            }
            catch {
                return null;
            }
        }
    }
    return null;
}
