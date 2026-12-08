import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';
import { CLIENT_NAME, CLIENT_VERSION, SPRITE } from '../../js/main.js';

const read = path => readFileSync(path, 'utf8');
const vendored = JSON.parse(read('design.json'));

describe('the vendored design system', () => {
    it('is the neutral look of the same release the web app vendors', () => {
        expect(vendored.look).toBe('neutral');
        expect(vendored.version).toBe(JSON.parse(read('../webapp/design.json')).version);
        expect(vendored.target).toBe('vendor/design');
    });

    it('is the look that the stylesheet and the icon sprite use', () => {
        expect(read('css/style.css')).toContain("url('../vendor/design/looks/neutral/index.css')");
        expect(SPRITE).toBe('/admin/vendor/design/looks/neutral/icons.svg');
    });
});

describe('the page', () => {
    const html = read('index.html');

    it('loads its files by absolute root URLs, with admin assets under /admin/, so /admin without a slash works too', () => {
        const urls = [...html.matchAll(/(?:src|href)="([^"]+)"/gu)].map(match => match[1]);
        expect(urls.length).toBeGreaterThan(0);
        for (const url of urls) {
            expect(url.startsWith('/')).toBe(true);
        }
        const sharedIcons = ['/favicon.ico', '/img/hiscores-icon.svg', '/img/install/hiscores-apple-touch-icon.png'];
        for (const iconUrl of sharedIcons) {
            expect(urls).toContain(iconUrl);
        }
        for (const url of urls.filter(value => !sharedIcons.includes(value))) {
            expect(url.startsWith('/admin/')).toBe(true);
        }
    });

    it('has the host the console is built into', () => {
        expect(html).toContain('id="admin-root"');
    });
});

describe('the client identity', () => {
    it('reports hiscores.admin with the version of package.json', () => {
        expect(CLIENT_NAME).toBe('hiscores.admin');
        expect(CLIENT_VERSION).toBe(JSON.parse(read('package.json')).version.replace(/-pre$/u, ''));
    });
});
