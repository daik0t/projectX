import { buildProxiedEndpoint } from "./proxy";

export const vimeoAdapter = {
    platform: "vimeo",
    name: "Vimeo",

    matches(url) {
        const host = url.hostname.replace(/^www\./, "").toLowerCase();
        return host === "vimeo.com" || host.endsWith(".vimeo.com");
    },

    parse(url) {
        if (!this.matches(url)) return null;

        const match = url.pathname.match(/\/(\d+)/);
        if (!match) return null;

        return {
            platform: this.platform,
            id: match[1],
            canonical: `https://vimeo.com/${match[1]}`,
        };
    },

    buildEndpoint(parsed) {
        return buildProxiedEndpoint(parsed.canonical)
            ?? `https://vimeo.com/api/oembed.json?url=${encodeURIComponent(parsed.canonical)}`;
    },
};
