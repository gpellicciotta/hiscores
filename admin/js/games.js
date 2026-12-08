/* The Games screen of the Admin Console: every game of every owner, with a side panel for its facts, sharing tokens, and permanent delete. */

import { formatTimestamp } from '../vendor/design/js/admin-overview.js';
import { attachDataLoader } from '../vendor/design/js/data-loader.js';
import { createDomBuilders } from '../vendor/design/js/dom-builders.js';
import { createIcon } from '../vendor/design/js/icon.js';
import { attachTableState } from '../vendor/design/js/table-state.js';

const SIZES = [20, 50, 100];
const NOUN = ['game', 'games'];
let instances = 0;

/**
 * Keep the games whose name or owner name contains the text, or whose id is the text.
 * @param {Array<Record<string, unknown>>} games the loaded games
 * @param {string} text the filter text; an empty one keeps every game
 * @returns {Array<Record<string, unknown>>} the matching games, in their order
 */
export function filterGames(games, text) {
    const needle = String(text ?? '').trim().toLowerCase();
    if (!needle) {
        return games;
    }
    return games.filter(game => `${game.name ?? ''} ${game['owner-name'] ?? ''}`.toLowerCase().includes(needle) || String(game.id) === needle);
}

/**
 * Say when an add-score token was last used.
 * @param {Record<string, unknown>} token the add-score token
 * @returns {string} `Never used` or `Last used` with the time
 */
export function tokenUse(token) {
    const last = token?.['last-activity-time'];
    return last ? `Last used ${formatTimestamp(last)}` : 'Never used';
}

/**
 * Describe a failure for a banner.
 * @param {unknown} error the failure
 * @returns {string} its message
 */
function messageOf(error) {
    return error?.message?.trim() || 'Unknown error';
}

/**
 * Attach the Games screen to a container.
 * @param {HTMLElement} root the container
 * @param {object} options the options
 * @param {{fetchGames: Function, fetchAddScoreTokens: Function, deleteGame: Function}} options.adapter the data adapter
 * @param {{dom?: object, openPanel: Function, closePanel: Function, signIn?: Function}} options.context the console context, which owns the side panel
 * @param {AbortSignal} [options.signal] ends the screen
 * @returns {{refresh: Function, dispose: Function}} the controller
 */
export function attachAdminGames(root, { adapter, context, signal }) {
    const doc = root.ownerDocument;
    const view = doc.defaultView;
    const dom = context.dom ?? createDomBuilders(doc);
    const seed = (instances += 1);
    const state = { games: null, envelope: null, selected: null, panelRun: 0, panelDom: null, destroyed: false };

    const filterInput = dom.h('input', {
        class: 'field__control',
        type: 'search',
        placeholder: 'Game or owner name',
        autocorrect: 'off',
        autocapitalize: 'none',
        spellcheck: 'false',
        id: `admin-games-q-${seed}`,
        'data-table-state-filter': 'q',
        'data-admin-games-filter': 'q'
    });
    const sizeSelect = dom.select(SIZES.map(size => [String(size), String(size)]), String(SIZES[0]), {
        id: `admin-games-size-${seed}`,
        'data-table-state-size': '',
        'data-admin-games-size': ''
    });
    const field = (id, label, control) => dom.h('div', { class: 'field' }, dom.h('label', { class: 'field__label', for: id }, label), control);
    const toolbar = dom.h('search', { class: 'toolbar', 'aria-label': 'Filter games', 'data-admin-games-toolbar': '' },
        field(`admin-games-q-${seed}`, 'Filter games', filterInput),
        field(`admin-games-size-${seed}`, 'Page size', sizeSelect));
    const body = dom.h('div', { 'data-admin-games-body': '' });
    root.setAttribute('data-admin-games', '');
    dom.setChildren(root, toolbar, body);

    const tableState = attachTableState(toolbar, {
        document: doc,
        window: view,
        dom,
        mode: 'server',
        sizes: SIZES,
        defaultSize: SIZES[0],
        filters: { q: { default: '', trim: true } },
        onChange: (_snapshot, reason) => {
            if (state.destroyed) {
                return;
            }
            if (reason === 'size') {
                refresh({ direction: 'first' });
                return;
            }
            render();
        },
        onPage: ({ direction }) => {
            if (!state.destroyed) {
                refresh({ direction });
            }
        }
    });
    const loader = attachDataLoader(body, {
        document: doc,
        dom,
        what: 'Games',
        onSignIn: context.signIn
    });

    /** Close the side panel and release what it built. */
    function closeDetails() {
        state.panelRun += 1;
        const opener = state.selected;
        state.selected = null;
        state.panelDom?.destroy();
        state.panelDom = null;
        context.closePanel();
        render();
        if (opener !== null) {
            body.querySelector(`[data-admin-games-details="${opener}"]`)?.focus();
        }
    }

    /**
     * Build the Sharing tokens section content for a game, loading its add-score tokens.
     * @param {object} pDom the builders of the open panel
     * @param {Record<string, unknown>} game the game
     * @param {HTMLElement} slot the element that receives the list
     * @param {number} run the panel run, so a late answer for a closed panel is dropped
     */
    async function loadTokens(pDom, game, slot, run) {
        pDom.setChildren(slot, pDom.statusLine('Loading sharing tokens…'));
        let tokens;
        try {
            tokens = await adapter.fetchAddScoreTokens(game.id);
        }
        catch (error) {
            if (!state.destroyed && run === state.panelRun) {
                pDom.setChildren(slot, pDom.errorBanner(`The sharing tokens could not be loaded: ${messageOf(error)}.`,
                    pDom.button('Retry', () => loadTokens(pDom, game, slot, run), { icon: 'refresh', 'data-admin-games-action': 'retry-tokens' })));
            }
            return;
        }
        if (state.destroyed || run !== state.panelRun) {
            return;
        }
        pDom.setChildren(slot, tokens.length === 0
            ? pDom.h('p', { 'data-admin-games-tokens': 'none' }, 'This game has no sharing tokens.')
            : pDom.facts(tokens.map(token => [`Token ${token.id}`, token['expiry-time'] ? `${tokenUse(token)}, expires ${formatTimestamp(token['expiry-time'])}` : tokenUse(token)]), true));
    }

    /**
     * Open the side panel for a game.
     * @param {Record<string, unknown>} game the game
     */
    function openDetails(game) {
        state.panelDom?.destroy();
        const pDom = createDomBuilders(doc);
        state.panelDom = pDom;
        state.panelRun += 1;
        const run = state.panelRun;
        state.selected = String(game.id);
        render();

        const titleId = `admin-games-panel-title-${seed}`;
        const titleEl = pDom.h('h2', { class: 'detail-panel__title', id: titleId, tabindex: '-1', 'data-admin-games-panel-title': '' }, String(game.name));
        const section = (key, heading, ...content) => pDom.h('section', {
            class: key === 'danger' ? 'detail-panel__section detail-panel__danger' : 'detail-panel__section',
            'aria-labelledby': `admin-games-${seed}-${key}`,
            'data-admin-games-section': key
        }, pDom.h('h3', { id: `admin-games-${seed}-${key}` }, heading), ...content);

        const tokenSlot = pDom.h('div', { 'data-admin-games-tokens': '' });
        const banner = pDom.h('div', { class: 'app__slot', 'data-admin-games-banner': 'danger' });
        const trigger = pDom.button('Delete permanently', null, { kind: 'secondary', danger: true, 'data-admin-games-action': 'delete' });
        const confirm = pDom.inlineConfirm(trigger, {
            label: 'Confirm permanent deletion',
            text: `Delete ${game.name} permanently? This cannot be undone.`,
            confirmLabel: 'Delete permanently',
            cancelLabel: 'Keep',
            onConfirm: async () => {
                pDom.setChildren(banner);
                try {
                    await adapter.deleteGame(game.id);
                }
                catch (error) {
                    if (!state.destroyed && run === state.panelRun) {
                        pDom.setChildren(banner, pDom.errorBanner(`The game was not deleted: ${messageOf(error)}.`));
                    }
                    return;
                }
                if (!state.destroyed) {
                    closeDetails();
                    refresh({ quiet: true });
                }
            }
        });
        const panel = pDom.h('div', { class: 'detail-panel', 'data-admin-games-panel': '' },
            pDom.h('header', { class: 'detail-panel__header' },
                titleEl,
                pDom.h('button', { class: 'icon-button', type: 'button', 'aria-label': 'Close game details', 'data-admin-games-action': 'close', onclick: closeDetails }, createIcon(doc, 'close'))),
            pDom.h('div', { class: 'detail-panel__body' },
                section('facts', 'Facts', pDom.facts([
                    ['ID', String(game.id)],
                    ['Owner', game['owner-name'] ?? '—'],
                    ['Score count', String(game['score-count'] ?? 0)],
                    ['Created', formatTimestamp(game['creation-time'])],
                    ['Last updated', formatTimestamp(game['last-update-time'])]
                ], true)),
                section('tokens', 'Sharing tokens', tokenSlot,
                    pDom.h('div', { class: 'detail-panel__actions' }, pDom.h('a', { class: 'button button--secondary', href: '#/tokens' }, 'Manage in Tokens'))),
                section('danger', 'Danger zone', banner,
                    pDom.h('div', { class: 'detail-panel__actions' },
                        pDom.h('p', null, 'Owners move a game to their recycle bin instead. Delete permanently removes the game with its scores and sharing tokens at once.'),
                        confirm))));
        context.openPanel(panel, { labelledBy: titleId, focus: titleEl });
        loadTokens(pDom, game, tokenSlot, run);
    }

    /**
     * Build the table and its pager from the loaded games.
     * @returns {HTMLElement[]} the children of the body
     */
    function buildView() {
        const all = state.games ?? [];
        if (all.length === 0) {
            return [dom.emptyState('There are no games yet.', null, { 'data-admin-games-empty': 'none' })];
        }
        const shown = filterGames(all, tableState.getState().filters.q);
        if (shown.length === 0) {
            return [dom.emptyState('No game or owner name matches this filter.',
                dom.button('Clear filter', () => tableState.resetFilters(), { kind: 'quiet', 'data-admin-games-action': 'clear-filter' }),
                { 'data-admin-games-empty': 'filtered' })];
        }
        const rows = shown.map(game => dom.h('tr', { 'data-admin-games-row': '', 'data-game-id': String(game.id), 'aria-selected': state.selected === String(game.id) ? 'true' : null },
            dom.h('td', { class: 'table__numeric' }, String(game.id)),
            dom.h('th', { scope: 'row' }, dom.h('a', { href: `/#/games/${encodeURIComponent(game.id)}` }, String(game.name))),
            dom.h('td', null, game['owner-name'] ?? '—'),
            dom.h('td', { class: 'table__numeric' }, String(game['score-count'] ?? 0)),
            dom.h('td', null, formatTimestamp(game['creation-time'])),
            dom.h('td', null, dom.button(['Details', dom.h('span', { class: 'visually-hidden' }, ` of ${game.name}`)], () => openDetails(game),
                { small: true, 'data-admin-games-details': String(game.id) }))));
        const table = dom.dataTable(`All games, ${tableState.getState().size} per page`,
            [{ label: 'ID', numeric: true }, 'Name', 'Owner', { label: 'Score count', numeric: true }, 'Created', 'Details'], rows, { 'data-admin-games-table': '' });
        const pager = tableState.createPager({ envelope: state.envelope, shown: shown.length, noun: NOUN, label: 'Game pages', onPage: ({ direction }) => refresh({ direction }) });
        return [table, pager];
    }

    /** Draw the loaded games again, without a request. */
    function render() {
        if (!state.destroyed && state.games !== null) {
            dom.setChildren(body, buildView());
        }
    }

    /**
     * Load a page of games and draw it.
     * @param {{quiet?: boolean, direction?: string}} [call] `quiet` keeps the table while it reloads; `direction` names the page
     * @returns {Promise<boolean>} whether the games were drawn
     */
    function refresh({ quiet = false, direction } = {}) {
        if (state.destroyed) {
            return Promise.resolve(false);
        }
        const way = direction ?? (state.envelope ? 'current' : 'first');
        const params = tableState.serverParams(way);
        return loader.load({
            quiet,
            fetcher: ({ signal: loading }) => adapter.fetchGames({ signal: loading, params, direction: way }),
            render: raw => {
                state.games = Array.isArray(raw) ? raw : (raw?.elements ?? []);
                state.envelope = Array.isArray(raw) ? null : raw;
                if (state.envelope) {
                    tableState.applyEnvelope(way, state.envelope, params);
                }
                return buildView();
            }
        });
    }

    /** End the screen: stop loading and close the panel. */
    function dispose() {
        if (state.destroyed) {
            return;
        }
        state.destroyed = true;
        loader.destroy();
        tableState.destroy();
        state.panelDom?.destroy();
        signal?.removeEventListener('abort', dispose);
    }

    signal?.addEventListener('abort', dispose, { once: true });
    refresh();
    return { refresh, dispose };
}

/**
 * Build the descriptor of the Games screen for the console frame.
 * @param {object} options the options
 * @param {{fetchGames: Function, fetchAddScoreTokens: Function, deleteGame: Function}} options.adapter the data adapter
 * @param {string} [options.name] the route name
 * @param {string} [options.title] the title
 * @param {string} [options.icon] the icon
 * @returns {{name: string, title: string, icon: string, mount: Function}} the screen
 */
export function createGamesScreen({ adapter, name = 'games', title = 'Games', icon = 'lists' }) {
    return {
        name,
        title,
        icon,
        mount: (view, context) => attachAdminGames(view, { adapter, context, signal: context.screenSignal })
    };
}
