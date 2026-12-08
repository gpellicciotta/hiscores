/* Sharing token manager (`#/games/{{game-id}}/tokens`): list, create, and revoke the add-score tokens of a game, and copy their sharing links. */

import { attachForm } from '../../vendor/design/js/form.js';
import { button, emptyState, h, inlineConfirm } from '../../vendor/design/js/dom-builders.js';
import { canManageGame, localTimeToIso } from '../format.js';
import { ask, banner, fieldMarkup, gameNotFound, isUnknownGame, loadFailure, loading, show, signInNotice, viewHeader } from './common.js';

const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';
const PAST_EXPIRY = 'Choose a time in the future, or leave it empty for a token that never expires.';
const BAD_EXPIRY = 'Enter a valid date and time, or leave it empty.';

/**
 * Build the sharing link of a token, which opens the score form of the game.
 * @param {string} base the address of the page without its hash, such as `https://hiscores.example/`
 * @param {number | string} gameId the game
 * @param {string} secret the `bearer-token` of the token
 * @returns {string} the link, `{{base}}#/games/{{game-id}}?token={{token}}`
 */
export function sharingLink(base, gameId, secret) {
    return `${base}#/games/${encodeURIComponent(gameId)}?token=${encodeURIComponent(secret)}`;
}

/**
 * Build the body of the request that creates a token from the optional expiry field.
 * @param {string} value the value of the `datetime-local` field, in the browser's time zone; blank for a token that never expires
 * @param {number} [now] the current time in milliseconds, replaceable in tests
 * @returns {{body: {'expiry-time'?: string}} | {error: string}} the body, or the message for the field
 */
export function expiryRequest(value, now = Date.now()) {
    if (value.trim() === '') {
        return { body: {} };
    }
    const iso = localTimeToIso(value.trim());
    if (iso === null) {
        return { error: BAD_EXPIRY };
    }
    return Date.parse(iso) <= now ? { error: PAST_EXPIRY } : { body: { 'expiry-time': iso } };
}

/**
 * Format a timestamp with its day and time.
 * @param {string} iso the UTC timestamp
 * @param {string} [timeZone] the time zone to show it in, the browser's own by default
 * @returns {string} for example `Nov 24, 2026, 10:00 AM`
 */
function formatDateTime(iso, timeZone) {
    return new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', timeStyle: 'short', ...(timeZone ? { timeZone } : {}) }).format(new Date(iso));
}

/**
 * Describe when a token was created, last used, and expires.
 * @param {{'creation-time': string, 'last-activity-time': string, 'expiry-time'?: string | null}} token the token
 * @param {string} [timeZone] the time zone to show times in, the browser's own by default
 * @returns {string} the line below the link
 */
export function describeToken(token, timeZone) {
    const expiry = token['expiry-time'] ? formatDateTime(token['expiry-time'], timeZone) : 'Never';
    return `Created ${formatDateTime(token['creation-time'], timeZone)} · Last activity ${formatDateTime(token['last-activity-time'], timeZone)} · Expires ${expiry}`;
}

/**
 * Show the token manager of a game.
 * @param {object} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showTokenManager(context) {
    if (!context.app.user()) {
        context.root.replaceChildren(signInNotice(context, 'Sign in to manage sharing tokens', 'Sign in to create, copy, and revoke the sharing links of the games you own.'));
        return undefined;
    }
    return showManager(context);
}

/**
 * Show the token manager for a signed-in user.
 * @param {{root: HTMLElement, params: Record<string, string>, api: Record<string, Function>, app: {user: () => object | null}, win: Window, toaster: {show: Function}}} context the view context
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
function showManager({ root, params, api, app, win, toaster }) {
    const id = params['game-id'];
    const doc = root.ownerDocument;
    const base = `${win.location.origin}${win.location.pathname}`;
    let live = true;
    let controller = null;
    let confirmation = null;

    /** Remove the listeners of the create form on screen, before it is replaced or the view is left. */
    function dropForm() {
        controller?.destroy();
        controller = null;
    }

    /** Load the game and its tokens, and show them. */
    async function load() {
        dropForm();
        root.replaceChildren(viewHeader('Sharing tokens'), loading('Loading the sharing tokens…'));
        let game;
        try {
            game = await api.getGame(id);
            if (!live) {
                return;
            }
            if (!canManageGame(app.user(), game)) {
                root.replaceChildren(viewHeader('Sharing tokens', game.name),
                    emptyState('Only the owner of a game and administrators can manage its sharing tokens.', h('a', { class: 'button', href: `#/games/${encodeURIComponent(game.id)}` }, 'View the game'),
                        { icon: 'alert', title: 'You cannot manage the sharing tokens of this game', headingLevel: 2 }));
                return;
            }
        }
        catch (error) {
            if (live) {
                root.replaceChildren(...(isUnknownGame(error) ? gameNotFound() : [viewHeader('Sharing tokens'), loadFailure('The game', error, load)]));
            }
            return;
        }
        try {
            const tokens = await api.listAddScoreTokens(id);
            if (live) {
                render(game, [...tokens].sort((a, b) => b.id - a.id));
            }
        }
        catch (error) {
            if (live) {
                root.replaceChildren(viewHeader('Sharing tokens', game.name), loadFailure('The sharing tokens', error, load));
            }
        }
    }

    /**
     * Show the view of a game with its tokens.
     * @param {{id: number, name: string}} game the game
     * @param {object[]} tokens the tokens, newest first
     */
    function render(game, tokens) {
        dropForm();
        const notice = h('div', { 'data-notice': '' });
        const list = h('div', { 'data-tokens': '' });
        const danger = h('div', { 'data-danger': '' });
        const expiry = fieldMarkup(doc, { label: 'Expiry time', name: 'expiry-time', type: 'datetime-local', hint: 'Optional. Leave empty for a token that never expires.' });
        const create = h('button', { class: 'button', type: 'submit' }, 'Create token');
        const form = h('form', { class: 'form', novalidate: true }, expiry.element, h('div', { class: 'form__actions' }, create));

        /**
         * Tell the user that a request failed.
         * @param {{status: number}} error the API error
         * @param {string} what what was attempted, such as `The token could not be created`
         */
        function fail(error, what) {
            if (isUnknownGame(error) && error.code === 'unknown-game') {
                root.replaceChildren(...gameNotFound());
                return;
            }
            notice.replaceChildren(banner(doc, 'danger', error.status === 0 ? OFFLINE_TEXT : `${what}. Try again.`));
        }

        /**
         * Copy the sharing link of a token, return the focus to the button, and confirm in a toast.
         * @param {object} token the token
         * @param {HTMLElement} trigger the Copy button
         */
        async function copy(token, trigger) {
            try {
                await win.navigator.clipboard.writeText(sharingLink(base, game.id, token['bearer-token']));
                toaster.show('Link copied to the clipboard.');
            }
            catch {
                toaster.show('The link could not be copied. Select it and copy it by hand.');
            }
            trigger.focus();
        }

        /**
         * Revoke one token, and drop it from the list when the server no longer knows it.
         * @param {object} token the token
         */
        async function revoke(token) {
            notice.replaceChildren();
            try {
                await api.revokeAddScoreToken(game.id, token.id);
                toaster.show(`Token ${token.id} revoked. Its link no longer works.`);
            }
            catch (error) {
                if (!live) {
                    return;
                }
                if (error.code !== 'unknown-token') {
                    fail(error, `Token ${token.id} could not be revoked`);
                    return;
                }
            }
            if (live) {
                tokens = tokens.filter(entry => entry.id !== token.id);
                renderList();
                (list.querySelector('[data-copy]') ?? create).focus();
            }
        }

        /** Revoke every token of the game after a confirmation. */
        async function revokeAll() {
            const agreed = await ask(doc, {
                title: `Revoke all ${tokens.length} ${tokens.length === 1 ? 'token' : 'tokens'}?`,
                text: `Every sharing link for ${game.name} stops working immediately. Scores already submitted stay on the leaderboard.`,
                keep: 'Keep', confirm: 'Revoke all', opener: win.document.activeElement,
                onOpen: dialog => {
                    confirmation = dialog;
                }
            });
            if (!agreed || !live) {
                return;
            }
            notice.replaceChildren();
            try {
                await api.revokeAddScoreTokens(game.id);
                tokens = [];
                toaster.show(`All sharing links of ${game.name} were revoked.`);
                renderList();
                create.focus();
            }
            catch (error) {
                if (live) {
                    fail(error, 'The tokens could not be revoked');
                }
            }
        }

        /** Show the tokens and the Danger zone for the current list. */
        function renderList() {
            if (tokens.length === 0) {
                list.replaceChildren(emptyState('Create a token to get a link that lets players without an account submit scores.', null, { icon: 'sessions', title: 'No sharing tokens', headingLevel: 2 }));
                danger.replaceChildren();
                return;
            }
            list.replaceChildren(h('ul', { class: 'list row__list', role: 'list', 'aria-label': 'Sharing tokens' }, tokens.map(token => {
                const copyButton = button('Copy link', () => copy(token, copyButton), { kind: 'secondary', small: true, 'aria-label': `Copy link of token ${token.id}`, 'data-copy': '' });
                const revokeButton = button('Revoke', null, { kind: 'secondary', danger: true, small: true, 'aria-label': `Revoke token ${token.id}` });
                return h('li', { class: 'row', 'data-token-id': token.id },
                    h('span', { class: 'row__main' },
                        h('strong', {}, `Token ${token.id}`),
                        h('code', { class: 'token-link' }, sharingLink(base, game.id, token['bearer-token'])),
                        h('span', { class: 'row-meta token-meta' }, describeToken(token))),
                    h('span', { class: 'row__actions' },
                        copyButton,
                        inlineConfirm(revokeButton, { label: `Revoke token ${token.id}`, text: 'Revoke this link?', confirmLabel: 'Revoke', onConfirm: () => revoke(token) })));
            })));
            danger.replaceChildren(h('section', { class: 'danger-zone', 'aria-labelledby': 'token-danger-zone' },
                h('h2', { class: 'card__title', id: 'token-danger-zone' }, 'Danger zone'),
                h('p', {}, `Revokes all ${tokens.length} sharing ${tokens.length === 1 ? 'link' : 'links'} of ${game.name} at once. Scores already submitted stay on the leaderboard.`),
                h('div', { class: 'danger-zone__actions' }, button('Revoke all', revokeAll, { kind: 'secondary', danger: true }))));
        }

        /**
         * Create a token with the optional expiry.
         * @param {{data: FormData}} submission the validated form
         * @returns {Promise<{errors?: Record<string, string>} | undefined>} the field errors
         */
        async function send({ data }) {
            notice.replaceChildren();
            const request = expiryRequest(String(data.get('expiry-time')));
            if (request.error) {
                return { errors: { 'expiry-time': request.error } };
            }
            try {
                const token = await api.createAddScoreToken(game.id, request.body);
                if (!live) {
                    return undefined;
                }
                tokens = [token, ...tokens.filter(entry => entry.id !== token.id)];
                expiry.control.value = '';
                renderList();
                toaster.show(`Token ${token.id} created. Its link is at the top of the list.`);
            }
            catch (error) {
                if (live) {
                    fail(error, 'The token could not be created');
                }
            }
            return undefined;
        }

        renderList();
        show(root, viewHeader('Sharing tokens', `${game.name} · anyone with a link can submit scores to this game`),
            h('div', { class: 'form__actions' }, h('a', { class: 'button button--secondary', href: `#/games/${encodeURIComponent(game.id)}` }, 'Back to leaderboard')),
            notice, form, list, danger);
        controller = attachForm(form, {
            onSubmit: send,
            busyMessage: 'Creating the token.',
            fields: { 'expiry-time': { validate: value => expiryRequest(value).error ?? null } }
        });
    }

    load();
    return () => {
        live = false;
        confirmation?.close('cancel');
        dropForm();
    };
}
