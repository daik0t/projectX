import { verifyEmail } from "../api/auth";
import { showFormMessage } from "../lib/form";

export async function renderVerifyEmailPage({ root = document.getElementById("app") } = {}) {
    if (!root) return;

    const token = new URLSearchParams(window.location.search).get("token") ?? "";

    root.innerHTML = `
        <div class="auth-widget-card">
            <div class="auth-widget-title">Подтверждение почты</div>
            <div class="auth-widget-message" id="verify-message" role="alert" aria-live="polite">
                Проверяем ссылку...
            </div>
            <div class="auth-away">
                <a href="/settings" class="auth-away-link" data-link>Перейти в настройки</a>
            </div>
        </div>
    `;

    const message = root.querySelector("#verify-message");

    if (!token) {
        showFormMessage(message, "Ссылка недействительна: отсутствует токен.", "error");
        return;
    }

    try {
        const result = await verifyEmail({ token });
        showFormMessage(
            message,
            result?.message ?? "Email успешно подтверждён.",
            "success"
        );
    } catch (err) {
        showFormMessage(
            message,
            err.message ?? "Не удалось подтвердить email. Ссылка устарела или уже использована.",
            "error"
        );
    }
}
