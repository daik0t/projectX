
const KEYS = {
    EXPIRES_AT: 'tokenExpiresAt',
    USER: 'user',
};

const LEGACY_KEYS = ['accessToken', 'tokenType'];

export function getSession() {
    const rawUser = localStorage.getItem(KEYS.USER);
    const rawExpiresAt = localStorage.getItem(KEYS.EXPIRES_AT);
    const parsedExpiresAt = rawExpiresAt ? Number(rawExpiresAt) : null;

    return {
        expiresAt: Number.isFinite(parsedExpiresAt) ? parsedExpiresAt : null,
        user: rawUser ? safeParse(rawUser) : null,
    };
}

export function getCurrentUser() {
    return getSession().user;
}

export function getCurrentUserId() {
    return getCurrentUser()?.id ?? null;
}

export function saveSession({ expiresIn, expiresAt, user } = {}) {
    // Убираем JWT, оставшийся от старой localStorage-схемы.
    LEGACY_KEYS.forEach((key) => localStorage.removeItem(key));

    const hasExpiry =
        typeof expiresAt === 'number' ||
        (typeof expiresIn === 'number' && expiresIn > 0);

    if (hasExpiry) {
        const value = typeof expiresAt === 'number'
            ? expiresAt
            : Date.now() + expiresIn * 1000;
        localStorage.setItem(KEYS.EXPIRES_AT, String(value));
    }

    if (user !== undefined) {
        if (user) localStorage.setItem(KEYS.USER, JSON.stringify(user));
        else localStorage.removeItem(KEYS.USER);
    }
}

export function clearSession() {
    Object.values(KEYS).forEach((key) => localStorage.removeItem(key));
    LEGACY_KEYS.forEach((key) => localStorage.removeItem(key));
}

export function isSessionExpired(skewMs = 30_000) {
    const { user, expiresAt } = getSession();
    if (!user) return true;
    if (!expiresAt) return false;
    return Date.now() + skewMs >= expiresAt;
}

function safeParse(json) {
    try {
        return JSON.parse(json);
    } catch {
        return null;
    }
}
