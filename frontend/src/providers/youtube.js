import { buildProxiedEndpoint } from "./proxy";

const HOSTS = new Set([
    "youtube.com",
    "m.youtube.com",
    "music.youtube.com",
    "youtube-nocookie.com",
]);

const ID_RE = /^[\w-]{11}$/;

function extractId(url) {
    const host = url.hostname.replace(/^www\./, "").toLowerCase();

    if (host === "youtu.be") {
        return url.pathname.split("/")[1] ?? null;
    }

    if (!HOSTS.has(host)) return null;

    if (url.pathname === "/watch") {
        return url.searchParams.get("v");
    }

    const match = url.pathname.match(/^\/(?:shorts|embed|v|live)\/([\w-]{11})/);
    return match?.[1] ?? null;
}

export const youtubeAdapter = {
    platform: "youtube",
    name: "YouTube",

    matches(url) {
        const host = url.hostname.replace(/^www\./, "").toLowerCase();
        return host === "youtu.be" || HOSTS.has(host);
    },

    parse(url) {
        if (!this.matches(url)) return null;

        const id = extractId(url);
        if (!id || !ID_RE.test(id)) return null;

        return {
            platform: this.platform,
            id,
            canonical: `https://www.youtube.com/watch?v=${id}`,
        };
    },

    buildEndpoint(parsed) {
        return buildProxiedEndpoint(parsed.canonical)
            ?? `https://www.youtube.com/oembed?url=${encodeURIComponent(parsed.canonical)}&format=json`;
    },
};
