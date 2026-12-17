import { OEMBED_PROXY_URL } from "../lib/config";

export function buildProxiedEndpoint(canonical) {
    if (!OEMBED_PROXY_URL) return null;

    const url = new URL(OEMBED_PROXY_URL);
    url.searchParams.set("url", canonical);
    return url.toString();
}
