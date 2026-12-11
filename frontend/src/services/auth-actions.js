import { clearSession } from "./session";
import { clearAllMetadata } from "./video-storage";
import { resetFilter } from "./filter";
import { navigate } from "../lib/navigation";
import { logoutSession } from "../api/auth";

export function logout() {
    // Cookie удаляем на backend; локальные несекретные данные чистим сразу.
    void logoutSession().catch((err) => {
        console.warn("[auth] logout failed:", err.message);
    });

    clearSession();
    clearAllMetadata();
    resetFilter();
    navigate("/login");
}
