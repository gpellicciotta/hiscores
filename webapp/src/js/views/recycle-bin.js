/* Recycle bin (`#/bin`): the deleted games and scores of the user, restored or deleted for good one by one, or all at once from the Danger zone. */

import { button, emptyState, h, inlineConfirm } from '../../vendor/design/js/dom-builders.js';
import { ask, loadFailure, loading, show, signInNotice, viewHeader } from './common.js';

const RETENTION_DAYS = 30;
const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';
const FILTERS = [['all', 'All'], ['game', 'Games'], ['score', 'Scores']];
/** Codes of an error that mean the entry has left the bin, such as when it was purged or restored in another window. */
const GONE_CODES = new Set(['unknown-game', 'unknown-score', 'not-deleted']);

/**
 * Format the day of a timestamp.
 * @param {string} iso the UTC timestamp
 * @param {string} [timeZone] the time zone to show it in, the browser's own by default
 * @returns {string} for example `Nov 24`
 */
function formatDay(iso, timeZone) {
    return new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', ...(timeZone ? { timeZone } : {}) }).format(new Date(iso));
}

/**
 * Describe when an entry was deleted and when the server removes it for good.
 * @param {{'deletion-time': string, 'purge-time': string}} entry the entry
 * @param {string} [timeZone] the time zone to show the days in, the browser's own by default
 * @returns {string} for example `Deleted Nov 24 · Purged on Dec 24`
 */
export function describeEntry(entry, timeZone) {
    return `Deleted ${formatDay(entry['deletion-time'], timeZone)} · Purged on ${formatDay(entry['purge-time'], timeZone)}`;
}

/**
 * Count the entries for the line below the title.
 * @param {object[]} entries the entries
 * @returns {string} for example `3 entries · deleted games and scores stay here for 30 days`
 */
export function summarize(entries) {
    return `${entries.length} ${entries.length === 1 ? 'entry' : 'entries'} · deleted games and scores stay here for ${RETENTION_DAYS} days`;
}

/**
 * Count the games and the scores of a list of entries.
 * @param {{type: string}[]} entries the entries
 * @returns {{games: number, scores: number}} the counts
 */
export function tally(entries) {
    const games = entries.filter(entry => entry.type === 'game').length;
    return { games, scores: entries.length - games };
}

/**
 * Word the counts of games and scores.
 * @param {{games: number, scores: number}} counts the counts
 * @returns {string} for example `1 game and 2 scores`, or `nothing` for two zeros
 */
export function purgedText({ games, scores }) {
    const parts = [];
    if (games > 0) {
        parts.push(`${games} ${games === 1 ? 'game' : 'games'}`);
    }
    if (scores > 0) {
        parts.push(`${scores} ${scores === 1 ? 'score' : 'scores'}`);
    }
    return parts.length > 0 ? parts.join(' and ') : 'nothing';
}

/**
 * Keep the entries of one type.
 * @param {{type: string}[]} entries the entries
 * @param {'all' | 'game' | 'score'} filter the type to keep
 * @returns {object[]} the entries to show
 */
export function filterEntries(entries, filter) {
    return filter === 'all' ? entries : entries.filter(entry => entry.type === filter);
}

/**
 * Explain why a restore failed.
 * @param {{description: string}} entry the entry
 * @param {{status: number, code: string}} error the API error
 * @returns {string} the text of the toast
 */
export function restoreFailure(entry, error) {
    if (error.status === 0) {
        return OFFLINE_TEXT;
    }
    const reasons = {
        'does-not-place': 'it no longer places on the leaderboard of its game.',
        'game-deleted': 'its game is in the recycle bin. Restore the game first.',
        'duplicate-game-name': 'another game has its name now. Rename that game first.'
    };
    const reason = reasons[error.code];
    return reason ? `${entry.description} could not be restored: ${reason}` : `${entry.description} could not be restored. Try again.`;
}

/**
 * Build the `before` of the request that empties the bin, so only the entries the user saw are deleted.
 * @param {{'deletion-time': string}[]} entries the entries on screen
 * @returns {string} a UTC timestamp one second after the latest deletion
 */
export function emptyBefore(entries) {
    const latest = Math.max(...entries.map(entry => Date.parse(entry['deletion-time'])));
    return new Date(latest + 1000).toISOString().replace(/\.\d+Z$/, 'Z');
}

/**
 * Build the type filter.
 * @param {(filter: string) => void} onChange called with `all`, `game`, or `score`
 * @returns {HTMLElement} the segmented control
 */
function filterControl(onChange) {
    return h('fieldset', { class: 'segmented', 'data-bin-filter': '' },
        h('legend', { class: 'segmented__legend' }, 'Show'),
        h('div', { class: 'segmented__options' }, FILTERS.map(([value, label]) =>
            h('label', { class: 'segmented__option' },
                h('input', { type: 'radio', name: 'show', value, checked: value === 'all', onchange: () => onChange(value) }),
                label))));
}

/**
 * Show the recycle bin.
 * @param {object} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showRecycleBin(context) {
    if (!context.app.user()) {
        context.root.replaceChildren(signInNotice(context, 'Sign in to see your recycle bin', 'Sign in to restore or delete the games and scores you deleted.'));
        return undefined;
    }
    return showBin(context);
}

/**
 * Show the recycle bin of a signed-in user.
 * @param {{root: HTMLElement, api: Record<string, Function>, win: Window, toaster: {show: Function}}} context the view context
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
function showBin({ root, api, win, toaster }) {
    const doc = root.ownerDocument;
    let live = true;
    let confirmation = null;
    let entries = [];
    let filter = 'all';
    const busy = new Set();
    const key = entry => `${entry.type}-${entry.id}`;

    /** Load the bin and show it. */
    async function load() {
        root.replaceChildren(viewHeader('Recycle bin'), loading('Loading the recycle bin…'));
        try {
            const loaded = await api.getRecycleBin();
            if (live) {
                entries = loaded;
                render();
            }
        }
        catch (error) {
            if (live) {
                root.replaceChildren(viewHeader('Recycle bin'), loadFailure('The recycle bin', error, load));
            }
        }
    }

    /**
     * Take an entry off the screen and move the focus to the next action.
     * @param {object} entry the entry
     */
    function drop(entry) {
        entries = entries.filter(other => key(other) !== key(entry));
        render();
        (root.querySelector('[data-restore]') ?? root.querySelector('h1'))?.focus();
    }

    /**
     * Run the request of one entry, once at a time.
     * @param {object} entry the entry
     * @param {() => Promise<unknown>} request sends the request
     * @param {(error: {status: number, code: string}) => string} failure words the failure of the request
     * @returns {Promise<boolean>} true when the request succeeded
     */
    async function attempt(entry, request, failure) {
        if (busy.has(key(entry))) {
            return false;
        }
        busy.add(key(entry));
        try {
            await request();
            return live;
        }
        catch (error) {
            if (live) {
                if (GONE_CODES.has(error.code)) {
                    toaster.show(`${entry.description} is no longer in the recycle bin.`);
                    drop(entry);
                }
                else {
                    toaster.show(failure(error));
                }
            }
            return false;
        }
        finally {
            busy.delete(key(entry));
        }
    }

    /**
     * Restore an entry: a game with `undo-delete`, a score with its restore route.
     * @param {object} entry the entry
     */
    async function restore(entry) {
        const isGame = entry.type === 'game';
        const done = await attempt(entry,
            () => (isGame ? api.updateGame(entry.id, { 'undo-delete': true }) : api.restoreScore(entry['game-id'], entry.id)),
            error => restoreFailure(entry, error));
        if (done) {
            toaster.show(`${entry.description} restored. It is back ${isGame ? 'in My games' : 'on the leaderboard'}.`);
            drop(entry);
        }
    }

    /**
     * Delete an entry for good, after the inline confirmation.
     * @param {object} entry the entry
     */
    async function purge(entry) {
        const done = await attempt(entry,
            () => (entry.type === 'game' ? api.purgeBinGame(entry.id) : api.purgeBinScore(entry.id)),
            error => (error.status === 0 ? OFFLINE_TEXT : `${entry.description} could not be deleted. Try again.`));
        if (done) {
            toaster.show(`${entry.description} deleted permanently.`);
            drop(entry);
        }
    }

    /** Delete every entry on screen for good, after a confirmation. */
    async function empty() {
        const counts = tally(entries);
        const agreed = await ask(doc, {
            title: 'Empty the recycle bin?',
            text: `Permanently deletes ${purgedText(counts)}, with the scores and sharing tokens of the games. This cannot be undone.`,
            keep: 'Keep', confirm: 'Delete all', opener: win.document.activeElement,
            onOpen: dialog => {
                confirmation = dialog;
            }
        });
        if (!agreed || !live) {
            return;
        }
        try {
            const purged = await api.emptyRecycleBin(emptyBefore(entries));
            if (live) {
                toaster.show(`Recycle bin emptied: ${purgedText(purged)} deleted permanently.`);
                await load();
            }
        }
        catch (error) {
            if (live) {
                toaster.show(error.status === 0 ? OFFLINE_TEXT : 'The recycle bin could not be emptied. Try again.');
            }
        }
    }

    /**
     * Build the row of an entry.
     * @param {object} entry the entry
     * @returns {HTMLElement} the row
     */
    function row(entry) {
        const isGame = entry.type === 'game';
        const restoreButton = button('Restore', () => restore(entry), { kind: 'secondary', small: true, 'aria-label': `Restore ${entry.description}`, 'data-restore': '' });
        const deleteButton = button('Delete permanently', null, { kind: 'secondary', danger: true, small: true, 'aria-label': `Delete ${entry.description} permanently` });
        return h('li', { class: 'row', 'data-bin-type': entry.type, 'data-bin-id': entry.id },
            h('span', { class: 'row__main bin-main' },
                h('span', { class: 'chip bin-main__type' }, isGame ? 'Game' : 'Score'),
                h('strong', { class: 'bin-main__name' }, entry.description),
                h('span', { class: 'row-meta bin-main__meta' }, describeEntry(entry))),
            h('span', { class: 'row__actions' },
                restoreButton,
                inlineConfirm(deleteButton, { label: `Delete ${entry.description} permanently`, text: 'Delete this for good?', confirmLabel: 'Delete', onConfirm: () => purge(entry) })));
    }

    /** Show the bin for the current entries and filter. */
    function render() {
        if (entries.length === 0) {
            show(root, viewHeader('Recycle bin'),
                emptyState(`Deleted games and scores stay here for ${RETENTION_DAYS} days.`, null, { icon: 'bin', title: 'The recycle bin is empty', headingLevel: 2 }));
            return;
        }
        const shown = filterEntries(entries, filter);
        const header = viewHeader('Recycle bin', summarize(entries));
        header.querySelector('h1').tabIndex = -1;
        const filterElement = filterControl(value => {
            filter = value;
            render();
            root.querySelector(`[data-bin-filter] input[value="${value}"]`)?.focus();
        });
        filterElement.querySelector(`input[value="${filter}"]`).checked = true;
        const list = shown.length === 0
            ? emptyState(`No deleted ${filter}s are in the recycle bin.`, null, { icon: 'bin', title: `No deleted ${filter}s`, headingLevel: 2 })
            : h('ul', { class: 'list row__list', role: 'list', 'aria-label': 'Deleted games and scores' }, shown.map(row));
        show(root, header, filterElement, list,
            h('section', { class: 'danger-zone', 'aria-labelledby': 'bin-danger-zone' },
                h('h2', { class: 'card__title', id: 'bin-danger-zone' }, 'Danger zone'),
                h('p', {}, `Deletes all ${entries.length} ${entries.length === 1 ? 'entry' : 'entries'} for good, with the scores and sharing tokens of the games. This cannot be undone.`),
                h('div', { class: 'danger-zone__actions' }, button('Empty recycle bin', empty, { kind: 'secondary', danger: true }))));
    }

    load();
    return () => {
        live = false;
        confirmation?.close('cancel');
    };
}
