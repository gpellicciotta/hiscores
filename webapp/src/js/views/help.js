/* Help (`#/help`): usage guides, FAQ, application info from GET /api/status, and per-release changelog cards from GET /api/changelog. */

import { h } from '../../vendor/design/js/dom-builders.js';
import { createHelpPage } from '../../vendor/design/js/help-page.js';
import { createIcon } from '../../vendor/design/js/icon.js';
import { parseInlineMarkdown } from '../../vendor/design/js/release-notes.js';
import { formatDate } from '../format.js';
import { loading, viewHeader } from './common.js';

const SOURCE_URL = 'https://github.com/gpellicciotta/hiscores';
const ISSUES_URL = `${SOURCE_URL}/issues`;
const OFFLINE_TEXT = 'The server cannot be reached. Check your connection and try again.';
const BREAKING_PREFIX = /^\*{0,2}\[breaking\]\*{0,2}\s*/iu;

const TOPICS = [
    { key: 'all', label: 'All topics' },
    { key: 'info', label: 'App info' },
    { key: 'welcome', label: 'Welcome' },
    { key: 'sharing', label: 'Sharing links' },
    { key: 'recycle-bin', label: 'Recycle bin' },
    { key: 'faq', label: 'FAQ' },
    { key: 'release-notes', label: 'Release notes' }
];

const RELEASE_STATUSES = {
    released: { status: 'released', label: 'Released', icon: 'check', danger: false },
    'in-development': { status: 'in-development', label: 'In development', icon: 'clock', danger: false },
    frozen: { status: 'frozen', label: 'Frozen', icon: 'more', danger: false },
    broken: { status: 'broken', label: 'Broken', icon: 'alert', danger: true }
};

const FAQ_ITEMS = [
    {
        id: 'ranking',
        tags: 'rank ranking tie tiebreaker order leaderboard score',
        question: 'How are scores ranked?',
        answer: 'The highest score ranks first. Equal scores rank by the earlier achievement time, then by the earlier submission.'
    },
    {
        id: 'sharing-link',
        tags: 'share sharing token link submit guest account',
        question: 'How do I let players without an account submit scores?',
        answer: 'Open your game, choose Sharing tokens, create a token, and send its link. Players can submit scores with that link without signing in.'
    },
    {
        id: 'not-saved',
        tags: 'ignored cutoff limit top score-count saved missing',
        question: 'Why was my score not saved?',
        answer: 'A leaderboard keeps only its configured top scores, 25 by default. A score below the last kept place is ignored rather than saved.'
    },
    {
        id: 'recycle-bin',
        tags: 'delete deleted restore thirty days 30 purge recycle bin',
        question: 'How long do deleted games and scores stay in the recycle bin?',
        answer: 'Thirty days. Restore them from the recycle bin before then; afterwards they are removed permanently.'
    }
];

/**
 * Group changelog entries by category in order of first appearance.
 * Missing or blank categories fall back to `Other`.
 * @param {Array<{category?: string | null, text?: string}> | null | undefined} entries the release entries
 * @returns {Array<{category: string, entries: Array<{category: string, text: string}>}>} ordered category groups
 */
export function groupEntriesByCategory(entries) {
    if (!Array.isArray(entries) || entries.length === 0) {
        return [];
    }
    const groups = new Map();
    for (const raw of entries) {
        const category = typeof raw?.category === 'string' && raw.category.trim() ? raw.category.trim() : 'Other';
        const entry = { category, text: typeof raw?.text === 'string' ? raw.text : '' };
        const bucket = groups.get(category);
        if (bucket) {
            bucket.push(entry);
        }
        else {
            groups.set(category, [entry]);
        }
    }
    return [...groups.entries()].map(([category, items]) => ({ category, entries: items }));
}

/**
 * Format a release version for heading display with a single leading `v` for numeric versions.
 * @param {string | null | undefined} version raw version string
 * @returns {string} formatted version, or an empty text when missing
 */
export function formatVersion(version) {
    if (typeof version !== 'string') {
        return '';
    }
    const trimmed = version.trim();
    if (!trimmed) {
        return '';
    }
    return /^\d/u.test(trimmed) ? `v${trimmed}` : trimmed;
}

/**
 * Format the Application info summary line from a `GET /api/status` response.
 * @param {{version?: string | null, 'build-time'?: string | null} | null | undefined} status server status payload
 * @param {string} [timeZone] optional IANA time zone for formatting the build date
 * @returns {string} for example `Version 0.1.2 · Built Dec 8, 2026`, or an empty text without a version
 */
export function formatStatusSummary(status, timeZone) {
    const rawVersion = typeof status?.version === 'string' ? status.version.trim().replace(/^v/iu, '') : '';
    if (!rawVersion) {
        return '';
    }
    const built = formatDate(status?.['build-time'], timeZone);
    return built ? `Version ${rawVersion} · Built ${built}` : `Version ${rawVersion}`;
}

/**
 * Describe a release status from `GET /api/changelog` for its status chip.
 * @param {string | null | undefined} status the API status value
 * @returns {{status: string, label: string, icon: string, danger: boolean}} chip descriptor
 */
export function describeReleaseStatus(status) {
    const key = typeof status === 'string' && status.trim() ? status.trim().toLowerCase() : 'released';
    if (Object.hasOwn(RELEASE_STATUSES, key)) {
        return RELEASE_STATUSES[key];
    }
    return {
        status: key,
        label: key.charAt(0).toUpperCase() + key.slice(1),
        icon: 'more',
        danger: false
    };
}

/**
 * Find the newest release marked `released`, used for the `Latest` badge.
 * @param {Array<{version?: string, status?: string}> | null | undefined} releases newest-first releases
 * @returns {string | null} version of the latest released version, or null
 */
export function latestReleasedVersion(releases) {
    if (!Array.isArray(releases)) {
        return null;
    }
    const latest = releases.find(release => release?.status === 'released' && typeof release?.version === 'string');
    return latest ? latest.version : null;
}

/**
 * Create an external link styled as a secondary button.
 * @param {string} label visible button text
 * @param {string} href destination URL
 * @returns {HTMLAnchorElement} the link
 */
function externalLink(label, href) {
    return h('a', { class: 'button button--secondary', href, target: '_blank', rel: 'noopener noreferrer' }, label);
}

/**
 * Build a definition list from `[term, description]` pairs.
 * @param {Array<[string, string]>} pairs terms and descriptions
 * @returns {HTMLElement} the `<dl>` element
 */
function definitionList(pairs) {
    return h('dl', { class: 'list list--definitions' },
        pairs.flatMap(([term, description]) => [
            h('dt', { class: 'list__term' }, term),
            h('dd', { class: 'list__value' }, description)
        ]));
}

/**
 * Build an error notice with a Retry button for one async help card.
 * @param {string} what what failed to load, such as `Application info`
 * @param {{status?: number} | null} error the API error
 * @param {() => void} onRetry retries the request
 * @returns {HTMLElement[]} the message and action row
 */
function cardFailure(what, error, onRetry) {
    const message = error?.status === 0 ? OFFLINE_TEXT : `${what} could not be loaded. Try again.`;
    const retry = h('button', { class: 'button button--secondary', type: 'button' }, 'Retry');
    retry.addEventListener('click', onRetry);
    return [
        h('p', { class: 'card__text' }, message),
        h('div', { class: 'help-page__actions' }, retry)
    ];
}

/**
 * Build the content of the Application info & support card.
 * @param {{status: 'loading' | 'ready' | 'failed', data: object | null, error: object | null}} state status load state
 * @param {string | undefined} timeZone preferred IANA time zone
 * @param {() => void} onRetry retries `GET /api/status`
 * @returns {HTMLElement[]} the card body nodes
 */
function infoContent(state, timeZone, onRetry) {
    const links = h('div', { class: 'help-page__actions' },
        externalLink('Requirements and source code', SOURCE_URL),
        externalLink('Report a problem', ISSUES_URL));
    if (state.status === 'loading') {
        return [loading('Loading application info…'), links];
    }
    if (state.status === 'failed') {
        return [...cardFailure('Application info', state.error, onRetry), links];
    }
    const summary = formatStatusSummary(state.data, timeZone) || 'Version unknown';
    return [
        h('p', { class: 'card__text', 'data-help-version': '' }, summary),
        links
    ];
}

/**
 * Build one changelog entry item, rendering inline backticks as `<code>` and a Breaking badge when marked.
 * @param {Document} doc owner document
 * @param {{category: string, text: string}} entry the entry
 * @returns {HTMLLIElement} the list item
 */
function releaseEntryItem(doc, entry) {
    const li = doc.createElement('li');
    li.className = 'release-notes__entry';
    const isBreaking = BREAKING_PREFIX.test(entry.text);
    const cleaned = isBreaking ? entry.text.replace(BREAKING_PREFIX, '') : entry.text;
    if (isBreaking) {
        const badges = doc.createElement('span');
        badges.className = 'release-notes__badges';
        const badge = doc.createElement('span');
        badge.className = 'badge badge--danger';
        badge.setAttribute('data-release-notes-breaking', '');
        badge.textContent = 'Breaking';
        badges.append(badge);
        li.append(badges);
    }
    const textEl = doc.createElement('span');
    textEl.className = 'release-notes__text';
    for (const token of parseInlineMarkdown(cleaned)) {
        if (token.type === 'code') {
            const code = doc.createElement('code');
            code.textContent = token.value;
            textEl.append(code);
        }
        else {
            textEl.append(doc.createTextNode(token.value));
        }
    }
    li.append(textEl);
    return li;
}

/**
 * Build the grouped category blocks of one release card.
 * @param {Document} doc owner document
 * @param {Array<{category?: string | null, text?: string}>} entries release entries
 * @returns {HTMLElement[]} category group nodes, or an empty notice
 */
function releaseBodyNodes(doc, entries) {
    const groups = groupEntriesByCategory(entries);
    if (groups.length === 0) {
        return [h('p', { class: 'release-notes__empty' }, 'No entries.')];
    }
    return groups.map(({ category, entries: items }) => {
        const ul = doc.createElement('ul');
        ul.className = 'release-notes__entries';
        ul.setAttribute('role', 'list');
        for (const item of items) {
            ul.append(releaseEntryItem(doc, item));
        }
        return h('div', { class: 'release-notes__group', 'data-release-notes-area': category },
            h('h3', { class: 'release-notes__area' }, category),
            ul);
    });
}

/**
 * Wrap a release card's heading with its status chip, date, and optional Latest badge.
 * @param {Document} doc owner document
 * @param {HTMLElement} section the card element created by `createHelpPage`
 * @param {{version: string, status: string, date?: string | null}} release the release record
 * @param {boolean} isLatest whether this release carries the Latest badge
 */
function decorateReleaseCard(doc, section, release, isLatest) {
    section.setAttribute('data-help-release', release.version ?? '');
    const heading = section.querySelector(':scope > h2.card__title');
    if (!heading) {
        return;
    }
    const info = describeReleaseStatus(release.status);
    const chip = doc.createElement('span');
    chip.className = info.danger ? 'chip chip--status chip--danger' : 'chip chip--status';
    chip.setAttribute('data-release-notes-status', info.status);
    chip.append(createIcon(doc, info.icon), doc.createTextNode(info.label));

    const dateEl = h('span', { class: 'release-notes__tag' }, release.date || 'No release date');
    const head = h('div', { class: 'release-notes__head' }, heading, chip, dateEl);
    if (isLatest) {
        head.append(h('span', { class: 'badge badge--success', 'data-release-notes-latest': '' }, 'Latest'));
    }
    section.prepend(head);
}

/**
 * Build the static usage guide sections shown on the Help screen.
 * @returns {Array<object>} section specs for `createHelpPage`
 */
function guideSections() {
    return [
        {
            id: 'welcome',
            title: 'How to play and share scores',
            topics: ['welcome'],
            tags: 'play games leaderboards scores rank ranking',
            content: [
                'Hiscores keeps the top scores of your games. Anyone can browse leaderboards without signing in; sign in to create games, or use a sharing link to submit a score without an account.',
                h('ol', { class: 'help-page__steps' },
                    h('li', {}, 'Open Games to browse public leaderboards and inspect top scores.'),
                    h('li', {}, 'Sign in and create a game, choosing how many top scores its leaderboard keeps (3 to 1,000, default 25).'),
                    h('li', {}, 'Create a sharing token for your game and send its link to your players so they can submit scores.')),
                'Scores rank highest first; equal scores rank by the earlier achievement time, then the earlier submission.'
            ]
        },
        {
            id: 'sharing',
            title: 'Sharing links',
            topics: ['sharing'],
            tags: 'share token add-score link submit revoke expiry',
            content: [
                'A sharing link lets players submit scores to one game without an account, using an add-score token created by the game owner.',
                definitionList([
                    ['Creating a link', 'Open your game, choose Sharing tokens, and create a token with an optional expiry date. Copy the link and send it to your players.'],
                    ['Submitting scores', 'Visitors enter their player name and score. Signed-in players have their account attached automatically, so their scores also appear in My scores.'],
                    ['Revoking access', 'Revoke a single token or all tokens of a game at any time; revoked or expired links stop working at once.']
                ])
            ]
        },
        {
            id: 'recycle-bin',
            title: 'Recycle bin',
            topics: ['recycle-bin'],
            tags: 'deleted restore purge 30 days bin recovery account',
            content: [
                'Deleted games and scores stay in the recycle bin for 30 days before being removed permanently.',
                definitionList([
                    ['Restoring items', 'Open Recycle bin from the account menu and choose Restore. A score that no longer places in the top scores of its game stays in the bin.'],
                    ['Permanent deletion', 'Delete one entry for good or empty the recycle bin from its Danger zone when you do not want to wait 30 days.'],
                    ['Account deletion', 'Accounts marked for deletion in Account also have a 30-day recovery period with an Undo deletion option.']
                ])
            ]
        },
        {
            id: 'faq',
            title: 'Frequently asked questions',
            topics: ['faq'],
            faq: { items: FAQ_ITEMS }
        }
    ];
}

/**
 * Show the Help screen at `#/help`.
 * Works signed in and signed out; loads application info from `GET /api/status` and releases from `GET /api/changelog` in parallel.
 * @param {{root: HTMLElement, api: Record<string, Function>, app: {user: () => object | null}, query?: URLSearchParams}} context the view context
 * @returns {() => void} tears down the view and ignores late responses
 */
export function showHelp({ root, api, app, query }) {
    const doc = root.ownerDocument;
    const win = doc.defaultView;
    const timeZone = app.user()?.timezone;
    let live = true;
    let page = null;
    let initialQuery = query;
    let statusState = { status: 'loading', data: null, error: null };
    let changelogState = { status: 'loading', releases: [], error: null };

    /** Build the release-notes section specs from the current changelog load state. */
    function releaseSections() {
        if (changelogState.status === 'loading') {
            return [{
                id: 'release-notes',
                title: 'Release notes',
                topics: ['release-notes'],
                content: [loading('Loading release notes…')]
            }];
        }
        if (changelogState.status === 'failed') {
            return [{
                id: 'release-notes',
                title: 'Release notes',
                topics: ['release-notes'],
                content: cardFailure('Release notes', changelogState.error, () => loadChangelog())
            }];
        }
        if (changelogState.releases.length === 0) {
            return [{
                id: 'release-notes',
                title: 'Release notes',
                topics: ['release-notes'],
                content: [h('p', { class: 'release-notes__empty' }, 'No release notes available.')]
            }];
        }
        return changelogState.releases.map((release, index) => ({
            id: `release-${index}`,
            title: formatVersion(release.version) || 'Release',
            topics: ['release-notes'],
            content: releaseBodyNodes(doc, release.entries)
        }));
    }

    /** Render the help page while preserving the active topic, search query, and search input focus. */
    function render() {
        const previousQuery = page?.getQuery() ?? '';
        const previousTopic = page?.getTopic() ?? 'all';
        const previousSearch = page?.element.querySelector('[data-help-page-search]');
        const hadFocus = Boolean(previousSearch) && doc.activeElement === previousSearch;
        const selectionStart = hadFocus ? previousSearch.selectionStart : null;
        const selectionEnd = hadFocus ? previousSearch.selectionEnd : null;
        page?.destroy();

        const sections = [
            {
                id: 'info',
                title: 'Application info & support',
                topics: ['info'],
                tags: 'version build status source code issues',
                content: infoContent(statusState, timeZone, () => loadStatus())
            },
            ...guideSections(),
            ...releaseSections()
        ];

        page = createHelpPage(doc, {
            idPrefix: 'help',
            topics: TOPICS,
            sections,
            readLocation: false
        });

        if (changelogState.status === 'ready' && changelogState.releases.length > 0) {
            const latest = latestReleasedVersion(changelogState.releases);
            changelogState.releases.forEach((release, index) => {
                const heading = page.element.querySelector(`#help-release-${index}-title`);
                const section = heading?.closest('[data-help-page-section]');
                if (section) {
                    decorateReleaseCard(doc, section, release, release.version === latest);
                }
            });
        }

        root.replaceChildren(viewHeader('Help'), page.element);

        if (initialQuery) {
            page.applyQuery(initialQuery);
            initialQuery = null;
        }
        else {
            if (previousTopic !== 'all') {
                page.setTopic(previousTopic);
            }
            if (previousQuery) {
                page.setQuery(previousQuery);
            }
            else {
                page.refresh();
            }
        }

        // Fallback for browsers without hidden="until-found" so FAQ answers stay findable.
        if (win?.HTMLElement && !('onbeforematch' in win.HTMLElement.prototype)) {
            page.expandAllFaq();
        }

        if (hadFocus) {
            const input = page.element.querySelector('[data-help-page-search]');
            input?.focus();
            if (input && selectionStart !== null && selectionEnd !== null) {
                input.setSelectionRange(selectionStart, selectionEnd);
            }
        }
    }

    /** Load application version and build time from `GET /api/status`. */
    async function loadStatus(reset = true) {
        if (reset) {
            statusState = { status: 'loading', data: null, error: null };
            render();
        }
        try {
            const data = await api.getStatus();
            if (live) {
                statusState = { status: 'ready', data, error: null };
                render();
            }
        }
        catch (error) {
            if (live) {
                statusState = { status: 'failed', data: null, error };
                render();
            }
        }
    }

    /** Load release notes from `GET /api/changelog`; a `404` counts as no changelog. */
    async function loadChangelog(reset = true) {
        if (reset) {
            changelogState = { status: 'loading', releases: [], error: null };
            render();
        }
        try {
            const answer = await api.getChangelog();
            if (live) {
                changelogState = {
                    status: 'ready',
                    releases: Array.isArray(answer?.releases) ? answer.releases : [],
                    error: null
                };
                render();
            }
        }
        catch (error) {
            if (!live) {
                return;
            }
            if (error?.status === 404) {
                changelogState = { status: 'ready', releases: [], error: null };
            }
            else {
                changelogState = { status: 'failed', releases: [], error };
            }
            render();
        }
    }

    render();
    loadStatus(false);
    loadChangelog(false);

    return () => {
        live = false;
        page?.destroy();
        page = null;
    };
}
