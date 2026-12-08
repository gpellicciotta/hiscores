/* Client of the Hiscores REST API: one function per endpoint, all relative to the page's own origin. */

/**
 * Fetch the server status (`GET /api/status`).
 * @param {typeof fetch} fetchImpl the fetch function, replaceable in tests
 * @returns {Promise<{status: string, version: string, 'uptime-seconds': number, database: {status: string}}>} the status payload
 * @throws {Error} when the server answers with an error status
 */
export async function fetchStatus(fetchImpl = fetch) {
    const response = await fetchImpl('/api/status', { headers: { Accept: 'application/json' } });
    if (!response.ok) {
        throw new Error(`The server answered ${response.status}`);
    }
    return response.json();
}

/**
 * Describe a status payload for people.
 * @param {{status: string, version: string, database: {status: string}}} status the payload of `fetchStatus`
 * @returns {string} for example `Server v0.1.0 is ok; database up.`
 */
export function describeStatus(status) {
    return `Server v${status.version} is ${status.status}; database ${status.database.status}.`;
}
