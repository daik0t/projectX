import { createVideo } from "../api/video";
import { getContainer } from "./dom";
import { fetchVideoMetadata, parseVideoUrl, saveMetadata } from "./video-storage";
import { findOEmbedProvider } from "../lib/oembed-registry";
import { providerAdapters } from "../providers";
import { showToast } from "../lib/ui";
import { closeModal } from "../lib/modal";
import { updateVideoCard } from "../components/videoCard";
import { collectSelectedTags } from "../lib/tags";

const BUILT_IN_VIDEO_PROVIDERS = new Set(
    providerAdapters.map((adapter) => adapter.platform)
);

async function preflightProvider(url) {
    const parsed = parseVideoUrl(url);
    if (!parsed || BUILT_IN_VIDEO_PROVIDERS.has(parsed.platform)) return null;

    const provider = await findOEmbedProvider(url);
    if (!provider) return null;

    const result = await fetchVideoMetadata(url);
    if (result.reason?.startsWith("not-video")) {
        return { rejected: true };
    }

    return result.meta ? { meta: result.meta } : null;
}

async function hydrateMetadata(video, url, tags, root = document, prefetchedMeta = null) {
    try {
        const meta = prefetchedMeta ?? (await fetchVideoMetadata(url)).meta;
        if (meta) {
            saveMetadata(video.id, meta, url, tags);

            const card = root.querySelector(
                `.video-card[data-video-id="${String(video.id)}"]`
            );
            if (card) updateVideoCard(card, video);
        } else {
            console.warn(`[add-video] метаданные не получены для ${url}`);
        }
    } catch (err) {
        console.warn("[add-video] метаданные не получены:", err.message);
    }
}

export function setupAddVideo({ onSuccess, root = document } = {}) {
    const form = getContainer("add-window-form", root);
    const tagsList = getContainer("place-tags", root);

    if (!form || !tagsList) {
        console.warn("setupAddVideo: форма или список тегов не найдены");
        return;
    }

    form.addEventListener("submit", async (e) => {
        e.preventDefault();

        const submitBtn = form.querySelector("#btn-apply");
        if (!submitBtn) return;

        const url = form.querySelector("#input-link").value.trim();

        if (!url) return;
        if (submitBtn.disabled) return;

        if (!parseVideoUrl(url)) {
            showToast("Не удалось распознать ссылку. Проверьте URL.", "error");
            return;
        }

        const selectedTags = collectSelectedTags(tagsList);

        const originalText = submitBtn.textContent;
        submitBtn.textContent = "Добавление...";
        submitBtn.disabled = true;

        let created;
        let prefetchedMeta = null;

        try {
            const preflight = await preflightProvider(url);
            if (preflight?.rejected) {
                showToast("Можно добавлять только видео.", "error");
                return;
            }
            prefetchedMeta = preflight?.meta ?? null;

            created = await createVideo({
                url,
                tagIds: selectedTags.map((tag) => tag.id),
            });
            if (created?.id == null) {
                throw new Error("Сервер не вернул данные видео");
            }
        } catch (err) {
            console.error("[add-video] createVideo упал:", err);
            showToast("Ошибка при добавлении: " + err.message, "error");
            return;
        } finally {
            submitBtn.textContent = originalText;
            submitBtn.disabled = false;
        }

        form.reset();
        const addWindow = getContainer("add-window", root);
        if (addWindow) closeModal(addWindow);

        // Метаданные догружаем в фоне: окно уже закрыто, список обновляется отдельно.
        void hydrateMetadata(created, url, selectedTags, root, prefetchedMeta);

        try {
            await onSuccess?.();
        } catch (err) {
            console.error("[add-video] список не обновился:", err);
            showToast("Видео добавлено, но список не удалось обновить", "error");
        }
    });
}
