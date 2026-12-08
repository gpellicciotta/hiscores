/* Game editor: create a game at `#/games/new` and change or delete one at `#/games/{{game-id}}/edit`. */

import { confirmDialog } from '../../vendor/design/js/dialog.js';
import { attachForm } from '../../vendor/design/js/form.js';
import { button, emptyState, h } from '../../vendor/design/js/dom-builders.js';
import { canManageGame } from '../format.js';
import { banner, fieldMarkup, gameNotFound, isUnknownGame, loadFailure, loading, show, signInNotice, viewHeader } from './common.js';

const NAME_MAX = 100;
const DESCRIPTION_MAX = 1000;
const SCORE_COUNT_MIN = 3;
const SCORE_COUNT_MAX = 1000;
const SCORE_COUNT_DEFAULT = 25;
const SCORE_COUNT_ERROR = `Score count must be a whole number from ${SCORE_COUNT_MIN} to ${SCORE_COUNT_MAX}.`;
const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';
/** How long a game stays in the recycle bin, in days (docs/specs/rest-api-spec.md, Deletion). */
const RECOVERY_DAYS = 30;

/**
 * Check the values of the game form with the limits of the API.
 * @param {{name: string, description: string, 'score-count': string}} values the entered values
 * @returns {Record<string, string>} the message of every invalid field by control name; empty when all are valid
 */
export function validateGame(values) {
    const errors = {};
    const name = values.name.trim();
    if (name === '') {
        errors.name = 'Enter a name.';
    }
    else if (name.length > NAME_MAX) {
        errors.name = `The name has at most ${NAME_MAX} characters.`;
    }
    if (values.description.length > DESCRIPTION_MAX) {
        errors.description = `The description has at most ${DESCRIPTION_MAX} characters.`;
    }
    const count = values['score-count'].trim();
    if (!/^\d+$/u.test(count) || Number(count) < SCORE_COUNT_MIN || Number(count) > SCORE_COUNT_MAX) {
        errors['score-count'] = SCORE_COUNT_ERROR;
    }
    return errors;
}

/**
 * Tell whether an entered score count is lower than the saved one, which prunes scores when saved.
 * @param {number | null | undefined} saved the score count of the saved game, or null for a new game
 * @param {string} entered the entered score count
 * @returns {boolean} true when the entry is a valid whole number below the saved count
 */
export function isShrinking(saved, entered) {
    return typeof saved === 'number' && /^\d+$/u.test(entered.trim()) && Number(entered) >= SCORE_COUNT_MIN && Number(entered) < saved;
}

/**
 * Describe what a lower score count does.
 * @param {number} count the new score count
 * @returns {string} the warning
 */
export function pruneWarning(count) {
    return `Saving keeps only the top ${count} scores and removes the lowest ones. This cannot be undone.`;
}

/**
 * Build the body of the create or update request.
 * @param {{name: string, description: string, 'score-count': string}} values the entered, valid values
 * @param {{name: string, description?: string | null, 'score-count': number} | null} [saved] the saved game; without it, all fields are sent
 * @returns {Record<string, unknown>} the body; for a saved game only the changed fields, with `null` clearing the description
 */
export function gameBody(values, saved = null) {
    const name = values.name.trim();
    const description = values.description.trim();
    const count = Number(values['score-count']);
    if (!saved) {
        return { name, ...(description ? { description } : {}), 'score-count': count };
    }
    const body = {};
    if (name !== saved.name) {
        body.name = name;
    }
    if (description !== (saved.description ?? '')) {
        body.description = description === '' ? null : description;
    }
    if (count !== saved['score-count']) {
        body['score-count'] = count;
    }
    return body;
}

/**
 * Describe a name that another game already uses.
 * @param {string} name the entered name
 * @returns {string} the message for the Name field
 */
export function duplicateNameMessage(name) {
    return `A game named ${name.trim()} already exists.`;
}

/**
 * Show the editor for a new game.
 * @param {object} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showNewGame(context) {
    if (!context.app.user()) {
        context.root.replaceChildren(signInNotice(context, 'Sign in to create a game', 'Sign in to create a game with its own leaderboard and sharing links.'));
        return undefined;
    }
    return showEditor(context, null);
}

/**
 * Show the editor for an existing game.
 * @param {object} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showEditGame(context) {
    if (!context.app.user()) {
        context.root.replaceChildren(signInNotice(context, 'Sign in to edit a game', 'Sign in to change or delete the games you own.'));
        return undefined;
    }
    return showEditor(context, context.params['game-id']);
}

/**
 * Ask for a confirmation in a modal dialog.
 * @param {Document} doc the page
 * @param {{title: string, text: string, keep: string, confirm: string, opener?: HTMLElement, onOpen?: (dialog: HTMLDialogElement) => void}} options the texts of the dialog, and a callback that receives the dialog
 * @returns {Promise<boolean>} true when the user confirms; false for the other button and for Escape
 */
async function ask(doc, { title, text, keep, confirm, opener, onOpen }) {
    const id = `dialog-title-${Math.random().toString(36).slice(2)}`;
    const dialog = h('dialog', { class: 'dialog', 'aria-labelledby': id },
        h('div', { class: 'dialog__header' }, h('h2', { class: 'dialog__title', id }, title)),
        h('div', { class: 'dialog__body' }, h('p', {}, text)),
        h('div', { class: 'dialog__actions' },
            h('button', { class: 'button button--secondary', type: 'button', 'data-dialog-close': 'cancel' }, keep),
            h('button', { class: 'button button--danger', type: 'button', 'data-dialog-close': 'confirm' }, confirm)));
    doc.body.append(dialog);
    onOpen?.(dialog);
    try {
        return await confirmDialog(dialog, opener ? { opener } : {});
    }
    finally {
        dialog.remove();
    }
}

/**
 * Show the editor of a game.
 * @param {{root: HTMLElement, api: Record<string, Function>, app: {user: () => object | null}, win: Window, toaster: {show: Function}}} context the view context
 * @param {string | null} id the game to edit, or null for a new game
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
function showEditor({ root, api, app, win, toaster }, id) {
    const doc = root.ownerDocument;
    const title = id === null ? 'New game' : 'Edit game';
    let live = true;
    let controller = null;
    let confirmation = null;

    /**
     * Ask for a confirmation that the view closes when it is left.
     * @param {object} options the options of `ask`
     * @returns {Promise<boolean>} the answer; false when the view closed the dialog
     */
    function confirm(options) {
        return ask(doc, { ...options, onOpen: dialog => {
            confirmation = dialog;
        } });
    }

    /** Remove the listeners of the form on screen, before it is replaced or the view is left. */
    function dropForm() {
        controller?.destroy();
        controller = null;
    }

    /** Load the game and show the form. */
    async function load() {
        if (id === null) {
            render(null);
            return;
        }
        root.replaceChildren(viewHeader(title), loading('Loading the game…'));
        try {
            const game = await api.getGame(id);
            if (live) {
                render(game);
            }
        }
        catch (error) {
            if (live) {
                root.replaceChildren(...(isUnknownGame(error) ? gameNotFound() : [viewHeader(title), loadFailure('The game', error, load)]));
            }
        }
    }

    /**
     * Show the form of a game.
     * @param {object | null} saved the game as the server has it, or null for a new game
     */
    function render(saved) {
        dropForm();
        if (saved && !canManageGame(app.user(), saved)) {
            root.replaceChildren(viewHeader(title, saved.name),
                emptyState('Only the owner of a game and administrators can change it.', h('a', { class: 'button', href: `#/games/${encodeURIComponent(saved.id)}` }, 'View the game'),
                    { icon: 'alert', title: 'You cannot edit this game', headingLevel: 2 }));
            return;
        }
        const notice = h('div', { 'data-notice': '' });
        const warning = h('div', { 'data-prune-warning': '' });
        const form = h('form', { class: 'form', novalidate: true });
        const name = fieldMarkup(doc, { label: 'Name', name: 'name', maxLength: NAME_MAX, hint: 'Unique across all games.' });
        const description = fieldMarkup(doc, { label: 'Description', name: 'description', tag: 'textarea', maxLength: DESCRIPTION_MAX, hint: 'Optional.' });
        const count = fieldMarkup(doc, {
            label: 'Score count', name: 'score-count', type: 'number',
            hint: `How many top scores the leaderboard keeps, ${SCORE_COUNT_MIN} to ${SCORE_COUNT_MAX}. Lowering it removes the lowest scores.`
        });
        name.control.value = saved?.name ?? '';
        description.control.value = saved?.description ?? '';
        count.control.value = String(saved?.['score-count'] ?? SCORE_COUNT_DEFAULT);
        count.control.setAttribute('inputmode', 'numeric');
        const submit = h('button', { class: 'button', type: 'submit' }, saved ? 'Save game' : 'Create game');
        form.append(name.element, description.element, count.element, warning,
            h('div', { class: 'form__actions' },
                h('a', { class: 'button button--secondary', href: saved ? `#/games/${encodeURIComponent(saved.id)}` : '#/my-games' }, 'Cancel'),
                submit));
        count.control.addEventListener('input', () => {
            warning.replaceChildren(...(saved && isShrinking(saved['score-count'], count.control.value) ? [banner(doc, 'warning', pruneWarning(Number(count.control.value)))] : []));
        });

        /**
         * Tell the user that a request failed, unless it is a duplicate name that belongs on its field.
         * @param {{status: number, code: string}} error the API error
         * @param {string} what what was attempted, such as `The game could not be saved`
         */
        function fail(error, what) {
            if (error.code === 'stale-revision') {
                notice.replaceChildren(banner(doc, 'warning', 'This game was changed elsewhere. Load the latest version and apply your change again.',
                    button('Load latest', load, { kind: 'quiet' })));
            }
            else if (error.status === 0) {
                notice.replaceChildren(banner(doc, 'danger', OFFLINE_TEXT));
            }
            else if (isUnknownGame(error) && saved) {
                root.replaceChildren(...gameNotFound());
            }
            else {
                notice.replaceChildren(banner(doc, 'danger', `${what}. Try again.`));
            }
        }

        /**
         * Create or update the game.
         * @param {{data: FormData}} submission the validated form
         * @returns {Promise<{errors?: Record<string, string>} | undefined>} the field errors of the server
         */
        async function send({ data }) {
            notice.replaceChildren();
            const values = { name: String(data.get('name')), description: String(data.get('description')), 'score-count': String(data.get('score-count')) };
            const body = gameBody(values, saved);
            if (saved && Object.keys(body).length === 0) {
                toaster.show('Nothing changed.');
                return undefined;
            }
            if (saved && isShrinking(saved['score-count'], values['score-count'])) {
                const agreed = await confirm({
                    title: 'Remove the lowest scores?',
                    text: `${pruneWarning(Number(values['score-count']))} The leaderboard of ${saved.name} then holds the new top.`,
                    keep: 'Keep scores', confirm: 'Save and remove scores', opener: submit
                });
                if (!agreed || !live) {
                    return undefined;
                }
            }
            try {
                const game = saved ? await api.updateGame(saved.id, body, { revision: saved.revision }) : await api.createGame(body);
                if (!live) {
                    return undefined;
                }
                toaster.show(saved ? `${game.name} was saved.` : `${game.name} was created.`);
                win.location.hash = `#/games/${encodeURIComponent(game.id)}`;
            }
            catch (error) {
                if (!live) {
                    return undefined;
                }
                if (error.code === 'duplicate-game-name') {
                    return { errors: { name: duplicateNameMessage(values.name) } };
                }
                fail(error, 'The game could not be saved');
            }
            return undefined;
        }

        /** Move the game to the recycle bin after a confirmation. */
        async function remove() {
            const agreed = await confirm({
                title: `Move ${saved.name} to the recycle bin?`,
                text: `${saved.name} leaves the games list with its scores and sharing tokens, and its sharing links stop working. You can restore it from the recycle bin for ${RECOVERY_DAYS} days.`,
                keep: 'Keep', confirm: 'Move to recycle bin', opener: win.document.activeElement
            });
            if (!agreed || !live) {
                return;
            }
            notice.replaceChildren();
            try {
                const deleted = await api.updateGame(saved.id, { delete: true }, { revision: saved.revision });
                toaster.show(`${saved.name} moved to the recycle bin.`, { onAction: () => restore(deleted) });
                if (live) {
                    win.location.hash = '#/my-games';
                }
            }
            catch (error) {
                if (live) {
                    fail(error, `${saved.name} could not be moved to the recycle bin`);
                }
            }
        }

        /**
         * Bring a deleted game back and refresh the list when it is showing.
         * @param {{id: number, name: string, revision: number}} deleted the game as the server has it after the deletion
         */
        async function restore(deleted) {
            try {
                await api.updateGame(deleted.id, { 'undo-delete': true }, { revision: deleted.revision });
                toaster.show(`${deleted.name} was restored.`);
                if (win.location.hash === '#/my-games') {
                    win.dispatchEvent(new win.HashChangeEvent('hashchange'));
                }
            }
            catch (error) {
                toaster.show(error.status === 0 ? OFFLINE_TEXT : `${deleted.name} could not be restored. Try again from the recycle bin.`);
            }
        }

        const inBin = Boolean(saved?.['deletion-time']);
        show(root,
            viewHeader(title, saved?.name ?? ''),
            inBin ? banner(doc, 'info', `${saved.name} is in the recycle bin. Its sharing links work again once it is restored.`) : null,
            notice,
            form,
            saved && !inBin ? dangerZone(saved.name, remove) : null);
        controller = attachForm(form, {
            onSubmit: send,
            busyMessage: saved ? 'Saving the game.' : 'Creating the game.',
            fields: {
                name: { validate: value => validateGame({ name: value, description: '', 'score-count': '25' }).name ?? null },
                description: { validate: value => validateGame({ name: 'x', description: value, 'score-count': '25' }).description ?? null },
                'score-count': {
                    // Native checks of the number input run first, so their messages are replaced here.
                    messages: { badInput: SCORE_COUNT_ERROR, stepMismatch: SCORE_COUNT_ERROR },
                    validate: value => validateGame({ name: 'x', description: '', 'score-count': value })['score-count'] ?? null
                }
            }
        });
        name.control.focus();
    }

    load();
    return () => {
        live = false;
        confirmation?.close('cancel');
        dropForm();
    };
}

/**
 * Build the Danger zone of a game.
 * @param {string} name the name of the game
 * @param {() => void} onDelete starts the deletion
 * @returns {HTMLElement} the section
 */
function dangerZone(name, onDelete) {
    return h('section', { class: 'danger-zone', 'aria-labelledby': 'game-danger-zone' },
        h('h2', { class: 'card__title', id: 'game-danger-zone' }, 'Danger zone'),
        h('p', {}, `Moves ${name} to the recycle bin with its scores and sharing tokens. You can restore it there for ${RECOVERY_DAYS} days.`),
        h('div', { class: 'danger-zone__actions' }, button('Delete game', onDelete, { kind: 'secondary', danger: true })));
}
