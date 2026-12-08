/* Inbox (`#/inbox`): the notifications of the user as cards, read by opening or marking them, discarded one by one, in bulk, or all at once from the Danger zone. */

import { createInbox } from '../../vendor/design/js/inbox.js';
import { button, h } from '../../vendor/design/js/dom-builders.js';
import { actionHash, clearedText, countUnread, formatFullTime, formatRelativeTime } from '../notifications.js';
import { ask, loadFailure, signInNotice, viewHeader } from './common.js';

const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';
/** Code of the error that says the notification has left the inbox, such as when it was discarded in another window. */
const GONE_CODE = 'unknown-notification';

const LABELS = {
    title: 'Inbox',
    listLabel: 'Inbox',
    emptyTitle: 'No notifications',
    emptyText: 'Messages about your games and scores show here.',
    markRead: 'Mark read',
    clearSelection: 'Clear selection',
    loading: 'Loading the inbox…'
};

/**
 * Word what happened to the notifications that an action could not change.
 * @param {object[]} notes the notifications
 * @param {string} outcome what did not work, such as `could not be discarded. Try again.`
 * @param {string} single what to say of one notification, with `{{title}}` for its title
 * @param {string} several what to say of several, with `{{count}}` for their number
 * @returns {string} the text of the toast
 */
function describe(notes, single, several) {
    return notes.length === 1 ? single.replace('{{title}}', notes[0].title) : several.replace('{{count}}', String(notes.length));
}

/**
 * Show the inbox.
 * @param {object} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showInbox(context) {
    if (!context.app.user()) {
        context.root.replaceChildren(signInNotice(context, 'Sign in to see your inbox', 'Sign in to read the notifications about your games and scores.'));
        return undefined;
    }
    return showNotifications(context);
}

/**
 * Show the inbox of a signed-in user.
 * @param {{root: HTMLElement, api: Record<string, Function>, win: Window, toaster: {show: Function}}} context the view context
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
function showNotifications({ root, api, app, win, toaster }) {
    const doc = root.ownerDocument;
    let live = true;
    let confirmation = null;
    let inbox = null;
    let notes = [];
    const busy = new Set();
    const clearText = h('p', {});
    const danger = h('section', { class: 'danger-zone', 'aria-labelledby': 'inbox-danger-zone' },
        h('h2', { class: 'card__title', id: 'inbox-danger-zone' }, 'Danger zone'),
        clearText,
        h('div', { class: 'danger-zone__actions' }, button('Clear all', () => clearAll(), { kind: 'secondary', danger: true })));

    /** Show the notifications on screen, with the Danger zone only while there are some. */
    function render() {
        app.setUnreadCount?.(countUnread(notes));
        inbox.setNotifications(notes.map(note => ({ ...note, source: '' })));
        if (notes.length === 0) {
            danger.remove();
        }
        else {
            clearText.textContent = `Discards all ${notes.length} ${notes.length === 1 ? 'notification' : 'notifications'} for good. This cannot be undone.`;
            if (!danger.isConnected) {
                root.append(danger);
            }
        }
    }

    /** Load the notifications and show them. */
    async function load() {
        inbox?.destroy();
        inbox = createInbox(doc, {
            loading: true,
            headingLevel: 1,
            labels: LABELS,
            formatRelativeTime,
            formatTime: formatFullTime,
            onAction: ({ action, notifications, scope }) => act(action, notifications.map(note => notes.find(own => own.id === note.id) ?? note), scope),
            onNavigate: (href, { notification }) => open(notes.find(own => own.id === notification.id) ?? notification, href)
        });
        // The Danger zone below the list replaces the button of the pattern.
        inbox.element.querySelector('.inbox__footer')?.remove();
        inbox.element.querySelector('h1').tabIndex = -1;
        root.replaceChildren(inbox.element);
        try {
            const loaded = await api.listNotifications();
            if (live) {
                notes = loaded;
                render();
            }
        }
        catch (error) {
            if (live) {
                inbox.destroy();
                inbox = null;
                root.replaceChildren(viewHeader('Inbox'), loadFailure('The inbox', error, load));
            }
        }
    }

    /**
     * Follow the target of a notification and mark the notification read on the way.
     * @param {object} note the notification
     * @param {string} href the `action-url`
     */
    function open(note, href) {
        if (note['read-time'] == null) {
            api.markNotificationRead(note.id).catch(() => {});
            app.setUnreadCount?.(Math.max(0, countUnread(notes) - 1));
        }
        const hash = actionHash(href);
        if (hash) {
            win.location.hash = hash;
        }
        else {
            win.location.assign(href);
        }
    }

    /**
     * Put the focus on a card, or on the title when no card is left.
     * @param {number} index the position in the list of the card to focus; a position past the end takes the last card
     */
    function focusCard(index) {
        const cards = [...root.querySelectorAll('[data-inbox-item]')];
        const target = cards[Math.min(index, cards.length - 1)]?.querySelector('[data-inbox-action]');
        (target ?? root.querySelector('h1'))?.focus();
    }

    /**
     * Read, discard, or clear notifications.
     * @param {'mark-read' | 'discard' | 'discard-all'} action what the user asked for
     * @param {object[]} targets the notifications it applies to
     * @param {'row' | 'bulk' | 'all'} scope where the user asked for it
     */
    function act(action, targets, scope) {
        if (action === 'mark-read') {
            run(targets, scope, note => api.markNotificationRead(note.id), (note, result) => result ?? { ...note, 'read-time': new Date().toISOString(), read: true }, 'marked read');
        }
        else if (action === 'discard') {
            run(targets, scope, note => api.discardNotification(note.id), () => null, 'discarded');
        }
    }

    /**
     * Send one request per notification and show what came of them.
     * @param {object[]} targets the notifications
     * @param {'row' | 'bulk' | 'all'} scope where the user asked for it
     * @param {(note: object) => Promise<unknown>} request sends the request of one notification
     * @param {(note: object, result: unknown) => object | null} update gives the notification as it is after the request; null drops it
     * @param {string} done what the request does, such as `discarded`, for the failure text
     */
    async function run(targets, scope, request, update, done) {
        const todo = targets.filter(note => !busy.has(note.id));
        if (todo.length === 0) {
            return;
        }
        for (const note of todo) {
            busy.add(note.id);
        }
        const position = notes.findIndex(note => note.id === todo[0].id);
        const outcomes = await Promise.all(todo.map(note => request(note).then(result => ({ note, result }), error => ({ note, error }))));
        for (const note of todo) {
            busy.delete(note.id);
        }
        if (!live) {
            return;
        }
        const failed = [];
        const gone = [];
        for (const { note, result, error } of outcomes) {
            if (!error) {
                notes = notes.flatMap(own => (own.id === note.id ? [update(own, result)].filter(Boolean) : [own]));
            }
            else if (error.code === GONE_CODE) {
                notes = notes.filter(own => own.id !== note.id);
                gone.push(note);
            }
            else {
                failed.push({ note, error });
            }
        }
        render();
        if (gone.length > 0) {
            toaster.show(describe(gone, '{{title}} is no longer in your inbox.', '{{count}} notifications are no longer in your inbox.'));
        }
        if (failed.length > 0) {
            toaster.show(failed.some(({ error }) => error.status === 0)
                ? OFFLINE_TEXT
                : describe(failed.map(({ note }) => note), `{{title}} could not be ${done}. Try again.`, `{{count}} notifications could not be ${done}. Try again.`));
        }
        if (scope === 'row') {
            focusCard(position);
        }
    }

    /** Discard every notification, after a confirmation. */
    async function clearAll() {
        const count = notes.length;
        const agreed = await ask(doc, {
            title: 'Clear the inbox?',
            text: `Permanently discards all ${count} ${count === 1 ? 'notification' : 'notifications'}. This cannot be undone.`,
            keep: 'Keep', confirm: 'Clear all', opener: win.document.activeElement,
            onOpen: dialog => {
                confirmation = dialog;
            }
        });
        if (!agreed || !live) {
            return;
        }
        try {
            await api.clearNotifications();
            if (live) {
                notes = [];
                render();
                toaster.show(clearedText(count));
                root.querySelector('h1')?.focus();
            }
        }
        catch (error) {
            if (live) {
                toaster.show(error.status === 0 ? OFFLINE_TEXT : 'The inbox could not be cleared. Try again.');
            }
        }
    }

    load();
    return () => {
        live = false;
        confirmation?.close('cancel');
        inbox?.destroy();
    };
}
