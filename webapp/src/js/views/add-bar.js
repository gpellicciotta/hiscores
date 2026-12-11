/* Shared bottom search and add control for the game lists. */

import { h } from '../../vendor/design/js/dom-builders.js';
import { createIcon } from '../../vendor/design/js/icon.js';

const SEARCH_DELAY_MS = 250;

/** Match game names against the trimmed search text. */
export function matchesGame(game, text) {
    return game.name.toLowerCase().includes(text.trim().toLowerCase());
}

/** Explain why a name cannot be added, or return an empty string. */
export function addReason(text, taken) {
    const name = text.trim();
    if (!name) {
        return 'Enter a game name.';
    }
    return taken ? 'A game with this name already exists.' : '';
}

/** Resolve the keys handled by the bar, leaving input method composition alone. */
export function keyAction(key, viewer, composing) {
    if (composing) {
        return '';
    }
    return key === 'Escape' ? 'clear' : (key === 'Enter' ? (viewer ? 'search' : 'add') : '');
}

/** Create the shell action bar and clean up its asynchronous work on navigation. */
export function createAddBar({ root, api, win, viewer, onSearch }) {
    const doc = root.ownerDocument;
    const label = viewer ? 'Search games' : 'Search or add a game';
    const input = h('input', { class: 'field__control', id: 'game-add-search', type: 'search', placeholder: label, autocomplete: 'off', maxlength: '100', 'aria-describedby': 'game-add-info' });
    const add = h('button', { class: 'button', type: 'submit', disabled: true }, createIcon(doc, 'plus'), h('span', { class: 'add-bar__label' }, 'Add'));
    const info = h('p', { class: 'info-line__text', id: 'game-add-info', role: 'status' });
    const retry = h('button', { class: 'button button--quiet info-line__reset', type: 'button', hidden: true }, 'Retry');
    const reset = h('button', { class: 'button button--quiet info-line__reset', type: 'button', hidden: true }, 'Reset');
    const form = h('form', { class: 'add-bar', role: 'search', 'aria-label': label },
        h('div', { class: 'field add-bar__field' }, h('label', { class: 'field__label visually-hidden', for: 'game-add-search' }, label), input),
        viewer ? null : add);
    const element = h('div', { class: 'app__action-bar' }, h('div', { class: 'add-block' }, form, h('div', { class: 'info-line' }, info, retry, reset)));
    doc.body.append(element);
    let timer = null;
    let sequence = 0;
    let live = true;
    let busy = false;
    let pendingAdd = false;
    let retryAction = null;
    let reason = viewer ? '' : addReason('', false);
    let count = '';

    function render() {
        add.disabled = busy || Boolean(reason);
        info.textContent = reason || count;
        retry.hidden = retryAction === null;
        reset.hidden = !input.value;
        reset.disabled = busy;
    }

    /** Search the visible list and check the name against all games. */
    async function search() {
        clearTimeout(timer);
        timer = null;
        const current = ++sequence;
        const text = input.value.trim();
        retryAction = null;
        onSearch(text);
        if (viewer || !text) {
            reason = viewer ? '' : addReason(text, false);
            render();
            return;
        }
        reason = 'Checking the game name…';
        render();
        try {
            const result = await api.checkGameName(text);
            if (live && current === sequence) {
                reason = addReason(text, result.available !== true);
                render();
                if (pendingAdd && !reason) {
                    pendingAdd = false;
                    submit();
                }
            }
        }
        catch {
            if (live && current === sequence) {
                reason = 'Could not check the game name. Try again.';
                retryAction = 'search';
                render();
            }
        }
    }

    function clear() {
        pendingAdd = false;
        input.value = '';
        search();
        input.focus();
    }

    async function submit() {
        if (viewer || busy || reason) {
            return;
        }
        busy = true;
        retryAction = null;
        input.disabled = true;
        render();
        try {
            const game = await api.createGame({ name: input.value.trim() });
            if (live) {
                win.location.hash = `#/games/${encodeURIComponent(game.id)}/edit`;
            }
        }
        catch (error) {
            if (live) {
                reason = error.code === 'duplicate-game-name' ? 'A game with this name already exists.' : 'The game could not be created. Try again.';
                retryAction = error.code === 'duplicate-game-name' ? null : 'submit';
            }
        }
        finally {
            busy = false;
            if (live) {
                input.disabled = false;
                render();
                input.focus();
            }
        }
    }

    input.addEventListener('input', () => {
        pendingAdd = false;
        retryAction = null;
        ++sequence;
        reason = viewer ? '' : (input.value.trim() ? 'Checking the game name…' : addReason('', false));
        render();
        clearTimeout(timer);
        timer = setTimeout(search, SEARCH_DELAY_MS);
    });
    input.addEventListener('keydown', event => {
        const action = keyAction(event.key, viewer, event.isComposing);
        if (action) {
            event.preventDefault();
            if (action === 'clear') {
                clear();
            }
            else if (action === 'search') {
                search();
            }
            else {
                if (reason && input.value.trim() && !busy) {
                    pendingAdd = true;
                    search();
                }
                else {
                    submit();
                }
            }
        }
    });
    form.addEventListener('submit', event => {
        event.preventDefault();
        submit();
    });
    reset.addEventListener('click', clear);
    retry.addEventListener('click', () => {
        if (retryAction === 'search') {
            search();
        }
        else if (retryAction === 'submit') {
            reason = '';
            submit();
        }
    });
    render();
    return {
        input,
        clear,
        setCount(text) {
            count = text;
            render();
        },
        destroy() {
            live = false;
            ++sequence;
            clearTimeout(timer);
            element.remove();
        }
    };
}
