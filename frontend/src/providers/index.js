import { youtubeAdapter } from "./youtube";
import { vimeoAdapter } from "./vimeo";
import { tiktokAdapter } from "./tiktok";
import { rutubeAdapter } from "./rutube";
import { vkAdapter } from "./vk";

export const providerAdapters = [
    youtubeAdapter,
    vimeoAdapter,
    tiktokAdapter,
    rutubeAdapter,
    vkAdapter,
];

const adaptersByPlatform = new Map(
    providerAdapters.map((adapter) => [adapter.platform, adapter])
);

export function getProviderAdapter(platform) {
    return adaptersByPlatform.get(platform) ?? null;
}

export function findProviderAdapter(input) {
    let url;
    try {
        url = input instanceof URL
            ? input
            : new URL(/^https?:\/\//i.test(input) ? input : `https://${input}`);
    } catch {
        return null;
    }

    for (const adapter of providerAdapters) {
        if (!adapter.matches(url)) continue;
        const parsed = adapter.parse(url);
        if (parsed) return { adapter, parsed };
    }

    return null;
}
