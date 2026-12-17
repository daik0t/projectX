import {
    getSession,
    saveSession,
    clearSession,
} from "./session";
import { me } from "../api/auth";

const DEFAULT_SESSION_SECONDS = 86400;

export async function saveAuth({ expiresIn, expiresAt, user } = {}) {
    let currentUser = user;

    if (!currentUser) {
        try {
            currentUser = await me();
        } catch (err) {
            clearSession();
            throw err;
        }
    }

    saveSession({
        expiresIn: expiresIn ?? DEFAULT_SESSION_SECONDS,
        expiresAt,
        user: currentUser,
    });
}

export function getAuth() {
    return getSession();
}
