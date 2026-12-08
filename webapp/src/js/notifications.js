/* Pure helpers of the notifications: the unread count for the bell of the shell, the time wording, and the target of a notification. */

const UNITS = [
    ['year', 365 * 86_400],
    ['month', 30 * 86_400],
    ['week', 7 * 86_400],
    ['day', 86_400],
    ['hour', 3600],
    ['minute', 60]
];

/**
 * Count the unread notifications.
 * @param {{'read-time'?: string | null}[] | null | undefined} notifications the notifications
 * @returns {number} how many have no read time
 */
export function countUnread(notifications) {
    return Array.isArray(notifications) ? notifications.filter(note => note['read-time'] == null).length : 0;
}

/**
 * Ask the server for the unread count, for the badge of the bell.
 * @param {{listNotifications: () => Promise<object[]>}} api the API client
 * @returns {Promise<number>} the number of unread notifications
 * @throws {{status: number}} the API error when the list cannot be loaded
 */
export async function fetchUnreadCount(api) {
    return countUnread(await api.listNotifications());
}

/**
 * Parse a timestamp.
 * @param {string | null | undefined} iso the UTC timestamp
 * @returns {Date | null} the time, or null when it is missing or malformed
 */
function parse(iso) {
    const time = iso ? new Date(iso) : null;
    return time && !Number.isNaN(time.getTime()) ? time : null;
}

/**
 * Word how long ago a notification was created.
 * @param {string | null | undefined} iso the UTC timestamp
 * @param {number} [now] the current time in milliseconds, the clock by default
 * @returns {string} for example `10 minutes ago` or `yesterday`; `just now` below a minute and for a time ahead of the clock; empty without a valid time
 */
export function formatRelativeTime(iso, now = Date.now()) {
    const time = parse(iso);
    if (!time) {
        return '';
    }
    const elapsed = Math.floor((now - time.getTime()) / 1000);
    const unit = UNITS.find(([, seconds]) => elapsed >= seconds);
    if (!unit) {
        return 'just now';
    }
    return new Intl.RelativeTimeFormat('en-US', { numeric: 'auto' }).format(-Math.floor(elapsed / unit[1]), unit[0]);
}

/**
 * Format the day and the time of a notification, for the tooltip of its time.
 * @param {string | null | undefined} iso the UTC timestamp
 * @param {string} [timeZone] the time zone to show it in, the browser's own by default
 * @returns {string} for example `Nov 24, 2026, 10:15 AM`, or an empty text without a valid time
 */
export function formatFullTime(iso, timeZone) {
    const time = parse(iso);
    return time ? new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', timeStyle: 'short', ...(timeZone ? { timeZone } : {}) }).format(time) : '';
}

/**
 * Turn the `action-url` of a notification into the hash of an app route.
 * @param {string | null | undefined} url the `action-url`, such as `/#/games/2`
 * @returns {string | null} the hash, such as `#/games/2`; null without a target and for a target outside the app
 */
export function actionHash(url) {
    if (typeof url !== 'string') {
        return null;
    }
    const hash = url.startsWith('/#/') ? url.slice(1) : url;
    return hash.startsWith('#/') ? hash : null;
}

/**
 * Word the result of clearing the inbox.
 * @param {number} count how many notifications were discarded
 * @returns {string} for example `4 notifications discarded.`
 */
export function clearedText(count) {
    return `${count} ${count === 1 ? 'notification' : 'notifications'} discarded.`;
}
