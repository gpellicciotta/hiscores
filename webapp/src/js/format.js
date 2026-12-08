/* Pure helpers of the views: number and date text, score and name checks, and the wording of submit results and failures. */

const MAX_SCORE = 9007199254740991;
const MAX_NAME_LENGTH = 250;
const WHOLE_NUMBER = /^[+-]?\d+$/u;
const LOCAL_TIME = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2})?$/u;

/**
 * Format a score with thousands separators.
 * @param {number} score the score
 * @returns {string} for example `4,310`
 */
export function formatScore(score) {
    return new Intl.NumberFormat('en-US').format(score);
}

/**
 * Format the day of a timestamp.
 * @param {string | null | undefined} iso the UTC timestamp
 * @param {string} [timeZone] the time zone to show the day in, the browser's own by default
 * @returns {string} for example `Nov 24, 2026`, or an empty text without a valid time
 */
export function formatDate(iso, timeZone) {
    const time = iso ? new Date(iso) : null;
    if (!time || Number.isNaN(time.getTime())) {
        return '';
    }
    return new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', ...(timeZone ? { timeZone } : {}) }).format(time);
}

/**
 * Read the text of a score field.
 * @param {string} text the text
 * @returns {{value: number} | {error: string}} the whole number, or the message for the field
 */
export function parseScore(text) {
    const trimmed = text.trim();
    if (!trimmed) {
        return { error: 'Enter the score.' };
    }
    if (!WHOLE_NUMBER.test(trimmed)) {
        return { error: 'Enter a whole number.' };
    }
    const value = Number(trimmed);
    if (!Number.isSafeInteger(value)) {
        return { error: `Enter a whole number between -${formatScore(MAX_SCORE)} and ${formatScore(MAX_SCORE)}.` };
    }
    return { value };
}

/**
 * Check the player name.
 * @param {string} text the text
 * @param {boolean} required whether a blank name is an error, as it is without a signed-in user
 * @returns {string} the message for the field, or an empty text when the name is acceptable
 */
export function validatePlayerName(text, required) {
    const name = text.trim();
    if (!name) {
        return required ? 'Enter your player name.' : '';
    }
    return name.length > MAX_NAME_LENGTH ? `Use at most ${MAX_NAME_LENGTH} characters.` : '';
}

/**
 * Turn the value of a `datetime-local` field, which is in the browser's time zone, into a UTC timestamp.
 * @param {string} value the field value, such as `2026-11-24T10:15`
 * @returns {string | null} the timestamp, or null when the value is blank or malformed
 */
export function localTimeToIso(value) {
    if (!LOCAL_TIME.test(value)) {
        return null;
    }
    const time = new Date(value);
    return Number.isNaN(time.getTime()) ? null : time.toISOString();
}

/**
 * Describe the answer to a score submission.
 * @param {object} result the `201` score, or the `202` body with `status` `ignored`
 * @param {number} [submitted] the score that was sent, which an ignored answer does not repeat
 * @returns {{kept: boolean, text: string}} whether the score was kept, and the sentence to show
 */
export function describeSubmitResult(result, submitted) {
    if (result.status === 'ignored') {
        return { kept: false, text: `Not placed. ${result['score-count']} scores rank above ${formatScore(submitted)}, so it was not saved.` };
    }
    return { kept: true, text: `Your score of ${formatScore(result.score)} placed #${result.rank} on the ${result['game-name']} leaderboard.` };
}

/**
 * Describe a failed score submission.
 * @param {{status: number}} error the API error
 * @param {{viaToken: boolean}} how whether the submission used a sharing link
 * @returns {{blocked: boolean, message: string}} the message, and whether the form is useless until the cause is fixed elsewhere
 */
export function describeSubmitError(error, { viaToken }) {
    if (error.status === 401 || (error.status === 403 && viaToken)) {
        return { blocked: true, message: 'This sharing link is not valid any more. Ask the game owner for a new one.' };
    }
    if (error.status === 403) {
        return { blocked: true, message: 'Only the owner of this game and administrators can add scores here. Open a sharing link to submit one.' };
    }
    if (error.status === 404) {
        return { blocked: true, message: 'This game does not exist. It may have been moved to the recycle bin by its owner.' };
    }
    if (error.status === 0) {
        return { blocked: false, message: 'The server cannot be reached. Check your connection and try again.' };
    }
    return { blocked: false, message: 'The score could not be submitted. Check the fields and try again.' };
}

/**
 * Tell whether a user may manage a game, which includes adding scores without a sharing link.
 * @param {{id: number, realms?: string[]} | null} user the signed-in user, or null
 * @param {{'owner-id': number}} game the game
 * @returns {boolean} true for the owner and for administrators
 */
export function canManageGame(user, game) {
    return Boolean(user) && (user.id === game['owner-id'] || Boolean(user.realms?.includes('admin')));
}

/**
 * Group scores that the server sends game by game.
 * @param {Array<{'game-id': number, 'game-name': string}>} scores the scores, with those of a game next to each other
 * @returns {Array<{gameId: number, gameName: string, scores: object[]}>} the groups in the order of the scores
 */
export function groupByGame(scores) {
    const groups = [];
    for (const score of scores) {
        const last = groups.at(-1);
        if (last && last.gameId === score['game-id']) {
            last.scores.push(score);
        }
        else {
            groups.push({ gameId: score['game-id'], gameName: score['game-name'], scores: [score] });
        }
    }
    return groups;
}
