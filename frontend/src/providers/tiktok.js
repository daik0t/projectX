import { buildProxiedEndpoint } from "./proxy";

export const tiktokAdapter = {
    platform: "tiktok",
    name: "TikTok",

    matches(url) {
        return /(^|\.)tiktok\.com$/i.test(url.hostname);
    },

    parse(url) {
        if (!this.matches(url)) return null;
        if (!/\/video\/\d+/.test(url.pathname)) return null;

        return {
            platform: this.platform,
            id: url.pathname,
            canonical: url.toString(),
        };
    },

    buildEndpoint(parsed) {
        return buildProxiedEndpoint(parsed.canonical)
            ?? `https://www.tiktok.com/oembed?url=${encodeURIComponent(parsed.canonical)}`;
    },
};
