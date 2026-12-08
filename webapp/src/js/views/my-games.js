/* My games (`#/my-games`): the games the signed-in user owns. */

import { emptyState, h } from '../../vendor/design/js/dom-builders.js';
import { loadFailure, loading, signInNotice, viewHeader } from './common.js';

/**
 * Show the games of the signed-in user.
 * @param {{root: HTMLElement, api: Record<string, Function>, app: {user: () => object | null}}} context the view context
 * @returns {(() => void) | undefined} drops the answers that are still pending when the view is left
 */
export function showMyGames(context) {
    const { root, api, app } = context;
    if (!app.user()) {
        root.replaceChildren(signInNotice(context, 'Sign in to see your games', 'Sign in to see the games you own and their leaderboards.'));
        return undefined;
    }
    let live = true;

    /** Load the games and show them. */
    async function load() {
        root.replaceChildren(viewHeader('My games'), loading('Loading your games…'));
        try {
            const games = await api.listGames({ 'owner-id': 'me' });
            if (!live) {
                return;
            }
            if (games.length === 0) {
                root.replaceChildren(viewHeader('My games'), emptyState('Games you create get a leaderboard and sharing links.', null, { icon: 'lists', title: 'You have no games yet' }));
                return;
            }
            const rows = games.map(game => h('li', { class: 'row', 'data-game-id': game.id },
                h('span', { class: 'row__main' },
                    h('a', { href: `#/games/${encodeURIComponent(game.id)}` }, h('strong', {}, game.name)),
                    h('span', { class: 'row-meta' }, [game.description, `Top ${game['score-count']}`].filter(Boolean).join(' · ')))));
            root.replaceChildren(viewHeader('My games', `${games.length} ${games.length === 1 ? 'game' : 'games'}`),
                h('ul', { class: 'list row__list', role: 'list', 'aria-label': 'My games' }, rows));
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
    };
}
