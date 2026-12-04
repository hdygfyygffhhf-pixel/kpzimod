const idPattern = /^[A-Za-z0-9_.-]{1,128}$/;
const versionPattern = /^[0-9][0-9A-Za-z.+-]{0,47}$/;
const keyPattern = /^(?:Nexus|ModDrop):[0-9]{1,12}(?:@[A-Za-z0-9_. -]{1,60})?$|^GitHub:[\w.-]{1,100}\/[\w.-]{1,100}(?:@[A-Za-z0-9_. -]{1,60})?$/i;

function sourceUrl(value) {
  if (typeof value !== "string" || value.length > 350) return undefined;
  try {
    const url = new URL(value);
    if (url.protocol !== "https:" || url.port || url.username || url.password || url.hash || url.search) return undefined;
    const path = url.pathname.replace(/\/$/, "");
    if (["www.nexusmods.com", "nexusmods.com"].includes(url.hostname) && /^\/stardewvalley\/mods\/\d+$/.test(path)) return url.href;
    if (["www.moddrop.com", "moddrop.com"].includes(url.hostname) && /^\/stardew-valley\/mods?\/\d+(?:-[a-z0-9-]+)?$/i.test(path)) return url.href;
    if (url.hostname === "github.com" && !path.split("/").some((part) => part === "." || part === "..") && /^\/[\w.-]+\/[\w.-]+(?:\/releases(?:\/tag\/[\w.+-]+)?)?$/.test(path)) return url.href;
  } catch {}
  return undefined;
}

function boundedText(value, max) {
  return typeof value === "string" ? value.replace(/[\p{Cc}\p{Cf}]/gu, "").trim().slice(0, max) : "";
}

export function parseRequiredMods(input) {
  if (input == null) return null;
  if (typeof input !== "object" || typeof input.exactVersions !== "boolean" ||
      typeof input.onlyAllowed !== "boolean" ||
      typeof input.smapiVersion !== "string" || !versionPattern.test(input.smapiVersion) ||
      !Array.isArray(input.mods) || input.mods.length > 256 || (!input.mods.length && !input.onlyAllowed)) {
    throw new Error("bad_mod_rules");
  }
  const ids = new Set();
  const mods = input.mods.map((mod) => {
    if (!mod || typeof mod.id !== "string" || typeof mod.version !== "string" ||
        !idPattern.test(mod.id) || !versionPattern.test(mod.version) || ids.has(mod.id.toLowerCase())) {
      throw new Error("bad_mod_rules");
    }
    const name = boundedText(mod.name, 140);
    const author = boundedText(mod.author, 100);
    const url = sourceUrl(mod.url);
    if (!name || (mod.url != null && !url)) throw new Error("bad_mod_rules");
    ids.add(mod.id.toLowerCase());
    const updateKeys = Array.isArray(mod.updateKeys) ? [...new Set(mod.updateKeys
      .filter((key) => typeof key === "string" && keyPattern.test(key)))].slice(0, 4) : [];
    return { id: mod.id, name, version: mod.version, author, updateKeys, ...(url && { url }) };
  });
  return { exactVersions: input.exactVersions, onlyAllowed: input.onlyAllowed, smapiVersion: input.smapiVersion, mods };
}

function exactVersion(version) {
  const [core, suffix] = version.toLowerCase().split("+", 1)[0].split(/-(.*)/s);
  const segments = core.split(".");
  while (segments.length > 1 && segments.at(-1) === "0") segments.pop();
  return segments.join(".") + (suffix == null ? "" : "-" + suffix);
}

export function matchesRequiredMods(rules, input, gameVersion) {
  if (!rules) return true;
  if (!input || !gameVersion || typeof input.smapiVersion !== "string" ||
      !versionPattern.test(input.smapiVersion) || exactVersion(input.smapiVersion) !== exactVersion(rules.smapiVersion) ||
      !Array.isArray(input.enabled) || input.enabled.length > 1024) return false;
  const mods = new Map();
  for (const mod of input.enabled) {
    if (!mod || typeof mod.id !== "string" || typeof mod.version !== "string" ||
        !idPattern.test(mod.id) || !versionPattern.test(mod.version)) return false;
    const id = mod.id.toLowerCase();
    if (mods.has(id)) return false;
    mods.set(id, mod.version);
  }
  if (rules.onlyAllowed && mods.size !== rules.mods.length) return false;
  return rules.mods.every((mod) => {
    const version = mods.get(mod.id.toLowerCase());
    return version != null && (!rules.exactVersions || exactVersion(version) === exactVersion(mod.version));
  });
}
