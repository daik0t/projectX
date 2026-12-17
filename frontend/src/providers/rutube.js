import { buildProxiedEndpoint } from "./proxy";

const RUTUBE_ID_RE = /^[0-9a-f]{32}$/i;

export const rutubeAdapter = {
    platform: "rutube",
    name: "RUTUBE",

    matches(url) {
        const host = url.hostname.replace(/^www\./, "").toLowerCase();
        return host === "rutube.ru";
    },

    parse(url) {
        if (!this.matches(url)) return null;

        const privateMatch = url.pathname.match(/^\/video\/private\/([0-9a-f]{32})\/?/i);
        if (privateMatch && RUTUBE_ID_RE.test(privateMatch[1])) {
            const accessKey = url.searchParams.get("p");
            const suffix = accessKey ? `?p=${encodeURIComponent(accessKey)}` : "";
            return {
                platform: this.platform,
                id: privateMatch[1],
                canonical: `https://rutube.ru/video/private/${privateMatch[1]}/${suffix}`,
            };
        }

        const match = url.pathname.match(/^\/(?:video|shorts|play\/embed)\/([0-9a-f]{32})\/?/i);
        if (!match || !RUTUBE_ID_RE.test(match[1])) return null;

        const isShorts = /^\/shorts\//i.test(url.pathname);
        const canonical = isShorts
            ? `https://rutube.ru/shorts/${match[1]}/`
            : `https://rutube.ru/video/${match[1]}/`;

        return { platform: this.platform, id: match[1], canonical };
    },

    buildEndpoint(parsed) {
        return buildProxiedEndpoint(parsed.canonical)
            ?? `https://rutube.ru/api/oembed/?url=${encodeURIComponent(parsed.canonical)}&format=json`;
    },
};
