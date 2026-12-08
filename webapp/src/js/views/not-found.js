/* Fallback view for a route without a screen. */

import { createIcon } from '../../vendor/design/js/icon.js';
import { h } from '../../vendor/design/js/dom-builders.js';

/**
 * Show the not-found notice.
 * @param {{root: HTMLElement}} context the view context
 */
export function showNotFound({ root }) {
    root.replaceChildren(h('div', { class: 'empty-state' },
        createIcon(root.ownerDocument, 'alert', { size: 'lg' }),
        h('h1', { class: 'empty-state__title' }, 'Page not found'),
        h('p', { class: 'empty-state__text' }, 'This address has no screen in Hiscores.'),
        h('div', { class: 'empty-state__actions' }, h('a', { class: 'button', href: '#/' }, 'Back to games'))));
}
