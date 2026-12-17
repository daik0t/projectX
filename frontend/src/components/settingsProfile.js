import { getAuth } from "../services/auth-storage";
import { me, forgotPassword, attachEmail, sendVerificationEmail } from "../api/auth";
import { escapeHtml } from "../lib/html";
import { showFormMessage } from "../lib/form";
import { saveSession as persistSession } from "../services/session";

function renderEmailSection(user) {
    const email = escapeHtml(user.email ?? "");
    const emailVerified = Boolean(user.emailVerified);
    const hasEmail = Boolean(user.email);

    if (emailVerified) {
        return `
        <div class="profile-section" id="profile-email-section">
            <div class="profile-section-title">Почта</div>
            <div class="profile-section-body">
                <p class="profile-section-hint">Email подтверждён и привязан к аккаунту.</p>
            </div>
        </div>
        `;
    }

    return `
        <div class="profile-section" id="profile-email-section">
            <div class="profile-section-title">Почта</div>
            <div class="profile-section-body">
                <p class="profile-section-hint">
                    ${hasEmail
                        ? "Подтвердите привязанный email."
                        : "Привяжите email, чтобы получать уведомления и восстанавливать пароль."}
                </p>
                <button class="profile-action-btn" id="btn-bind-email" type="button">
                    ${hasEmail ? "Подтвердить почту" : "Привязать почту"}
                </button>
                ${hasEmail ? "" : `
                <form class="profile-email-form" id="profile-email-form" hidden novalidate>
                    <label class="profile-email-label" for="profile-email-input">Email</label>
                    <input class="profile-email-input" id="profile-email-input" name="email"
                        type="email" autocomplete="email" required placeholder="name@example.com"
                        value="${email}">
                    <div class="profile-email-actions">
                        <button class="profile-action-btn" id="btn-save-email" type="submit">
                            Отправить письмо
                        </button>
                        <button class="profile-action-btn profile-action-btn--secondary" id="btn-cancel-email" type="button">
                            Отмена
                        </button>
                    </div>
                </form>
                `}
                <div class="profile-section-message" id="profile-email-message" role="alert" aria-live="polite" hidden></div>
            </div>
        </div>
    `;
}

export async function renderSettingsProfile() {
    let user = null;
    try {
        user = await me();
    } catch (err) {
        console.warn("[settings-profile] не удалось загрузить с сервера:", err.message);
    }

    if (!user) {
        user = getAuth()?.user ?? null;
    }

    if (!user) {
        return {
            html: `
        <div class="settings-profile" id="settings-profile">
            <p class="error">Не удалось загрузить профиль. Попробуйте войти заново.</p>
        </div>
        `,
            profile: null,
        };
    }

    const displayName = escapeHtml(user.displayName ?? "Без имени");
    const email       = escapeHtml(user.email ?? "—");
    const initial     = escapeHtml((user.displayName ?? "?").trim().charAt(0).toUpperCase() || "?");
    const createdAt   = user.createdAt
        ? new Date(user.createdAt).toLocaleDateString("ru-RU", {
              day: "2-digit", month: "long", year: "numeric",
          })
        : null;

    return {
        html: `
    <div class="settings-profile" id="settings-profile">
        <div class="profile-card">
            <div class="profile-avatar" aria-hidden="true">${initial}</div>
            <div class="profile-info">
                <div class="profile-name">${displayName}</div>
                <div class="profile-email">${email}</div>
                ${createdAt ? `
                <div class="profile-meta">
                    <span class="profile-meta-label">Дата регистрации:</span>
                    <span class="profile-meta-value">${createdAt}</span>
                </div>` : ""}
            </div>
        </div>
        ${renderEmailSection(user)}
        <div class="profile-section">
            <div class="profile-section-title">Безопасность</div>
            <div class="profile-section-body">
                <p class="profile-section-hint">
                    Мы отправим на ваш email ссылку для смены пароля.
                </p>
                <button class="profile-action-btn" id="btn-change-password" type="button">
                    Сменить пароль
                </button>
                <div class="profile-section-message" id="profile-message" role="alert" aria-live="polite" hidden></div>
            </div>
        </div>
    </div>
    `,
        profile: user,
    };
}

function initEmailBinding(profile, root) {
    const bindBtn = root.querySelector("#btn-bind-email");
    const msg = root.querySelector("#profile-email-message");

    if (!bindBtn || !msg) return;

    const resend = async () => {
        const original = bindBtn.textContent;
        bindBtn.disabled = true;
        bindBtn.textContent = "Отправка...";
        showFormMessage(msg, "", null);

        try {
            const res = await sendVerificationEmail();
            showFormMessage(
                msg,
                res?.message ?? `Письмо для подтверждения отправлено на ${profile?.email ?? ""}`,
                "success"
            );
        } catch (err) {
            showFormMessage(msg, err.message ?? "Не удалось отправить письмо", "error");
        } finally {
            bindBtn.disabled = false;
            bindBtn.textContent = original;
        }
    };

    // Если email уже привязан, изменить его нельзя — только подтвердить.
    if (profile?.email) {
        bindBtn.addEventListener("click", resend);
        return;
    }

    const form = root.querySelector("#profile-email-form");
    const input = root.querySelector("#profile-email-input");
    const submit = root.querySelector("#btn-save-email");
    const cancel = root.querySelector("#btn-cancel-email");

    if (!form || !input || !submit || !cancel) return;

    const closeForm = () => {
        form.hidden = true;
        bindBtn.hidden = false;
        form.reset();
        input.value = "";
    };

    bindBtn.addEventListener("click", () => {
        // После успешной привязки кнопка становится «Подтвердить почту».
        if (profile?.email) {
            void resend();
            return;
        }

        bindBtn.hidden = true;
        form.hidden = false;
        showFormMessage(msg, "", null);
        input.focus();
    });

    cancel.addEventListener("click", () => {
        showFormMessage(msg, "", null);
        closeForm();
    });

    form.addEventListener("submit", async (event) => {
        event.preventDefault();

        const email = input.value.trim();
        if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            showFormMessage(msg, "Введите корректный email", "error");
            input.focus();
            return;
        }

        const original = submit.textContent;
        submit.disabled = true;
        submit.textContent = "Отправка...";
        showFormMessage(msg, "", null);

        try {
            const res = await attachEmail({ email });

            profile.email = email;
            profile.emailVerified = false;
            const profileEmail = root.querySelector(".profile-email");
            if (profileEmail) profileEmail.textContent = email;

            const currentUser = getAuth()?.user ?? {};
            persistSession({ user: { ...currentUser, ...profile, email, emailVerified: false } });

            closeForm();
            bindBtn.textContent = "Подтвердить почту";
            showFormMessage(
                msg,
                res?.message ?? `Письмо для подтверждения отправлено на ${email}`,
                "success"
            );
        } catch (err) {
            showFormMessage(msg, err.message ?? "Не удалось привязать email", "error");
        } finally {
            submit.disabled = false;
            submit.textContent = original;
        }
    });
}

export function initSettingsProfile(profile = null, root = document) {
    const btn = root.querySelector("#btn-change-password");
    const msg = root.querySelector("#profile-message");

    if (btn) {
        btn.addEventListener("click", async () => {
            let email = profile?.email ?? getAuth()?.user?.email ?? null;

            if (!email) {
                showFormMessage(msg, "Не найден email пользователя", "error");
                return;
            }

            const original = btn.textContent;
            btn.disabled = true;
            btn.textContent = "Отправка...";
            showFormMessage(msg, "", null);

            try {
                const res = await forgotPassword({ email });
                showFormMessage(
                    msg,
                    res?.message ?? `Инструкции отправлены на ${email}`,
                    "success"
                );
            } catch (err) {
                showFormMessage(msg, err.message ?? "Не удалось отправить письмо", "error");
            } finally {
                btn.disabled = false;
                btn.textContent = original;
            }
        });
    }

    initEmailBinding(profile, root);
}
