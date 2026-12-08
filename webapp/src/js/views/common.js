/* Parts shared by the views: the view header, banners, and the notices for sign-in, loading, and failures. */

import { confirmDialog } from '../../vendor/design/js/dialog.js';
import { button, emptyState, errorBanner, h } from '../../vendor/design/js/dom-builders.js';
import { createField } from '../../vendor/design/js/field.js';
import { createIcon } from '../../vendor/design/js/icon.js';

const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';

/**
 * Replace the children of a parent, skipping the optional ones that are null, undefined, or false.
 * @param {ParentNode} parent the parent
 * @param {...(Node | null | undefined | false)} children the new children
 */
export function show(parent, ...children) {
    parent.replaceChildren(...children.filter(child => child !== null && child !== undefined && child !== false));
}

/**
 * Build the markup of a form field; `attachForm` attaches its behavior.
 * @param {Document} doc the page
 * @param {object} options the `createField` options
 * @returns {{element: HTMLElement, control: HTMLInputElement | HTMLTextAreaElement}} the field
 */
export function fieldMarkup(doc, options) {
    const field = createField(doc, options);
    field.destroy();
    return { element: field.element, control: field.control };
}

/**
 * Build the header of a view.
 * @param {string} title the title, the level 1 heading
 * @param {string} [text] the line below it
 * @returns {HTMLElement} the header
 */
export function viewHeader(title, text = '') {
    return h('header', { class: 'view-header' },
        h('h1', { class: 'view-header__title' }, title),
        text ? h('p', { class: 'view-header__text' }, text) : null);
}

/**
 * Build a banner that is not an error.
 * @param {Document} doc the page
 * @param {'success' | 'info' | 'warning' | 'danger'} kind the kind
 * @param {unknown} text the text or nodes
 * @param {HTMLElement | null} [action] a button or link at the end
 * @returns {HTMLElement} the banner, announced when it appears
 */
export function banner(doc, kind, text, action = null) {
    const icons = { success: 'check', info: 'note', warning: 'alert', danger: 'alert' };
    return h('div', { class: kind === 'info' ? 'banner' : `banner banner--${kind}`, role: kind === 'danger' ? 'alert' : 'status' },
        createIcon(doc, icons[kind]),
        h('p', { class: 'banner__text' }, text),
        action);
}

/**
 * Build the notice of a view that needs a signed-in user.
 * @param {{app: {startSignIn: (returnTo: string) => void}, win: Window}} context the view context
 * @param {string} title the title
 * @param {string} text what signing in gives
 * @returns {HTMLElement} the notice with a Sign in button
 */
export function signInNotice({ app, win }, title, text) {
    return emptyState(text, button('Sign in', () => app.startSignIn(win.location.hash || '#/'), { kind: 'primary' }), { icon: 'user', title, headingLevel: 1 });
}

/**
 * Build the banner of a failed load, with a Retry button.
 * @param {string} what what failed to load, such as `The scores`
 * @param {{status: number}} error the API error
 * @param {() => void} retry loads again
 * @returns {HTMLElement} the banner
 */
export function loadFailure(what, error, retry) {
    return errorBanner(error.status === 0 ? OFFLINE_TEXT : `${what} could not be loaded. Try again.`, button('Retry', retry, { kind: 'quiet' }));
}

/**
 * Build the status line of a pending load.
 * @param {string} text what is loading, such as `Loading scores…`
 * @returns {HTMLElement} the line
 */
export function loading(text) {
    return h('p', { class: 'loading__status', role: 'status' }, text);
}

/**
 * Build the notice for a game that does not exist.
 * @returns {HTMLElement[]} the header and the notice
 */
export function gameNotFound() {
    return [
        viewHeader('Game not found'),
        emptyState('It may have been moved to the recycle bin by its owner.', h('a', { class: 'button', href: '#/' }, 'All games'), { icon: 'alert', title: 'This game does not exist', headingLevel: 2 })
    ];
}

/**
 * Tell whether an error says that a game is unknown.
 * @param {{status: number}} error the API error
 * @returns {boolean} true for `404` and for a malformed identifier
 */
export function isUnknownGame(error) {
    return error.status === 404 || error.status === 400;
}

/**
 * Ask for a confirmation in a modal dialog.
 * @param {Document} doc the page
 * @param {{title: string, text: string, keep: string, confirm: string, opener?: HTMLElement, onOpen?: (dialog: HTMLDialogElement) => void}} options the texts of the dialog, and a callback that receives the dialog
 * @returns {Promise<boolean>} true when the user confirms; false for the other button and for Escape
 */
export async function ask(doc, { title, text, keep, confirm, opener, onOpen }) {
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
