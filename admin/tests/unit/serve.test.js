import { describe, expect, it } from 'vitest';
import { resolve } from 'node:path';
import { contentType, resolveRequest } from '../../scripts/serve.mjs';

const roots = { admin: resolve('/site/admin'), webapp: resolve('/site/webapp') };

describe('resolveRequest', () => {
    it('serves the admin index for /admin and /admin/', () => {
        for (const url of ['/admin', '/admin/', '/admin/?x=1']) {
            expect(resolveRequest(url, roots).path).toBe(resolve('/site/admin/index.html'));
        }
    });

    it('serves admin files below /admin and the shared web app files elsewhere', () => {
        expect(resolveRequest('/admin/js/main.js', roots).path).toBe(resolve('/site/admin/js/main.js'));
        expect(resolveRequest('/js/auth.js', roots).path).toBe(resolve('/site/webapp/js/auth.js'));
        expect(resolveRequest('/', roots).path).toBe(resolve('/site/webapp/index.html'));
    });

    it('falls back to the admin page only for extensionless routes under /admin', () => {
        expect(resolveRequest('/admin/users', roots).fallback).toBe(resolve('/site/admin/index.html'));
        expect(resolveRequest('/admin/js/missing.js', roots).fallback).toBeNull();
        expect(resolveRequest('/users', roots).fallback).toBeNull();
    });

    it('refuses paths that leave their root', () => {
        expect(resolveRequest('/admin/../../secret', roots)).toBeNull();
        expect(resolveRequest('/admin/%2e%2e/%2e%2e/secret', roots)).toBeNull();
        expect(resolveRequest('/admin/a%00b', roots)).toBeNull();
        expect(resolveRequest('/admin/%E0%A4%A', roots)).toBeNull();
    });
});

describe('contentType', () => {
    it('knows the file types of the page and falls back to a binary type', () => {
        expect(contentType('a.js')).toContain('text/javascript');
        expect(contentType('a.css')).toContain('text/css');
        expect(contentType('a.woff2')).toBe('font/woff2');
        expect(contentType('favicon.ico')).toBe('image/x-icon');
        expect(contentType('a.unknown')).toBe('application/octet-stream');
    });
});
