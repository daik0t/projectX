

let rulesPromise = null;

function normalizeUrl(rawUrl) {
    if (typeof rawUrl !== "string" || rawUrl.trim() === "") return null;
    try {
        return new URL(/^https?:\/\//i.test(rawUrl) ? rawUrl : `https://${rawUrl}`);
    } catch {
        return null;
    }
}

function schemeToRegex(scheme) {
    const escaped = scheme
        .replace(/[.*+?^${}()|[\]\\]/g, "\\$&")
        .replace(/\\\*/g, ".*");
    return new RegExp(`^${escaped}$`, "i");
}

function slugify(name) {
    return String(name)
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, "-")
        .replace(/^-+|-+$/g, "") || "oembed";
}

function buildRules(registry) {
    const rules = [];

    for (const provider of registry) {
        for (const endpoint of provider.endpoints ?? []) {
            if (!endpoint || typeof endpoint.url !== "string") continue;
            if (Array.isArray(endpoint.formats) && !endpoint.formats.includes("json")) continue;

            for (const scheme of endpoint.schemes ?? []) {
                if (!/^https?:\/\//i.test(scheme)) continue;

                rules.push({
                    providerName: provider.provider_name,
                    providerUrl: provider.provider_url,
                    endpointUrl: endpoint.url,
                    scheme,
                    regex: schemeToRegex(scheme),
                    specificity: scheme.replace(/\*/g, "").length,
                });
            }
        }
    }

    // Более конкретные схемы должны побеждать общие wildcard-правила.
    rules.sort((a, b) => b.specificity - a.specificity);
    return rules;
}

export async function getOEmbedRegistryRules() {
    if (!rulesPromise) {
        rulesPromise = import("oembed-providers/providers.json")
            .then((module) => buildRules(module.default ?? module))
            .catch((err) => {
                console.error("[oembed-registry] не удалось загрузить реестр:", err);
                return [];
            });
    }

    return rulesPromise;
}

function buildEndpoint(endpointUrl, canonical) {
    const template = endpointUrl.replace(/\{format\}/gi, "json");

    let endpoint;
    try {
        endpoint = new URL(template);
    } catch {
        return null;
    }

    if (endpoint.protocol !== "http:" && endpoint.protocol !== "https:") return null;

    // Не допускаем mixed content при работе приложения по HTTPS.
    if (typeof window !== "undefined"
        && window.location?.protocol === "https:"
        && endpoint.protocol === "http:") {
        endpoint.protocol = "https:";
    }

    endpoint.searchParams.set("url", canonical);
    if (!endpoint.searchParams.has("format")) {
        endpoint.searchParams.set("format", "json");
    }

    return endpoint.toString();
}

export async function findOEmbedProvider(rawUrl) {
    const url = normalizeUrl(rawUrl);
    if (!url) return null;

    const rules = await getOEmbedRegistryRules();
    if (rules.length === 0) return null;

    const candidates = [url.toString()];
    if (url.protocol === "http:") {
        candidates.push(new URL(url.toString().replace(/^http:/, "https:")).toString());
    } else if (url.protocol === "https:") {
        candidates.push(new URL(url.toString().replace(/^https:/, "http:")).toString());
    }

    for (const candidate of candidates) {
        const rule = rules.find((item) => item.regex.test(candidate));
        if (!rule) continue;

        const endpoint = buildEndpoint(rule.endpointUrl, url.toString());
        if (!endpoint) continue;

        return {
            providerName: rule.providerName,
            providerUrl: rule.providerUrl,
            platform: slugify(rule.providerName),
            scheme: rule.scheme,
            endpoint,
            canonical: url.toString(),
        };
    }

    return null;
}
