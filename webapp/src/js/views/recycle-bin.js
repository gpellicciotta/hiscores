/*
 * Recycle bin (`#/bin`): the deleted games and scores of the user, built on the Todos Recycle bin.
 *
 * A find field and an All, Games, Scores choice filter the rows; an info line counts the matches and offers Reset.
 * Each row has a checkbox, the days left, Restore, and Delete permanently, which asks in the row first.
 * Select all and the row checkboxes, with Shift for a range, choose rows; the toolbar then offers Restore {n}
 * and Delete {n} permanently for them, or for the matches of the filter without a selection, through the batch routes.
 * Deleting asks in the toolbar first. Empty recycle bin is the item of the three-dot menu and asks in the toolbar too.
 */

import { button, createDomBuilders, emptyState, h } from '../../vendor/design/js/dom-builders.js';
import { createIcon } from '../../vendor/design/js/icon.js';
import { loadFailure, loading, signInNotice, viewHeader } from './common.js';

const RETENTION_DAYS = 30;
const DAY_MS = 86_400_000;
const REDRAW_MS = 60_000;
const FIND_DELAY_MS = 150;
const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';
const NOTE = `Deleted games and scores stay here for ${RETENTION_DAYS} days.`;
const TYPES = [['all', 'All'], ['game', 'Games'], ['score', 'Scores']];
const QUESTION_LABELS = { selected: 'Delete the selection permanently', matches: 'Delete the matches permanently', all: 'Empty recycle bin' };
/** Codes of an error that mean the entry has left the bin, such as when it was purged or restored in another window. */
const GONE_CODES = new Set(['unknown-game', 'unknown-score', 'not-deleted']);
const relative = new Intl.RelativeTimeFormat('en', { numeric: 'auto' });

/** The filter of the session: it outlives the view, so leaving and returning keeps it. */
const sessionFilter = { text: '', type: 'all' };

/**
 * Count the calendar days between two times in the device time zone.
 * @param {Date} from the earlier time
 * @param {Date} to the later time
 * @returns {number} whole days between their local dates
 */
function calendarDays(from, to) {
    const day = date => Date.UTC(date.getFullYear(), date.getMonth(), date.getDate());
    return Math.round((day(to) - day(from)) / DAY_MS);
}

/**
 * Describe when an entry was deleted and how long it stays.
 * @param {{'deletion-time': string, 'purge-time': string}} entry the entry
 * @param {Date} now the current time
 * @returns {string} for example `Deleted 5 days ago · 25 days left`
 */
export function describeDeletion(entry, now) {
    const ago = Math.max(0, calendarDays(new Date(entry['deletion-time']), now));
    const left = calendarDays(now, new Date(entry['purge-time']));
    return `Deleted ${relative.format(-ago, 'day')} · ${left <= 0 ? 'last day' : `${left} ${left === 1 ? 'day' : 'days'} left`}`;
}

/**
 * Fold a text for finding: lower case, without accents.
 * @param {string} text the text
 * @returns {string} the folded text
 */
function fold(text) {
    return text.normalize('NFD').replace(/\p{M}/gu, '').toLocaleLowerCase();
}

/**
 * Keep the entries that match the find text and the type.
 * @param {object[]} entries the entries
 * @param {{text: string, type: 'all' | 'game' | 'score'}} filter the filter
 * @returns {object[]} the matching entries, in order
 */
export function matchEntries(entries, { text, type }) {
    const needle = fold(text.trim());
    return entries.filter(entry => (type === 'all' || entry.type === type) && fold(entry.description).includes(needle));
}

/**
 * Check or uncheck a row; a ranged click applies to every shown row from the anchor to it.
 * @param {Set<string>} selected the selected keys
 * @param {string[]} shown the keys of the shown rows, in order
 * @param {{key: string, on: boolean, anchor?: string | null, ranged?: boolean}} click the clicked row, its new state, the last clicked row, and Shift
 * @returns {Set<string>} the new selection
 */
export function select(selected, shown, { key, on, anchor = null, ranged = false }) {
    const from = ranged && anchor ? shown.indexOf(anchor) : -1;
    const to = shown.indexOf(key);
    const range = from < 0 ? [key] : shown.slice(Math.min(from, to), Math.max(from, to) + 1);
    const next = new Set(selected);
    for (const member of range) {
        if (on) {
            next.add(member);
        }
        else {
            next.delete(member);
        }
    }
    return next;
}

/**
 * Count the shown entries for the info line.
 * @param {number} shown how many entries match
 * @param {number} total how many entries the bin has
 * @returns {string} for example `3 entries` or `2 of 3 entries`
 */
export function countText(shown, total) {
    return shown === total ? `${total} ${total === 1 ? 'entry' : 'entries'}` : `${shown} of ${total} entries`;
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
 * Ask before deleting entries for good.
 * @param {{type: string}[]} entries the entries the question is about
 * @param {'selected' | 'matches' | 'all'} mode the selection, the matches of the filter, or the whole bin
 * @returns {string} the question
 */
export function deleteQuestion(entries, mode) {
    return `Permanently delete ${purgedText(tally(entries))}${mode === 'matches' ? ' that match' : ''}? This cannot be undone.`;
}

/**
 * Explain why a restore failed.
 * @param {{description: string}} entry the entry
 * @param {{status?: number, code: string}} error the API error, or the failure of a batch entry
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
 * Word the answer of a batch restore.
 * @param {{games: number, scores: number, failed?: Array<{type: string, id: number, code: string}>}} result the answer
 * @param {object[]} targets the entries that were sent
 * @returns {string} the text of the toast
 */
export function restoreText(result, targets) {
    const failed = result.failed ?? [];
    const restored = result.games + result.scores > 0 ? `Restored ${purgedText(result)}.` : '';
    const one = failed.length === 1 ? targets.find(entry => entry.type === failed[0].type && entry.id === failed[0].id) : null;
    const failure = one ? restoreFailure(one, failed[0]) : failed.length > 1 ? `${failed.length} entries could not be restored.` : '';
    return [restored, failure].filter(Boolean).join(' ');
}

/**
 * Word the answer of a batch purge.
 * @param {{games: number, scores: number, failed?: object[]}} result the answer; `scores` counts the scores of purged games too
 * @returns {string} the text of the toast
 */
export function purgeText(result) {
    const failed = result.failed?.length ?? 0;
    const deleted = result.games + result.scores > 0 ? `Deleted ${purgedText(result)} permanently.` : '';
    return [deleted, failed > 0 ? `${failed} ${failed === 1 ? 'entry' : 'entries'} could not be deleted.` : ''].filter(Boolean).join(' ');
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
 * @param {{root: HTMLElement, api: Record<string, Function>, toaster: {show: Function}, viewActions: Function}} context the view context
 * @returns {() => void} stops the clock and drops the answers that are still pending when the view is left
 */
function showBin({ root, api, toaster, viewActions }) {
    const doc = root.ownerDocument;
    const filter = sessionFilter;
    const keyOf = entry => `${entry.type}-${entry.id}`;
    let live = true;
    let entries = [];
    let shown = [];
    let selection = new Set();
    let anchor = null;
    let asking = null;
    let busy = false;
    // The row questions get builders of their own, so each redraw drops the controllers of the rows it replaces.
    const rowBuilders = createDomBuilders(doc);
    let menu = null;
    let findTimer = null;
    let shownDay = null;

    const header = viewHeader('Recycle bin');
    const title = header.querySelector('h1');
    title.tabIndex = -1;
    const toolbar = h('div', { class: 'bin__toolbar' });
    const input = h('input', {
        class: 'field__control bin__field', type: 'search', 'aria-label': 'Find in the recycle bin', placeholder: 'Find in the recycle bin',
        autocomplete: 'off', spellcheck: 'false', value: filter.text
    });
    const radios = TYPES.map(([value, label]) => {
        const radio = h('input', { type: 'radio', name: 'bin-type', value, checked: value === filter.type });
        radio.addEventListener('change', () => {
            filter.type = value;
            applyFilter();
        });
        return { radio, label };
    });
    const infoText = h('span', {});
    const resetButton = h('button', { class: 'link-button bin__reset', type: 'button' }, 'Reset');
    const find = h('div', { class: 'bin__find' }, input,
        h('fieldset', { class: 'segmented bin__type' }, h('legend', { class: 'visually-hidden' }, 'Show'),
            h('div', { class: 'segmented__options' }, radios.map(({ radio, label }) => h('label', { class: 'segmented__option' }, radio, label)))),
        h('p', { class: 'bin__info', role: 'status' }, infoText, resetButton));
    const note = h('p', { class: 'bin__note' }, NOTE);
    const selectAll = h('input', { class: 'selection__control', type: 'checkbox' });
    const selectedCount = h('p', { class: 'selection__count bin__selected', role: 'status' });
    const bulk = h('div', { class: 'bin__bulk' }, h('label', { class: 'selection__row bin__select-all' }, selectAll, ' Select all'), selectedCount);
    const list = h('ul', { class: 'bin__list', 'aria-label': 'Deleted games and scores' });
    const noMatch = h('p', { class: 'bin__nomatch' });
    const empty = emptyState(NOTE, null, { icon: 'bin', title: 'The recycle bin is empty.', headingLevel: 2 });
    const body = h('div', { class: 'bin' }, toolbar, find, note, bulk, list, noMatch, empty);

    /** Tell whether the filter narrows the bin. */
    const isFiltered = () => filter.text.trim() !== '' || filter.type !== 'all';
    /** Return the selected entries in row order. */
    const selectedEntries = () => shown.filter(entry => selection.has(keyOf(entry)));
    /** Tell what the toolbar acts on: the selection, the matches of the filter, or nothing. */
    const modeOf = () => (selection.size > 0 ? 'selected' : isFiltered() ? 'matches' : 'all');
    /** Return the entries a mode acts on. */
    const targetsOf = mode => (mode === 'selected' ? selectedEntries() : mode === 'matches' ? shown : entries);

    /** Load the bin and show it. */
    async function load() {
        root.replaceChildren(header, loading('Loading the recycle bin…'));
        try {
            const loaded = await api.getRecycleBin();
            if (live) {
                entries = loaded;
                root.replaceChildren(header, body);
                render();
            }
        }
        catch (error) {
            if (live) {
                root.replaceChildren(header, loadFailure('The recycle bin', error, load));
            }
        }
    }

    /**
     * Read the bin again after a batch action, then move the focus to the find field.
     * @returns {Promise<void>} resolves once shown
     */
    async function reload() {
        try {
            const loaded = await api.getRecycleBin();
            if (live) {
                entries = loaded;
                render();
            }
        }
        catch {
            // The rows stay as they were until the next visit.
        }
        if (live) {
            (entries.length > 0 ? input : title).focus();
        }
    }

    /**
     * Take entries off the screen.
     * @param {object[]} gone the entries
     */
    function drop(gone) {
        const keys = new Set(gone.map(keyOf));
        entries = entries.filter(entry => !keys.has(keyOf(entry)));
        for (const key of keys) {
            selection.delete(key);
        }
    }

    /**
     * Run the request of one row, and report a failure in a toast.
     * @param {object} entry the entry
     * @param {() => Promise<unknown>} request sends the request
     * @param {(error: {status: number, code: string}) => string} failure words the failure
     * @returns {Promise<boolean>} true when the request succeeded
     */
    async function attempt(entry, request, failure) {
        if (busy) {
            return false;
        }
        busy = true;
        try {
            await request();
            return live;
        }
        catch (error) {
            if (live) {
                if (GONE_CODES.has(error.code)) {
                    toaster.show(`${entry.description} is no longer in the recycle bin.`);
                    removeRow(entry);
                }
                else {
                    toaster.show(failure(error));
                }
            }
            return false;
        }
        finally {
            busy = false;
        }
    }

    /**
     * Take the row of an entry away and move the focus to the row now at its place.
     * @param {object} entry the entry
     */
    function removeRow(entry) {
        const index = shown.findIndex(other => keyOf(other) === keyOf(entry));
        drop([entry]);
        render();
        focusRow(index, 'restore');
    }

    /**
     * Restore one entry: a game with `undo-delete`, a score with its restore route.
     * @param {object} entry the entry
     */
    async function restore(entry) {
        const isGame = entry.type === 'game';
        const done = await attempt(entry,
            () => (isGame ? api.updateGame(entry.id, { 'undo-delete': true }) : api.restoreScore(entry['game-id'], entry.id)),
            error => restoreFailure(entry, error));
        if (done) {
            toaster.show(`${entry.description} restored. It is back ${isGame ? 'in My games' : 'on the leaderboard'}.`);
            removeRow(entry);
        }
    }

    /**
     * Delete one entry for good, after the question of its row.
     * @param {object} entry the entry
     */
    async function purge(entry) {
        const done = await attempt(entry,
            () => (entry.type === 'game' ? api.purgeBinGame(entry.id) : api.purgeBinScore(entry.id)),
            error => (error.status === 0 ? OFFLINE_TEXT : `${entry.description} could not be deleted. Try again.`));
        if (done) {
            toaster.show(`${entry.description} deleted permanently.`);
            removeRow(entry);
        }
    }

    /**
     * Run a batch action on the selection or the matches, then read the bin again.
     * @param {(entries: Array<{type: string, id: number}>) => Promise<object>} request sends the batch
     * @param {(result: object, targets: object[]) => string} done words the answer
     * @param {string} failed what to say when the request fails
     */
    async function runBatch(request, done, failed) {
        if (busy) {
            return;
        }
        const targets = targetsOf(modeOf());
        busy = true;
        try {
            const result = await request(targets.map(({ type, id }) => ({ type, id })));
            if (!live) {
                return;
            }
            asking = null;
            for (const entry of targets) {
                selection.delete(keyOf(entry));
            }
            toaster.show(done(result, targets));
            await reload();
        }
        catch (error) {
            if (live) {
                toaster.show(error.status === 0 ? OFFLINE_TEXT : failed);
            }
        }
        finally {
            busy = false;
        }
    }

    /** Empty the bin after the question, deleting only the entries the user saw. */
    async function emptyBin() {
        if (busy) {
            return;
        }
        busy = true;
        try {
            const purged = await api.emptyRecycleBin(emptyBefore(entries));
            if (live) {
                asking = null;
                selection.clear();
                toaster.show(`Recycle bin emptied: ${purgedText(purged)} deleted permanently.`);
                await reload();
            }
        }
        catch (error) {
            if (live) {
                toaster.show(error.status === 0 ? OFFLINE_TEXT : 'The recycle bin could not be emptied. Try again.');
            }
        }
        finally {
            busy = false;
        }
    }

    /** Answer Delete all in the toolbar question. */
    function confirmAll() {
        if (asking === 'all') {
            emptyBin();
        }
        else {
            runBatch(api.purgeBinEntries, result => purgeText(result), `The ${asking === 'selected' ? 'selected' : 'matching'} entries could not be deleted. Try again.`);
        }
    }

    /**
     * Open or close the toolbar question, and move the focus to Keep, or back to what opened it.
     * @param {'selected' | 'matches' | 'all' | null} mode what the question is about, or null to close it
     */
    function ask(mode) {
        const closing = asking;
        asking = mode;
        renderToolbar();
        if (mode) {
            toolbar.querySelector('[data-role="keep-all"]')?.focus();
        }
        else if (closing === 'all') {
            doc.querySelector('[data-view-menu-button]')?.focus();
        }
        else {
            toolbar.querySelector('[data-role="delete-bulk"]')?.focus();
        }
    }

    /**
     * Move the focus to a control of the row at a position, or to the find field without rows.
     * @param {number} index the position; past the end takes the last row
     * @param {string} role the `data-role` of the control
     */
    function focusRow(index, role) {
        const rows = [...list.children];
        const target = rows[Math.min(index, rows.length - 1)];
        (target?.querySelector(`[data-role="${role}"]`) ?? target?.querySelector('[data-role="select"]') ?? (entries.length > 0 ? input : title)).focus();
    }

    /** Draw the toolbar: the question, Restore and Delete for the selection or the matches, or nothing. */
    function renderToolbar() {
        const mode = modeOf();
        if (asking && (targetsOf(asking).length === 0 || (asking !== 'all' && asking !== mode))) {
            asking = null;
        }
        if (asking) {
            const keep = button('Keep', () => ask(null), { kind: 'secondary', 'data-role': 'keep-all' });
            const confirm = button('Delete all', confirmAll, { kind: 'primary', danger: true, 'data-role': 'confirm-all' });
            const group = h('div', { class: 'inline-confirm bin__confirm', role: 'group', 'aria-label': QUESTION_LABELS[asking] },
                h('p', { class: 'inline-confirm__question' }, deleteQuestion(targetsOf(asking), asking)), keep, confirm);
            group.addEventListener('keydown', event => {
                if (event.key === 'Escape') {
                    event.preventDefault();
                    event.stopPropagation();
                    ask(null);
                }
            });
            toolbar.replaceChildren(group);
            toolbar.hidden = false;
            return;
        }
        const count = mode === 'all' ? 0 : targetsOf(mode).length;
        const what = mode === 'selected' ? 'selected' : 'matching';
        toolbar.replaceChildren(...(count === 0 ? [] : [
            button(`Restore ${count}`, () => runBatch(api.restoreBinEntries, restoreText, `The ${what} entries could not be restored. Try again.`),
                { kind: 'secondary', 'data-role': 'restore-bulk' }),
            button(`Delete ${count} permanently`, () => ask(mode), { kind: 'secondary', danger: true, 'data-role': 'delete-bulk' })
        ]));
        toolbar.hidden = count === 0;
    }

    /**
     * Build the row of an entry.
     * @param {object} entry the entry
     * @param {Date} now the current time
     * @returns {HTMLElement} the row
     */
    function row(entry, now) {
        const key = keyOf(entry);
        const picked = selection.has(key);
        const isGame = entry.type === 'game';
        const box = h('input', { class: 'selection__control', type: 'checkbox', checked: picked, 'data-role': 'select' });
        // A click on the label reaches the box without its Shift key, so the label passes Shift on.
        let shifted = false;
        const pick = h('label', { class: 'bin-row__select' }, box, h('span', { class: 'visually-hidden' }, `Select ${entry.description}`));
        pick.addEventListener('click', event => {
            if (event.target !== box) {
                shifted = event.shiftKey;
            }
        }, true);
        pick.addEventListener('mousedown', event => {
            if (event.shiftKey) {
                event.preventDefault();
            }
        });
        box.addEventListener('click', event => {
            selection = select(selection, shown.map(keyOf), { key, on: box.checked, anchor, ranged: event.shiftKey || shifted });
            shifted = false;
            anchor = key;
            render();
        });
        const [deleted, left] = describeDeletion(entry, now).split(' · ');
        let actions = null;
        if (!picked) {
            const purgeButton = button([createIcon(doc, 'close'), h('span', { class: 'bin-row__purge-label' }, 'Delete permanently')], null,
                { kind: 'secondary', danger: true, className: 'bin-row__purge', 'aria-label': `Delete ${entry.description} permanently`, 'data-role': 'purge' });
            actions = h('div', { class: 'bin-row__actions' },
                button('Restore', () => restore(entry), { kind: 'secondary', 'aria-label': `Restore ${entry.description}`, 'data-role': 'restore' }),
                rowBuilders.inlineConfirm(purgeButton, { label: `Delete ${entry.description} permanently`, text: 'Delete this for good?', confirmLabel: 'Delete', onConfirm: () => purge(entry) }));
        }
        return h('li', { class: picked ? 'bin-row bin-row--selected' : 'bin-row', 'data-bin-type': entry.type, 'data-bin-id': entry.id, 'data-key': key },
            pick,
            h('span', { class: 'bin-row__type' }, createIcon(doc, isGame ? 'lists' : 'status-completed'), h('span', { class: 'visually-hidden' }, isGame ? 'Game' : 'Score')),
            h('div', { class: 'bin-row__text' },
                h('span', { class: 'bin-row__name' }, entry.description),
                h('span', { class: 'bin-row__meta' }, h('span', { class: 'bin-row__deleted' }, `${deleted} · `), left)),
            actions);
    }

    /**
     * Open the row question of a redrawn row again and focus the control that had the focus in it.
     * @param {HTMLElement} target the row
     * @param {string} answer the `data-inline-confirm-answer` of the focused control, or `''` for the question itself
     * @returns {boolean} true when the row still has the question
     */
    function reopenQuestion(target, answer) {
        const trigger = target?.querySelector('[data-inline-confirm-trigger]');
        if (!trigger) {
            return false;
        }
        trigger.click();
        if (answer) {
            target.querySelector(`[data-inline-confirm-answer="${answer}"]`)?.focus();
        }
        return true;
    }

    /** Show the rows, the toolbar, and the find controls for the entries and the filter, keeping the focus in place. */
    function render() {
        const active = doc.activeElement;
        const focused = active?.closest?.('.bin-row');
        const question = active?.closest?.('[data-inline-confirm]');
        const memo = focused && list.contains(focused)
            ? { key: focused.dataset.key, role: active.dataset.role, index: [...list.children].indexOf(focused), answer: question ? (active.dataset.inlineConfirmAnswer ?? '') : null }
            : null;
        const now = new Date();
        shownDay = now.toDateString();
        shown = matchEntries(entries, filter);
        // The selection keeps to the shown rows, so a bulk action never touches a row the user cannot see.
        const keys = new Set(shown.map(keyOf));
        selection = new Set([...selection].filter(key => keys.has(key)));
        rowBuilders.destroy();
        list.replaceChildren(...shown.map(entry => row(entry, now)));
        const picked = selection.size;
        selectAll.checked = picked > 0 && picked === shown.length;
        selectAll.indeterminate = picked > 0 && picked < shown.length;
        selectedCount.textContent = picked > 0 ? `${picked} selected` : '';
        renderToolbar();
        infoText.textContent = countText(shown.length, entries.length);
        resetButton.hidden = !isFiltered() && input.value === '';
        for (const { radio } of radios) {
            radio.checked = radio.value === filter.type;
        }
        const hasEntries = entries.length > 0;
        noMatch.textContent = filter.text.trim() ? `Nothing in the recycle bin matches "${filter.text.trim()}".` : `No deleted ${filter.type}s.`;
        noMatch.hidden = !hasEntries || shown.length > 0;
        find.hidden = !hasEntries;
        note.hidden = !hasEntries;
        bulk.hidden = shown.length === 0;
        list.hidden = shown.length === 0;
        empty.hidden = hasEntries;
        if (hasEntries && !menu) {
            menu = viewActions({ label: 'Recycle bin actions', items: [{ label: 'Empty recycle bin', danger: true, onSelect: () => ask('all') }] });
        }
        else if (!hasEntries && menu) {
            menu.destroy();
            menu = null;
        }
        if (memo) {
            const index = shown.findIndex(entry => keyOf(entry) === memo.key);
            // A question with the focus stays open, so a redraw does not answer it or move the focus.
            if (index >= 0 && memo.answer !== null && reopenQuestion(list.children[index], memo.answer)) {
                return;
            }
            focusRow(index < 0 ? memo.index : index, index < 0 ? 'restore' : memo.role);
        }
    }

    /** Apply the typed text and the chosen type now. */
    function applyFilter() {
        clearTimeout(findTimer);
        findTimer = null;
        filter.text = input.value;
        render();
    }

    input.addEventListener('input', () => {
        clearTimeout(findTimer);
        findTimer = setTimeout(applyFilter, FIND_DELAY_MS);
    });
    input.addEventListener('keydown', event => {
        if (event.key === 'Escape' && input.value !== '') {
            event.preventDefault();
            event.stopPropagation();
            input.value = '';
            applyFilter();
        }
        else if (event.key === 'ArrowDown' && list.querySelector('[data-role="select"]')) {
            event.preventDefault();
            list.querySelector('[data-role="select"]').focus();
        }
    });
    resetButton.addEventListener('click', () => {
        input.value = '';
        filter.type = 'all';
        applyFilter();
        input.focus();
    });
    selectAll.addEventListener('click', () => {
        const everyone = shown.length > 0 && shown.every(entry => selection.has(keyOf(entry)));
        selection = everyone ? new Set() : new Set(shown.map(keyOf));
        anchor = null;
        render();
    });

    // Days ago and days left follow the clock past midnight, so the rows render again on a new local date.
    const timer = setInterval(() => {
        if (shownDay !== null && body.isConnected && new Date().toDateString() !== shownDay) {
            render();
        }
    }, REDRAW_MS);

    load();
    return () => {
        live = false;
        clearInterval(timer);
        clearTimeout(findTimer);
        rowBuilders.destroy();
    };
}
