/* My games (`#/my-games`): the games the signed-in user owns. */

import { emptyState, h } from '../../vendor/design/js/dom-builders.js';
import { createIcon } from '../../vendor/design/js/icon.js';
import { loadFailure, loading, show, signInNotice, viewHeader } from './common.js';

/** The width from which the shell shows the wide layout; the New game button is a header action there and a floating button below. */
const WIDE = '(min-width: 64rem)';

/**
 * Show the games of the signed-in user.
 * @param {{root: HTMLElement, api: Record<string, Function>, app: {user: () => object | null}}} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showMyGames(context) {
    const { root, api, app, win } = context;
    const doc = root.ownerDocument;
    if (!app.user()) {
        root.replaceChildren(signInNotice(context, 'Sign in to see your games', 'Sign in to see the games you own and their leaderboards.'));
        return undefined;
    }
    let live = true;
    const wide = win.matchMedia(WIDE);
    const create = h('div', { class: 'form__actions' }, h('a', { class: 'button', href: '#/games/new' }, 'New game'));
    const fab = h('a', { class: 'fab', href: '#/games/new', 'aria-label': 'New game' }, createIcon(doc, 'plus'));
    const placeNewGame = () => {
        create.hidden = !wide.matches;
        fab.hidden = wide.matches;
    };
    wide.addEventListener('change', placeNewGame);
    placeNewGame();
    const overlays = doc.querySelector('.app__overlays');

    /** Load the games and show them. */
    async function load() {
        root.replaceChildren(viewHeader('My games'), loading('Loading your games…'));
        try {
            const games = await api.listGames({ 'owner-id': 'me' });
            if (!live) {
                return;
            }
            if (games.length === 0) {
                root.replaceChildren(viewHeader('My games'), emptyState('Games you create get a leaderboard and sharing links.', h('a', { class: 'button', href: '#/games/new' }, 'Create a game'), { icon: 'lists', title: 'You have no games yet' }));
                return;
            }
            const rows = games.map(game => h('li', { class: 'row', 'data-game-id': game.id },
                h('span', { class: 'row__main' },
                    h('a', { href: `#/games/${encodeURIComponent(game.id)}` }, h('strong', {}, game.name)),
                    h('span', { class: 'row-meta' }, [game.description, `Top ${game['score-count']}`].filter(Boolean).join(' · '))),
                h('span', { class: 'row__actions' },
                    h('a', { class: 'button button--secondary button--small', href: `#/games/${encodeURIComponent(game.id)}/edit` }, 'Edit'),
                    h('a', { class: 'button button--secondary button--small', href: `#/games/${encodeURIComponent(game.id)}/tokens` }, 'Tokens'))));
            show(root, viewHeader('My games', `${games.length} ${games.length === 1 ? 'game' : 'games'}`),
                create,
                h('ul', { class: 'list row__list', role: 'list', 'aria-label': 'My games' }, rows));
            overlays?.append(fab);
            placeNewGame();
        }
        catch (error) {
            if (live) {
                root.replaceChildren(viewHeader('My games'), loadFailure('Your games', error, load));
            }
        }
    }

    load();
    return () => {
        live = false;
        wide.removeEventListener('change', placeNewGame);
        fab.remove();
    };
}
