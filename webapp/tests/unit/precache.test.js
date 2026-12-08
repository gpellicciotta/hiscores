import { describe, expect, it } from 'vitest';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join, relative, sep } from 'node:path';

const HEXAGON = '<polygon points="50.00,14.00 81.18,32.00 81.18,68.00 50.00,86.00 18.82,68.00 18.82,32.00" fill="#0e6eb8"';

/**
 * Read the precache entries declared in `src/service-worker.js`.
 * @returns {string[]} the precached web paths
 */
function precacheList() {
    const worker = readFileSync('src/service-worker.js', 'utf8');
    const start = worker.indexOf('const PRECACHE = [');
    const list = worker.slice(start, worker.indexOf('];', start));
    return [...list.matchAll(/'([^']+)'/gu)].map(match => match[1]);
}

/**
 * Read the width and height of a PNG file from its IHDR chunk.
 * @param {string} path file path relative to `webapp/`
 * @returns {{width: number, height: number}} pixel dimensions
 */
function pngSize(path) {
    const bytes = readFileSync(path);
    expect(bytes.subarray(1, 4).toString('latin1')).toBe('PNG');
    return { width: bytes.readUInt32BE(16), height: bytes.readUInt32BE(20) };
}

/**
 * Extract attributes of every `<link>` element in an HTML document.
 * @param {string} html the HTML source
 * @returns {Array<Record<string, string>>} attribute maps
 */
function links(html) {
    return [...html.matchAll(/<link\b([^>]*)>/gu)]
        .map(match => Object.fromEntries([...match[1].matchAll(/([\w-]+)="([^"]*)"/gu)].map(attr => [attr[1], attr[2]])));
}

describe('service worker precache', () => {
    it('precaches every app file of the web root outside the gallery and the vendored copy', () => {
        const precached = new Set(precacheList());
        const files = readdirSync('src', { recursive: true, withFileTypes: true })
            .filter(item => item.isFile())
            .map(item => relative('src', join(item.parentPath, item.name)).split(sep).join('/'))
            .filter(path => !path.startsWith('demo/') && !path.startsWith('vendor/') && path !== 'service-worker.js');
        expect(files.filter(path => !precached.has(path))).toEqual([]);
        expect([...precached].filter(path => path !== './' && !files.includes(path))).toEqual([]);
    });

    it('precaches every icon linked by the web app pages and manifest', () => {
        const precached = new Set(precacheList());
        const indexHtml = readFileSync('src/index.html', 'utf8');
        const offlineHtml = readFileSync('src/offline.html', 'utf8');
        const manifest = JSON.parse(readFileSync('src/manifest.webmanifest', 'utf8'));
        const headIcons = [...links(indexHtml), ...links(offlineHtml)]
            .filter(link => link.rel === 'icon' || link.rel === 'apple-touch-icon')
            .map(link => link.href);
        const brandLogos = [...indexHtml.matchAll(/<img\b[^>]*class="app__brand-logo"[^>]*src="([^"]+)"/gu)]
            .map(match => match[1]);
        const manifestIcons = manifest.icons.map(icon => icon.src);
        const linked = [...new Set([...headIcons, ...brandLogos, ...manifestIcons])];
        expect(linked.length).toBeGreaterThan(0);
        for (const path of linked) {
            expect(existsSync(join('src', path)), `${path} missing on disk`).toBe(true);
            expect(precached.has(path), `${path} missing from PRECACHE`).toBe(true);
        }
    });
});

describe('app icons', () => {
    it('links favicon.ico, the blue-flat SVG, the blue-dimensional apple touch icon, theme-color, and the 32 px brand logo', () => {
        const html = readFileSync('src/index.html', 'utf8');
        const iconLinks = links(html).filter(link => link.rel === 'icon' || link.rel === 'apple-touch-icon');
        expect(iconLinks).toEqual([
            { rel: 'icon', href: 'favicon.ico', sizes: 'any' },
            { rel: 'icon', href: 'img/hiscores-icon.svg', type: 'image/svg+xml' },
            { rel: 'apple-touch-icon', href: 'img/install/hiscores-apple-touch-icon.png' }
        ]);
        expect(html).toMatch(/<meta name="theme-color" content="#[^"]+" media="\(prefers-color-scheme: light\)">/u);
        expect(html).toMatch(/<meta name="theme-color" content="#[^"]+" media="\(prefers-color-scheme: dark\)">/u);
        expect(html).toContain('<a class="app__brand" href="#/"><img class="app__brand-logo" src="img/hiscores-icon.svg" alt="" width="32" height="32"><span>Hiscores</span></a>');
    });

    it('uses the six-frame blue-flat ICO, blue-flat SVG, 256 px Auth logo PNG, and 180 px apple touch icon', () => {
        const ico = readFileSync('src/favicon.ico');
        expect(ico.readUInt16LE(2)).toBe(1);
        const sizes = Array.from({ length: ico.readUInt16LE(4) }, (_, index) => ico[6 + index * 16] || 256);
        expect(sizes.sort((a, b) => a - b)).toEqual([16, 32, 48, 64, 128, 256]);

        const svg = readFileSync('src/img/hiscores-icon.svg', 'utf8');
        expect(svg).toContain(HEXAGON);
        expect(svg).not.toContain('linearGradient');

        expect(pngSize('src/img/hiscores-icon-256.png')).toEqual({ width: 256, height: 256 });
        expect(pngSize('src/img/install/hiscores-apple-touch-icon.png')).toEqual({ width: 180, height: 180 });
    });

    it('lists the blue-dimensional 192 and 512 px any and maskable PNGs in manifest.webmanifest', () => {
        const manifest = JSON.parse(readFileSync('src/manifest.webmanifest', 'utf8'));
        expect(manifest.theme_color).toMatch(/^#[\da-f]{6}$/iu);
        expect(manifest.background_color).toMatch(/^#[\da-f]{6}$/iu);
        expect(manifest.icons).toEqual([
            { src: 'img/install/hiscores-icon-192.png', sizes: '192x192', type: 'image/png', purpose: 'any' },
            { src: 'img/install/hiscores-icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'any' },
            { src: 'img/install/hiscores-icon-maskable-192.png', sizes: '192x192', type: 'image/png', purpose: 'maskable' },
            { src: 'img/install/hiscores-icon-maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' }
        ]);
        for (const icon of manifest.icons) {
            const [width, height] = icon.sizes.split('x').map(Number);
            expect(pngSize(join('src', icon.src)), icon.src).toEqual({ width, height });
        }
    });

    it('removes the old app-icon.svg files and all references to them', () => {
        expect(existsSync('src/img/app-icon.svg')).toBe(false);
        expect(existsSync('../admin/img/app-icon.svg')).toBe(false);
        for (const file of ['src/index.html', 'src/offline.html', 'src/demo/visual-style-gallery.html', 'src/manifest.webmanifest', 'src/service-worker.js', '../admin/index.html']) {
            expect(readFileSync(file, 'utf8'), file).not.toContain('app-icon.svg');
        }
    });
});
