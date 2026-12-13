/**
 * View actions: the three-dot button of a view's menu, in the top bar slot just before the account button at every width.
 *
 * A view hands its button and menu to the slot while it shows, and takes them out when it leaves.
 * The slot hides while it holds nothing. The vertical three-dot glyph comes from the local sprite,
 * so the vendored support.webapp copy stays unchanged; the shell builds its local glyphs here too.
 */

import { attachMenu } from '../vendor/design/js/menu.js';

const SVG = 'http://www.w3.org/2000/svg';

/** The local sprite, which holds the glyphs the vendored look lacks. */
const LOCAL_SPRITE = 'img/icons.svg';

/** The sprite reference of the three-dot glyph. */
export const MORE_GLYPH_HREF = `${LOCAL_SPRITE}#icon-more-vertical`;

/**
 * Build a decorative glyph of the local sprite, drawn like the icons of the look.
 * @param {Document} doc the page
 * @param {string} name the glyph name without the `icon-` prefix, such as `admin`
 * @returns {SVGSVGElement} the glyph
 */
export function localGlyph(doc, name) {
    const svg = doc.createElementNS(SVG, 'svg');
    svg.setAttribute('class', 'icon');
    svg.setAttribute('aria-hidden', 'true');
    svg.setAttribute('focusable', 'false');
    const use = doc.createElementNS(SVG, 'use');
    use.setAttribute('href', `${LOCAL_SPRITE}#icon-${name}`);
    svg.append(use);
    return svg;
}

/**
 * Build the decorative vertical three-dot glyph.
 * @param {Document} doc the page
 * @returns {SVGSVGElement} the glyph
 */
export function moreGlyph(doc) {
    return localGlyph(doc, 'more-vertical');
}

/**
 * Show the slot while it holds a button, and hide it while it is empty.
 * @param {HTMLElement} slot the top bar slot
 */
function syncSlot(slot) {
    slot.hidden = slot.childElementCount === 0;
}

/**
 * Keep a view's More button and menu in the top bar slot until the view leaves.
 * @param {HTMLElement} slot the top bar slot, `[data-view-actions]`
 * @param {object} options the view's parts
 * @param {HTMLButtonElement} options.more the button, which gets the three-dot glyph
 * @param {HTMLElement} options.menu the menu element
 * @param {string} options.label the accessible name of the button and the menu
 * @param {() => void} options.close closes the menu
 * @returns {{setLabel: (label: string) => void, destroy: () => void}} the controller
 * @throws {TypeError} when there is no slot
 */
export function attachViewActions(slot, { more, menu, label, close }) {
    if (!slot) {
        throw new TypeError('The view actions need the top bar slot.');
    }
    let attached = true;

    /**
     * Name the button and the menu.
     * @param {string} name the accessible name
     */
    function setLabel(name) {
        more.setAttribute('aria-label', name);
        menu.setAttribute('aria-label', name);
    }

    more.replaceChildren(moreGlyph(more.ownerDocument));
    setLabel(label);
    slot.append(more, menu);
    syncSlot(slot);
    return {
        setLabel,

        /** Close the menu and take the button and the menu out of the slot. */
        destroy() {
            if (!attached) {
                return;
            }
            attached = false;
            close();
            more.remove();
            menu.remove();
            syncSlot(slot);
        }
    };
}

/**
 * Build a view's three-dot menu from its items and put it in the top bar slot.
 * @param {Document} doc the page
 * @param {HTMLElement} slot the top bar slot, `[data-view-actions]`
 * @param {object} options the menu
 * @param {string} options.label the accessible name of the button and the menu, such as `Snake actions`
 * @param {Array<{label: string, href?: string, onSelect?: () => void, danger?: boolean, disabled?: boolean}>} options.items
 *   the items in display order: a link with `href`, or a button that calls `onSelect`
 * @returns {{setLabel: (label: string) => void, destroy: () => void}} the controller
 */
export function createViewMenu(doc, slot, { label, items }) {
    const id = `view-menu-${Math.random().toString(36).slice(2, 10)}`;
    const more = doc.createElement('button');
    more.type = 'button';
    more.className = 'icon-button';
    more.setAttribute('aria-haspopup', 'menu');
    more.setAttribute('aria-expanded', 'false');
    more.setAttribute('aria-controls', id);
    more.dataset.viewMenuButton = '';
    const menu = doc.createElement('div');
    menu.className = 'menu';
    menu.id = id;
    menu.setAttribute('popover', 'auto');
    const handlers = new Map();
    for (const item of items) {
        const element = doc.createElement(item.href ? 'a' : 'button');
        element.className = item.danger ? 'menu__item menu__item--danger' : 'menu__item';
        element.setAttribute('role', 'menuitem');
        if (item.href) {
            element.href = item.href;
        }
        else {
            element.type = 'button';
        }
        if (item.disabled) {
            element.setAttribute('aria-disabled', 'true');
        }
        element.textContent = item.label;
        handlers.set(element, item.onSelect);
        menu.append(element);
    }
    const controller = attachMenu(more, menu, {
        align: 'end',
        onSelect(element, event) {
            if (event.type === 'keydown' && element.matches('a[href]')) {
                element.click();
                return;
            }
            handlers.get(element)?.();
        }
    });
    const actions = attachViewActions(slot, { more, menu, label, close: () => controller.close() });
    return {
        setLabel: actions.setLabel,
        destroy() {
            actions.destroy();
            controller.destroy();
        }
    };
}
