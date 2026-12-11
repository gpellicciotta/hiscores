/* Leaderboard (`#/games/{{game-id}}`): the ranked top scores of a game, with a choice of how many to show. */

import { dataTable, emptyState, h } from '../../vendor/design/js/dom-builders.js';
import { createIcon } from '../../vendor/design/js/icon.js';
import { canManageGame, formatDate, formatScore } from '../format.js';
import { ask, gameNotFound, isUnknownGame, loadFailure, loading, show, viewHeader } from './common.js';

const SIZES = [10, 25, 100];

/**
 * List the sizes the Show list offers: the usual ones below the size of the game, then the size itself.
 * @param {number} scoreCount the number of scores the game keeps
 * @returns {number[]} the sizes, smallest first
 */
export function sizesFor(scoreCount) {
    return [...SIZES.filter(size => size < scoreCount), scoreCount];
}

/** Whether the user may delete this score in the leaderboard. */
export function canDeleteScore(user, score) {
    return Boolean(user && (user.realms?.includes('admin') || (score['player-id'] != null && user.id === score['player-id'])));
}

/** Return the actions available to the user. */
export function leaderboardActions(user, game, setSize = () => {}) {
    const base = `#/games/${encodeURIComponent(game.id)}`;
    const items = canManageGame(user, game) ? [
        { label: 'Edit game', href: `${base}/edit` },
        { label: 'Sharing tokens', href: `${base}/tokens` },
        { label: 'Add score', href: `${base}/add-score` }
    ] : [];
    return [...items, ...sizesFor(game['score-count']).map(size => ({ label: `Show top ${size}`, onSelect: () => setSize(size) }))];
}

/**
 * Build the table of ranked scores.
 * @param {string} gameName the name of the game
 * @param {object[]} scores the scores, best first
 * @returns {HTMLElement} the table in its frame
 */
function scoreTable(gameName, scores, user, remove) {
    const columns = [{ label: 'Rank', numeric: true }, 'Player', { label: 'Score', numeric: true }, 'Achieved', ...(user ? ['Actions'] : [])];
    const rows = scores.map(score => h('tr', { 'data-score-id': score.id },
        h('td', { class: 'table__numeric' }, String(score.rank)),
        h('td', {}, score['player-name']),
        h('td', { class: 'table__numeric' }, formatScore(score.score)),
        h('td', {}, formatDate(score['achievement-time'])),
        user ? h('td', {}, canDeleteScore(user, score) ? h('button', { type: 'button', class: 'icon-button', 'aria-label': `Delete score for ${score['player-name']}`, onclick: () => remove(score) }, createIcon(document, 'bin')) : null) : null));
    return dataTable(`${gameName} leaderboard`, columns, rows);
}

/**
 * Show the leaderboard of a game.
 * @param {{root: HTMLElement, params: Record<string, string>, api: Record<string, Function>, app: {user: () => object | null}}} context the view context
 * @returns {() => void} drops the answers that are still pending when the view is left
 */
export function showLeaderboard({ root, params, api, app, toaster, viewActions, win }) {
    const id = params['game-id'];
    let sequence = 0;
    let selectedSize;

    /** Load the game, then its scores, and show them. */
    async function loadGame() {
        const mine = ++sequence;
        root.replaceChildren(viewHeader('Leaderboard'), loading('Loading the leaderboard…'));
        let game;
        try {
            game = await api.getGame(id);
        }
        catch (error) {
            if (mine === sequence) {
                root.replaceChildren(...(isUnknownGame(error) ? gameNotFound() : [viewHeader('Leaderboard'), loadFailure('The game', error, loadGame)]));
            }
            return;
        }
        if (mine !== sequence) {
            return;
        }
        showGame(game);
    }

    /**
     * Show a loaded game with its scores.
     * @param {object} game the game
     */
    function showGame(game) {
        const manage = canManageGame(app.user(), game);
        const details = [`Top ${game['score-count']}`, game.description, game['owner-name'] ? `by ${game['owner-name']}` : null].filter(Boolean).join(' · ');
        const body = h('div', { 'data-scores': '' });
        selectedSize = game['score-count'];
        viewActions({ label: `${game.name} actions`, items: leaderboardActions(app.user(), game, next => {
            selectedSize = next;
            loadScores(game, body, selectedSize, manage);
        }) });
        show(root,
            viewHeader(game.name, details),
            body);
        loadScores(game, body, selectedSize, manage);
    }

    /**
     * Load the top scores of a game and show them.
     * @param {object} game the game
     * @param {HTMLElement} body the area for the scores
     * @param {number} size how many scores to ask for
     * @param {boolean} manage whether the user may add scores
     */
    async function loadScores(game, body, size, manage) {
        const mine = ++sequence;
        body.replaceChildren(loading('Loading scores…'));
        try {
            const scores = await api.listScores(game.id, { limit: size });
            if (mine !== sequence) {
                return;
            }
            if (scores.length === 0) {
                show(body, emptyState('Scores appear here as soon as the first one is submitted.',
                    manage ? h('a', { class: 'button', href: `#/games/${encodeURIComponent(game.id)}/add-score` }, 'Add score') : null, { icon: 'note', title: 'No scores yet' }));
                return;
            }
            const remove = async score => {
                const agreed = await ask(win.document, {
                    title: 'Move this score to the recycle bin?',
                    text: `${score['player-name']}'s score of ${formatScore(score.score)} at rank ${score.rank} leaves the leaderboard. You can restore it from the recycle bin for 30 days, as long as it still places.`,
                    keep: 'Keep', confirm: 'Move to recycle bin', opener: win.document.activeElement
                });
                if (!agreed) {
                    return;
                }
                try {
                    await api.deleteScore(game.id, score.id);
                    await loadScores(game, body, selectedSize, manage);
                    toaster.show('Score moved to the recycle bin.', { onAction: async () => {
                        try {
                            await api.restoreScore(game.id, score.id);
                            await loadScores(game, body, selectedSize, manage);
                        }
                        catch (error) {
                            toaster.show(error.code === 'does-not-place' ? 'The score no longer places and remains in the recycle bin.' : 'The score could not be restored. Try again from the recycle bin.');
                        }
                    } });
                }
                catch {
                    toaster.show('The score could not be deleted. Try again.');
                }
            };
            show(body, scoreTable(game.name, scores, app.user(), remove),
                manage ? null : h('p', { class: 'app-footer' }, 'Have a sharing link for this game? Open it to submit a score.'));
        }
        catch (error) {
            if (mine === sequence) {
                body.replaceChildren(loadFailure('The scores', error, () => loadScores(game, body, selectedSize, manage)));
            }
        }
    }

    loadGame();
    return () => {
        sequence++;
    };
}
