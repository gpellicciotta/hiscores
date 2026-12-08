/* Settings (`#/settings`): the theme switch. */

import { attachThemeSwitch } from '../../vendor/design/js/theme-switch.js';
import { h } from '../../vendor/design/js/dom-builders.js';

/**
 * Show the settings.
 * @param {{root: HTMLElement, appName: string}} context the view context
 */
export function showSettings({ root, appName }) {
    const option = (value, label) => h('label', { class: 'segmented__option' }, h('input', { type: 'radio', name: 'theme', value, checked: value === 'system' }), label);
    const themeSwitch = h('fieldset', { class: 'segmented', 'data-theme-switch': '' },
        h('legend', { class: 'segmented__legend' }, 'Theme'),
        h('div', { class: 'segmented__options' }, option('system', 'System'), option('light', 'Light'), option('dark', 'Dark')));
    root.replaceChildren(
        h('header', { class: 'view-header' }, h('h1', { class: 'view-header__title' }, 'Settings')),
        themeSwitch);
    attachThemeSwitch(themeSwitch, { appName });
}
