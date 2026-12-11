/* My games (`#/my-games`): the games the signed-in user owns. */

import { emptyState, h } from '../../vendor/design/js/dom-builders.js';
import { createAddBar, matchesGame } from './add-bar.js';
import { loadFailure, loading, signInNotice, viewHeader } from './common.js';

/** Show and filter the games owned by the signed-in user. */
export function showMyGames(context) {
    const { root, api, app, win } = context;
    if (!app.user()) {
        root.replaceChildren(signInNotice(context, 'Sign in to see your games', 'Sign in to see the games you own and their leaderboards.'));
        return undefined;
    }
    let sequence = 0;
    let query = '';
    const bar = createAddBar({ root, api, win, viewer: false, onSearch: text => {
        query = text;
        load();
    } });

    async function load() {
        const current = ++sequence;
        const searched = query;
        root.replaceChildren(viewHeader('My games'), loading('Loading your games…'));
        try {
            const games = (await api.listGames({ 'owner-id': 'me', q: searched })).filter(game => matchesGame(game, searched));
            if (current !== sequence) {
                return;
            }
            const count = `${games.length} ${games.length === 1 ? 'game' : 'games'}${searched ? (games.length === 1 ? ' matches' : ' match') : ''}`;
            bar.setCount(count);
            if (games.length === 0) {
                root.replaceChildren(viewHeader('My games', count), searched
                    ? emptyState(`No game name contains “${searched}”. Try a shorter search.`, null, { icon: 'search', title: 'No games match' })
                    : emptyState('Games you create get a leaderboard and sharing links.', null, { icon: 'lists', title: 'You have no games yet' }));
                return;
            }
            const rows = games.map(game => h('li', { class: 'row', 'data-game-id': game.id },
                h('span', { class: 'row__main' },
                    h('a', { href: `#/games/${encodeURIComponent(game.id)}` }, h('strong', {}, game.name)),
                    h('span', { class: 'row-meta' }, [game.description, `Top ${game['score-count']}`].filter(Boolean).join(' · '))),
                h('span', { class: 'row__actions' },
                    h('a', { class: 'button button--secondary button--small', href: `#/games/${encodeURIComponent(game.id)}/edit` }, 'Edit'),
                    h('a', { class: 'button button--secondary button--small', href: `#/games/${encodeURIComponent(game.id)}/tokens` }, 'Tokens'))));
            root.replaceChildren(viewHeader('My games', count), h('ul', { class: 'list row__list', role: 'list', 'aria-label': 'My games' }, rows));
        }
        catch (error) {
            if (current === sequence) {
                root.replaceChildren(viewHeader('My games'), loadFailure('Your games', error, load));
            }
        }
    }
    load();
    return () => {
        ++sequence;
        bar.destroy();
    };
}
