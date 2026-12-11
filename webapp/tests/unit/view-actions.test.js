import { describe, expect, it } from 'vitest';
import { attachViewActions, MORE_GLYPH_HREF, moreGlyph } from '../../src/js/view-actions.js';

/** A minimal element: children, attributes, `hidden`, and the tree calls the module uses. */
class FakeElement {
    constructor(doc, tag) {
        this.ownerDocument = doc;
        this.tagName = tag;
        this.children = [];
        this.attributes = new Map();
        this.parent = null;
        this.hidden = false;
    }

    get childElementCount() {
        return this.children.length;
    }

    append(...nodes) {
        for (const node of nodes) {
            node.parent?.children.splice(node.parent.children.indexOf(node), 1);
            node.parent = this;
            this.children.push(node);
        }
    }

    replaceChildren(...nodes) {
        for (const child of this.children) {
            child.parent = null;
        }
        this.children = [];
        this.append(...nodes);
    }

    remove() {
        if (this.parent) {
            this.parent.children.splice(this.parent.children.indexOf(this), 1);
            this.parent = null;
        }
    }

    setAttribute(name, value) {
        this.attributes.set(name, String(value));
    }

    getAttribute(name) {
        return this.attributes.has(name) ? this.attributes.get(name) : null;
    }
}

/** A document that creates fake elements. */
function fakeDocument() {
    const doc = {
        createElement: tag => new FakeElement(doc, tag),
        createElementNS: (namespace, tag) => Object.assign(new FakeElement(doc, tag), { namespace })
    };
    return doc;
}

/**
 * Build a top bar slot and a view's More button and menu.
 * @returns {{doc: object, slot: FakeElement, more: FakeElement, menu: FakeElement, closes: string[]}} the parts
 */
function parts() {
    const doc = fakeDocument();
    const slot = doc.createElement('div');
    slot.hidden = true;
    const closes = [];
    return { doc, slot, more: doc.createElement('button'), menu: doc.createElement('div'), closes };
}

describe('moreGlyph', () => {
    it('draws the vertical three-dot glyph from the local sprite, hidden from assistive technology', () => {
        const doc = fakeDocument();
        const svg = moreGlyph(doc);
        expect(MORE_GLYPH_HREF).toBe('img/icons.svg#icon-more-vertical');
        expect(svg.tagName).toBe('svg');
        expect(svg.namespace).toBe('http://www.w3.org/2000/svg');
        expect(svg.getAttribute('class')).toBe('icon');
        expect(svg.getAttribute('aria-hidden')).toBe('true');
        expect(svg.getAttribute('focusable')).toBe('false');
        expect(svg.children[0].tagName).toBe('use');
        expect(svg.children[0].getAttribute('href')).toBe(MORE_GLYPH_HREF);
    });
});

describe('attachViewActions', () => {
    it('fills the slot with the button and its menu, names both, and shows the slot', () => {
        const { slot, more, menu, closes } = parts();
        attachViewActions(slot, { more, menu, label: 'Snake actions', close: () => closes.push('close') });
        expect(slot.children).toEqual([more, menu]);
        expect(slot.hidden).toBe(false);
        expect(more.getAttribute('aria-label')).toBe('Snake actions');
        expect(menu.getAttribute('aria-label')).toBe('Snake actions');
        expect(more.children[0].children[0].getAttribute('href')).toBe(MORE_GLYPH_HREF);
    });

    it('renames the button and the menu', () => {
        const { slot, more, menu } = parts();
        const actions = attachViewActions(slot, { more, menu, label: 'Snake actions', close: () => {} });
        actions.setLabel('Pong actions');
        expect(more.getAttribute('aria-label')).toBe('Pong actions');
        expect(menu.getAttribute('aria-label')).toBe('Pong actions');
    });

    it('closes the menu, empties the slot, and hides it on destroy', () => {
        const { slot, more, menu, closes } = parts();
        const actions = attachViewActions(slot, { more, menu, label: 'Snake actions', close: () => closes.push('close') });
        actions.destroy();
        expect(closes).toEqual(['close']);
        expect(slot.children).toEqual([]);
        expect(slot.hidden).toBe(true);
        actions.destroy();
        expect(closes).toEqual(['close']);
    });

    it('keeps the slot shown while another view still holds actions in it', () => {
        const first = parts();
        const { slot } = first;
        const doc = first.doc;
        const older = attachViewActions(slot, { more: first.more, menu: first.menu, label: 'First', close: () => {} });
        const later = attachViewActions(slot, { more: doc.createElement('button'), menu: doc.createElement('div'), label: 'Second', close: () => {} });
        older.destroy();
        expect(slot.childElementCount).toBe(2);
        expect(slot.hidden).toBe(false);
        later.destroy();
        expect(slot.hidden).toBe(true);
    });

    it('rejects a missing slot', () => {
        const { more, menu } = parts();
        expect(() => attachViewActions(null, { more, menu, label: 'Snake actions', close: () => {} })).toThrow(TypeError);
    });
});
