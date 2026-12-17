const THEME_KEY = 'theme';
const VALID_THEMES = new Set(['light', 'dark']);

function storedTheme() {
    try {
        const value = localStorage.getItem(THEME_KEY);
        return VALID_THEMES.has(value) ? value : null;
    } catch {
        return null;
    }
}

function systemTheme() {
    const media = window.matchMedia?.('(prefers-color-scheme: dark)');
    return media?.matches ? 'dark' : 'light';
}

export function getTheme() {
    const current = document.documentElement.dataset.theme;
    return VALID_THEMES.has(current) ? current : systemTheme();
}

export function themeLabel() {
    return getTheme() === 'dark'
        ? 'Включить светлую тему'
        : 'Включить тёмную тему';
}

function updateThemeButtons() {
    const label = themeLabel();
    document.querySelectorAll('#btn-theme').forEach((button) => {
        button.textContent = label;
        button.setAttribute('aria-label', label);
    });
}

export function applyTheme(theme, { persist = true } = {}) {
    const next = VALID_THEMES.has(theme) ? theme : 'light';
    const root = document.documentElement;

    root.dataset.theme = next;
    root.style.colorScheme = next;

    if (persist) {
        try {
            localStorage.setItem(THEME_KEY, next);
        } catch {
            // Тема всё равно применяется до перезагрузки.
        }
    }

    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', next === 'dark' ? '#09090b' : '#ffffff');

    updateThemeButtons();
}

export function toggleTheme() {
    applyTheme(getTheme() === 'dark' ? 'light' : 'dark');
}

export function initTheme() {
    applyTheme(storedTheme() ?? systemTheme(), { persist: false });

    document.addEventListener('click', (event) => {
        const trigger = event.target instanceof Element
            ? event.target.closest('#btn-theme')
            : null;
        if (!trigger) return;

        event.preventDefault();
        toggleTheme();
    });

    const media = window.matchMedia?.('(prefers-color-scheme: dark)');
    media?.addEventListener?.('change', (event) => {
        if (storedTheme()) return;
        applyTheme(event.matches ? 'dark' : 'light', { persist: false });
    });
}
