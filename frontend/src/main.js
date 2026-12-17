import './styles/index.css';
import { AUTH_EVENT } from './api/api';
import { resetFilter } from './services/filter';
import { navigate } from './lib/navigation';
import { getSession, saveSession } from './services/session';
import { me } from './api/auth';
import { initTheme } from './services/theme';
import { router } from './routers.js';

let authRedirecting = false;

initTheme();

const PUBLIC_START_ROUTES = new Set([
    '/login',
    '/register',
    '/forgot-password',
    '/reset-password',
    '/verify-email',
    '/verify',
    '/oauth/callback',
]);

async function bootstrapAuthSession() {
    if (getSession().user) return;
    if (PUBLIC_START_ROUTES.has(window.location.pathname)) return;

    try {
        const user = await me();
        saveSession({ user, expiresIn: 86400 });
    } catch {
        // 401 уже обрабатывается через AUTH_EVENT/роутер.
    }
}

window.addEventListener(AUTH_EVENT, () => {
    if (authRedirecting || window.location.pathname === '/login') return;

    authRedirecting = true;
    resetFilter();
    history.replaceState({}, '', '/login');

    Promise.resolve(router()).finally(() => {
        authRedirecting = false;
    });
});

document.addEventListener('click', (e) => {
    if (
        e.defaultPrevented ||
        e.button !== 0 ||
        e.metaKey ||
        e.ctrlKey ||
        e.shiftKey ||
        e.altKey ||
        !(e.target instanceof Element)
    ) return;

    const link = e.target.closest('a[data-link]');
    if (!link || link.target || link.hasAttribute('download')) return;

    e.preventDefault();
    navigate(`${link.pathname}${link.search}${link.hash}`);
});

window.addEventListener('popstate', router);

bootstrapAuthSession().finally(() => router());
