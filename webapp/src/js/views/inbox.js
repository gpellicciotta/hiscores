/*
 * Inbox (`#/inbox`): the notifications of the user as cards, built on the Todos Inbox.
 *
 * A toolbar heads the cards and stays at the top while they scroll: Select all, the selected count, and,
 * while cards are checked, Mark read and Discard, which each send one batch request. Discarding every card asks nothing.
 * The cards keep only Open, which marks the notification read and follows its link.
 * While the view shows, it reads the notifications again every minute and when the tab shows again, keeping the selection.
 */

import { attachAutoRefresh } from '../../vendor/design/js/auto-refresh.js';
import { createInbox } from '../../vendor/design/js/inbox.js';
import { actionHash, clearedText, countUnread, formatFullTime, formatRelativeTime } from '../notifications.js';
import { loadFailure, signInNotice, viewHeader } from './common.js';

const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';
/** How often the open inbox reads the notifications again. */
const REFRESH_MS = 60_000;

const LABELS = {
    title: 'Inbox',
    listLabel: 'Inbox',
    emptyTitle: 'No notifications',
    emptyText: 'Messages about your games and scores show here.',
    markRead: 'Mark read',
    loading: 'Loading the inbox…'
};

/**
 * Word what happened to some notifications.
 * @param {object[]} notes the notifications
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
 * @returns {(() => void) | undefined} stops the refresh and drops the answers that are still pending when the view is left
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
 * @param {{root: HTMLElement, api: Record<string, Function>, app: object, win: Window, toaster: {show: Function}}} context the view context
 * @returns {() => void} stops the refresh and drops the answers that are still pending when the view is left
 */
function showNotifications({ root, api, app, win, toaster }) {
    const doc = root.ownerDocument;
    let live = true;
    let busy = false;
    let notes = [];
    let refresher = null;
    const inbox = createInbox(doc, {
        loading: true,
        headingLevel: 1,
        labels: LABELS,
        formatRelativeTime,
        formatTime: formatFullTime,
        onAction: ({ action, ids }) => act(action, ids),
        onNavigate: (href, { notification }) => open(notes.find(own => own.id === notification.id) ?? notification, href)
    });
    const element = inbox.element;
    element.classList.add('inbox-view');
    element.querySelector('h1').tabIndex = -1;
    // The toolbar takes Select all, the count, and the bulk actions above the cards; Select all replaces
    // the pattern's Clear selection, and the bulk Discard its Discard all footer.
    const selectionRoot = element.querySelector('[data-inbox-selection]');
    const toolbar = doc.createElement('div');
    toolbar.className = 'inbox-view__toolbar';
    toolbar.append(selectionRoot.querySelector('[data-selection-all]').closest('label'), selectionRoot.querySelector('[data-selection-count]'),
        selectionRoot.querySelector('[data-selection-bar]'));
    selectionRoot.querySelector('[data-inbox-list]').before(toolbar);
    toolbar.querySelector('[data-selection-clear]').remove();
    element.querySelector('.inbox__footer').remove();

    /** Show the notifications with only Open on each card, keeping the checked cards and the focus. */
    function render() {
        const checked = new Set([...element.querySelectorAll('[data-selection-item]:checked')].map(box => box.value));
        const focused = element.contains(doc.activeElement) ? doc.activeElement : null;
        const focusedId = focused?.closest('[data-inbox-item]')?.dataset.inboxItem ?? null;
        const focusedRole = focused?.dataset.inboxAction ? `[data-inbox-action="${focused.dataset.inboxAction}"]` : '[data-selection-item]';
        app.setUnreadCount?.(countUnread(notes));
        inbox.setNotifications(notes.map(note => ({ ...note, source: '' })));
        for (const action of element.querySelectorAll('[data-inbox-item] :is([data-inbox-action="mark-read"], [data-inbox-action="discard"])')) {
            action.remove();
        }
        for (const actions of element.querySelectorAll('[data-inbox-item] .inbox__actions:empty')) {
            actions.remove();
        }
        let kept = false;
        for (const box of element.querySelectorAll('[data-selection-item]')) {
            if (checked.has(box.value)) {
                box.checked = true;
                kept = true;
            }
        }
        if (kept) {
            selectionRoot.dispatchEvent(new win.Event('change', { bubbles: true }));
        }
        if (focused && !focused.isConnected) {
            const card = [...element.querySelectorAll('[data-inbox-item]')].find(item => item.dataset.inboxItem === focusedId);
            (card?.querySelector(focusedRole) ?? card?.querySelector('[data-selection-item]') ?? element.querySelector('[data-selection-item]') ?? element.querySelector('h1')).focus();
        }
    }

    /**
     * Read the notifications and show them when they changed.
     * @param {boolean} first true for the first read, whose failure replaces the view
     */
    async function load(first) {
        try {
            const loaded = await api.listNotifications();
            if (live && !busy && (first || JSON.stringify(loaded) !== JSON.stringify(notes))) {
                notes = loaded;
                render();
            }
            // The view refreshes itself only once it has shown the notifications, so a failed first read waits for Retry.
            if (live && first && !refresher) {
                refresher = attachAutoRefresh({ document: doc, interval: REFRESH_MS, longAbsence: 0, onPoll: () => load(false), onReturn: () => load(false) });
            }
        }
        catch (error) {
            if (live && first) {
                root.replaceChildren(viewHeader('Inbox'), loadFailure('The inbox', error, () => {
                    root.replaceChildren(element);
                    inbox.setLoading(true);
                    load(true);
                }));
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
     * Mark the checked notifications read, or discard them, with one batch request.
     * @param {'mark-read' | 'discard'} action what the user asked for
     * @param {number[]} ids the checked notifications; for Mark read, only the unread ones
     */
    async function act(action, ids) {
        if (busy || (action !== 'mark-read' && action !== 'discard')) {
            return;
        }
        const targets = ids.map(id => notes.find(note => note.id === id)).filter(Boolean);
        const discarding = action === 'discard';
        const everything = discarding && targets.length === notes.length;
        busy = true;
        try {
            const result = await (discarding ? api.discardNotifications(ids) : api.markNotificationsRead(ids));
            if (!live) {
                return;
            }
            const failed = result.failed ?? [];
            const goneIds = new Set(failed.filter(entry => entry.code === 'unknown-notification').map(entry => entry.id));
            const doneIds = new Set(discarding ? result.discarded ?? [] : (result.read ?? []).map(note => note.id));
            const updated = new Map((result.read ?? []).map(note => [note.id, note]));
            notes = notes.filter(note => !goneIds.has(note.id) && !(discarding && doneIds.has(note.id))).map(note => updated.get(note.id) ?? note);
            for (const box of element.querySelectorAll('[data-selection-item]:checked')) {
                box.checked = false;
            }
            render();
            const gone = targets.filter(note => goneIds.has(note.id));
            const rest = targets.filter(note => !goneIds.has(note.id) && !doneIds.has(note.id));
            if (everything && rest.length === 0 && gone.length === 0) {
                toaster.show(clearedText(doneIds.size));
            }
            if (gone.length > 0) {
                toaster.show(describe(gone, '{{title}} is no longer in your inbox.', '{{count}} notifications are no longer in your inbox.'));
            }
            if (rest.length > 0) {
                toaster.show(describe(rest, `{{title}} could not be ${discarding ? 'discarded' : 'marked read'}. Try again.`,
                    `{{count}} notifications could not be ${discarding ? 'discarded' : 'marked read'}. Try again.`));
            }
        }
        catch (error) {
            if (live) {
                toaster.show(error.status === 0
                    ? OFFLINE_TEXT
                    : describe(targets, `{{title}} could not be ${discarding ? 'discarded' : 'marked read'}. Try again.`,
                        `{{count}} notifications could not be ${discarding ? 'discarded' : 'marked read'}. Try again.`));
            }
        }
        finally {
            busy = false;
        }
    }

    root.replaceChildren(element);
    load(true);
    return () => {
        live = false;
        refresher?.destroy();
        inbox.destroy();
    };
}
