/* Dashboard (`#/`): every active game, with a search by name. */

import { button, emptyState, errorBanner, h } from '../../vendor/design/js/dom-builders.js';
import { createAddBar, matchesGame } from './add-bar.js';

/**
 * Describe how many games there are.
 * @param {number} total the number of games
 * @param {boolean} searching whether a search narrowed the list
 * @returns {string} for example `3 games` or `1 game matches`
 */
function describeCount(total, searching) {
    if (searching) {
        return `${total} ${total === 1 ? 'game matches' : 'games match'}`;
    }
    return `${total} ${total === 1 ? 'game' : 'games'}`;
}

/**
 * Build the list of games.
 * @param {object[]} games the games
 * @returns {HTMLElement} the list
 */
function gameList(games) {
    return h('ul', { class: 'list row__list', role: 'list', 'aria-label': 'Games' }, games.map(game => h('li', { class: 'row', 'data-game-id': game.id },
        h('span', { class: 'row__main' },
            h('a', { href: `#/games/${encodeURIComponent(game.id)}` }, h('strong', {}, game.name)),
            game.description ? h('span', { class: 'row-meta' }, game.description) : null),
        h('span', { class: 'row__actions' }, h('span', { class: 'chip' }, `Top ${game['score-count']}`)))));
}

/**
 * Show the dashboard.
 * @param {{root: HTMLElement, api: Record<string, Function>}} context the view context
 * @returns {() => void} stops the pending search when the view is left
 */
export function showDashboard({ root, api, app, win }) {
    const title = h('h1', { class: 'view-header__title' }, 'Games');
    const count = h('p', { class: 'view-header__text', role: 'status' });
    const body = h('div', { 'data-games': '' });
    let sequence = 0;
    let query = '';
    const bar = createAddBar({ root, api, win, viewer: !app.user(), onSearch: text => {
        query = text;
        load();
    } });

    /** Load the games that match the search and show them. */
    async function load() {
        const mine = ++sequence;
        const searched = query;
        body.replaceChildren(h('p', { class: 'loading__status', role: 'status' }, 'Loading games…'));
        try {
            const games = (await api.listGames({ q: searched })).filter(game => matchesGame(game, searched));
            if (mine !== sequence) {
                return;
            }
            count.textContent = describeCount(games.length, searched !== '');
            bar.setCount(count.textContent);
            if (games.length > 0) {
                body.replaceChildren(gameList(games));
            }
            else if (searched) {
                body.replaceChildren(emptyState(`No game name contains “${searched}”. Try a shorter search.`, button('Clear search', () => {
                    bar.clear();
                }), { icon: 'search', title: 'No games match' }));
            }
            else {
                body.replaceChildren(emptyState('Games and their leaderboards will appear here.', null, { icon: 'lists', title: 'No games yet' }));
            }
        }
        catch (error) {
            if (mine !== sequence) {
                return;
            }
            count.textContent = '';
            body.replaceChildren(errorBanner(error.status === 0 ? 'The server cannot be reached. Check your connection and try again.' : 'The games could not be loaded. Try again.',
                button('Retry', load, { kind: 'quiet' })));
        }
    }

    root.replaceChildren(
        h('header', { class: 'view-header' }, title, count),
        body);
    load();
    return () => {
        bar.destroy();
        sequence++;
    };
}
