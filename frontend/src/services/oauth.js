import { me } from "../api/auth";
import { saveSession } from "./session";

export async function handleAuthCallback() {
    const search = new URLSearchParams(location.search);
    const hash = new URLSearchParams(location.hash.replace(/^#/, ''));

    const error = search.get('error') || hash.get('error');

    history.replaceState({}, '', location.pathname);

    if (error) {
        throw new Error(decodeURIComponent(error));
    }

    // Backend уже положил JWT в httpOnly cookie. Получаем пользователя
    // по cookie и сохраняем только безопасные данные сессии.
    const user = await me();
    saveSession({ user, expiresIn: 86400 });
}

export function isAuthCallback() {
    return window.location.pathname === '/oauth/callback';
}
