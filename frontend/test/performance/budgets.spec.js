import { test, expect } from '@playwright/test';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { gzipSync } from 'node:zlib';

const DIST = join(process.cwd(), 'dist');
const ASSETS = join(DIST, 'assets');

function gzipSize(path) {
    return gzipSync(readFileSync(path)).length;
}

test.describe('performance budgets', () => {
    test('размер HTML в пределах бюджета', () => {
        expect(existsSync(join(DIST, 'index.html'))).toBe(true);
        expect(gzipSize(join(DIST, 'index.html'))).toBeLessThan(5 * 1024);
    });

    test('размер JavaScript и CSS в пределах бюджета', () => {
        expect(existsSync(ASSETS)).toBe(true);

        const files = readdirSync(ASSETS);
        const js = files
            .filter((file) => file.endsWith('.js'))
            .reduce((total, file) => total + gzipSize(join(ASSETS, file)), 0);
        const css = files
            .filter((file) => file.endsWith('.css'))
            .reduce((total, file) => total + gzipSize(join(ASSETS, file)), 0);

        expect(js).toBeLessThan(120 * 1024);
        expect(css).toBeLessThan(30 * 1024);
        expect(js + css).toBeLessThan(150 * 1024);
    });
});
