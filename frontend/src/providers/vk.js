import { VK_OEMBED_PROXY_URL } from "../lib/config";

const VK_HOSTS = new Set(["vk.com", "m.vk.com", "vkvideo.ru", "www.vkvideo.ru"]);
const VK_ID_RE = /^-?\d+_\d+$/;

function parseId(url) {
    const pathMatch = url.pathname.match(/\/(video|clip)(-?\d+_\d+)/i);
    if (pathMatch && VK_ID_RE.test(pathMatch[2])) {
        return { type: pathMatch[1].toLowerCase(), id: pathMatch[2] };
    }

    const z = url.searchParams.get("z");
    const zMatch = z?.match(/^(video|clip)(-?\d+_\d+)$/i);
    if (zMatch && VK_ID_RE.test(zMatch[2])) {
        return { type: zMatch[1].toLowerCase(), id: zMatch[2] };
    }

    if (url.pathname === "/video_ext.php") {
        const oid = url.searchParams.get("oid");
        const id = url.searchParams.get("id");
        const combined = oid && id ? `${oid}_${id}` : null;
        if (combined && VK_ID_RE.test(combined)) {
            return { type: "video", id: combined };
        }
    }

    return null;
}

export const vkAdapter = {
    platform: "vk",
    name: "VK Video",

    matches(url) {
        return VK_HOSTS.has(url.hostname.replace(/^www\./, "").toLowerCase());
    },

    parse(url) {
        if (!this.matches(url)) return null;

        const parsedId = parseId(url);
        if (!parsedId) return null;

        const prefix = parsedId.type === "clip" ? "clip" : "video";
        return {
            platform: this.platform,
            id: parsedId.id,
            canonical: `https://vk.com/${prefix}${parsedId.id}`,
        };
    },

    buildEndpoint(parsed) {
        if (!VK_OEMBED_PROXY_URL) return null;

        const url = new URL(VK_OEMBED_PROXY_URL);
        url.searchParams.set("url", parsed.canonical);
        return url.toString();
    },

    // У VK нет публичного oEmbed. Без прокси карточка всё равно
    // создаётся с корректным провайдером, но без названия/обложки.
    fallbackMeta(parsed) {
        return {
            type: "video",
            version: "1.0",
            provider_name: "VK Video",
            provider_url: "https://vk.com",
            title: "VK Video",
            thumbnail_url: "",
            url: parsed.canonical,
        };
    },
};
