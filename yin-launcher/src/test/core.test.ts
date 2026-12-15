import { findSameModFile, modPrefix } from "../core/modrinth.js";
import { createServer } from "node:net";
import { parseStatus, pingServer, varInt } from "../core/serverPing.js";
import { createHash } from "node:crypto";
import { test } from "node:test";
import os from "node:os";
import { mkdir, mkdtemp, readdir, readFile, rm, writeFile } from "node:fs/promises";
import { readCosmetics, writeCosmetics } from "../core/cosmetics.js";
import { withSmoothFlags } from "../core/jvm.js";
import assert from "node:assert/strict";
import path from "node:path";
import { offlineUuid, validateOfflineUsername, createOfflineAccount } from "../core/offline.js";
import { evaluateRules } from "../core/rules.js";
import { safeTarget } from "../core/zip.js";
import { parseJavaMajor, requiredJavaMajor, pickJava } from "../core/java.js";
import { copyByName, loadVersionCatalog, mavenPath, POPULAR_VERSIONS, selectLibraries } from "../core/versions.js";
import { expandArguments } from "../core/versions.js";
import { isYinManifest, manifestFromRelease, YinClientConnector } from "../core/yinClient.js";
import { requiredJavaMajor as javaFor } from "../core/java.js";
import { redact, serverArgs } from "../core/launch.js";
import { parseServerAddress } from "../core/servers.js";
import { buildSearchUrl, pickModFile } from "../core/modrinth.js";
import { AuthError, completeMinecraftLogin, startBrowserLogin } from "../core/microsoftAuth.js";
import { skinPath, validateSkinPng } from "../core/skins.js";
import { modFile, PERFORMANCE_MODS, syncPerformanceMods } from "../core/performanceMods.js";

import { isNewerVersion, updateFromRelease } from "../core/launcherUpdate.js";

const WIN = { osName: "windows" as const, arch: "x64" as const };

test("UUID offline bate com o valor conhecido para Notch", () => {
  assert.equal(offlineUuid("Notch"), "b50ad385-829d-3141-a216-7e7d7539ba7f");
});

test("UUID offline tem versão 3 e variante RFC 4122", () => {
  const uuid = offlineUuid("Steve");
  assert.match(uuid, /^[0-9a-f]{8}-[0-9a-f]{4}-3[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
});

test("validação de nick offline", () => {
  assert.notEqual(validateOfflineUsername("ab"), null);
  assert.equal(validateOfflineUsername("Steve_01"), null);
  assert.notEqual(validateOfflineUsername("nome-com-hifen"), null);
  assert.notEqual(validateOfflineUsername("a".repeat(17)), null);
  assert.throws(() => createOfflineAccount("x y"));
});

test("regras: allow/disallow por SO e ordem", () => {
  const rules = [{ action: "allow" as const }, { action: "disallow" as const, os: { name: "windows" } }];
  assert.equal(evaluateRules(rules, WIN), false);
  assert.equal(evaluateRules(rules, { osName: "linux", arch: "x64" }), true);
  assert.equal(evaluateRules(undefined, WIN), true);
  assert.equal(evaluateRules([{ action: "allow", features: { is_demo_user: true } }], WIN), false);
});

test("extração bloqueia path traversal e caminhos absolutos", () => {
  const root = path.resolve("/dest/natives");
  assert.equal(safeTarget(root, "a/b.dll"), path.join(root, "a", "b.dll"));
  assert.throws(() => safeTarget(root, "../../etc/passwd"));
  assert.throws(() => safeTarget(root, "/etc/passwd"));
  assert.throws(() => safeTarget(root, "C:/Windows/evil.dll"));
});

test("versão do Java: formato antigo e novo", () => {
  assert.equal(parseJavaMajor('java version "1.8.0_402"'), 8);
  assert.equal(parseJavaMajor('openjdk version "17.0.2" 2022-01-18'), 17);
  assert.equal(parseJavaMajor('openjdk version "21.0.1"'), 21);
  assert.equal(parseJavaMajor("nada"), null);
});

test("Java exigido por versão", () => {
  assert.equal(requiredJavaMajor("1.8.9"), 8);
  assert.equal(requiredJavaMajor("1.16.5"), 8);
  assert.equal(requiredJavaMajor("1.18.2"), 17);
  assert.equal(requiredJavaMajor("1.20.4"), 17);
  assert.equal(requiredJavaMajor("1.21.1"), 21);
  const runtimes = [{ path: "a", majorVersion: 17, vendor: "x" }, { path: "b", majorVersion: 8, vendor: "x" }];
  assert.equal(pickJava(runtimes, 8)?.path, "b");
  assert.equal(pickJava(runtimes, 21), null);
  const withNewer = [...runtimes, { path: "c", majorVersion: 24, vendor: "x" }];
  assert.equal(pickJava(withNewer, 21)?.path, "c");
  assert.equal(pickJava(withNewer, 8)?.path, "b");
});

test("coordenadas Maven viram caminho", () => {
  assert.equal(mavenPath("org.ow2.asm:asm:9.6"), "org/ow2/asm/asm/9.6/asm-9.6.jar");
  assert.equal(mavenPath("org.lwjgl:lwjgl:3.3.1:natives-windows"), "org/lwjgl/lwjgl/3.3.1/lwjgl-3.3.1-natives-windows.jar");
});

test("bibliotecas nativas: escolhe o classificador do SO", () => {
  const libs = selectLibraries(
    [
      {
        name: "org.lwjgl:lwjgl:3.3.1",
        natives: { windows: "natives-windows", linux: "natives-linux" },
        downloads: {
          classifiers: {
            "natives-windows": { path: "w.jar", url: "https://x/w.jar", sha1: "a", size: 1 },
            "natives-linux": { path: "l.jar", url: "https://x/l.jar", sha1: "b", size: 1 },
          },
        },
        extract: { exclude: ["META-INF/"] },
      },
    ],
    WIN,
  );
  assert.equal(libs.length, 1);
  assert.equal(libs[0]!.path, "w.jar");
  assert.equal(libs[0]!.native, true);
  assert.deepEqual(libs[0]!.exclude, ["META-INF/"]);
});

test("argumentos com regras condicionais", () => {
  const out = expandArguments(
    ["--a", { rules: [{ action: "allow", os: { name: "windows" } }], value: ["--win"] }, { rules: [{ action: "allow", os: { name: "osx" } }], value: "--mac" }],
    WIN,
  );
  assert.deepEqual(out, ["--a", "--win"]);
});

test("redação de tokens no log", () => {
  assert.equal(redact("token=eyJsecretvalue123 ok", ["eyJsecretvalue123"]), "token=[REDACTED] ok");
});

test("servidor direto: formato antigo (1.8.9) e quick play (1.20+)", () => {
  const server = { host: "pvp.exemplo.com", port: 25565 };
  assert.deepEqual(serverArgs("1.8.9", server), ["--server", "pvp.exemplo.com", "--port", "25565"]);
  assert.deepEqual(serverArgs("1.20.1", server), ["--quickPlayMultiplayer", "pvp.exemplo.com:25565"]);
  assert.deepEqual(serverArgs("1.21.1", server), ["--quickPlayMultiplayer", "pvp.exemplo.com:25565"]);
});

test("Modrinth: busca filtra por versão, loader e tipo de projeto", () => {
  const url = new URL(buildSearchUrl("sodium", { gameVersion: "1.21.1", loader: "fabric" }));
  assert.equal(url.origin + url.pathname, "https://api.modrinth.com/v2/search");
  assert.equal(url.searchParams.get("query"), "sodium");
  assert.deepEqual(JSON.parse(url.searchParams.get("facets") ?? "[]"), [
    ["project_type:mod"],
    ["versions:1.21.1"],
    ["categories:fabric"],
  ]);
});

test("Modrinth: escolhe o arquivo primário da versão", () => {
  const file = (name: string, primary: boolean) => ({ fileName: name, url: "https://x", sha1: "a", size: 1, primary });
  const version = { id: "v", projectId: "p", versionNumber: "1", dependencies: [], files: [file("extra.jar", false), file("main.jar", true)] };
  assert.equal(pickModFile(version)?.fileName, "main.jar");
  assert.equal(pickModFile({ ...version, files: [file("only.jar", false)] })?.fileName, "only.jar");
  assert.equal(pickModFile({ ...version, files: [] }), null);
});

test("endereço de servidor: host, host:porta e erros", () => {
  assert.deepEqual(parseServerAddress(" jogar.exemplo.com "), { host: "jogar.exemplo.com", port: 25565 });
  assert.deepEqual(parseServerAddress("192.168.0.10:25566"), { host: "192.168.0.10", port: 25566 });
  assert.throws(() => parseServerAddress("com espaço"), /Endereço inválido/);
  assert.throws(() => parseServerAddress("host:0"), /porta/);
  assert.throws(() => parseServerAddress("host:70000"), /porta/);
  assert.throws(() => parseServerAddress("host:abc"), /porta/);
});

test("manifesto do Yin: validação estrutural", () => {
  const good = { version: "1.0.0", minecraft: { "1.8.9": { jar: "b/y.jar", sha256: "a".repeat(64), loader: "forge" } } };
  assert.equal(isYinManifest(good), true);
  assert.equal(isYinManifest({ version: "1", minecraft: { "1.8.9": { jar: "x", sha256: "curto", loader: "forge" } } }), false);
  assert.equal(isYinManifest(null), false);
});

test("Yin-Client: 404 cai no manifesto local sem lançar erro", async () => {
  const local = { version: "0.0.1", minecraft: {} };
  const connector = new YinClientConnector(
    "https://example.invalid/base/",
    (async () => new Response("nope", { status: 404 })) as typeof fetch,
    local,
  );
  const status = await connector.loadManifest();
  assert.equal(status.kind, "fallback");
});

test("Yin-Client: manifesto sai da release, só com soma e endereço do projeto", () => {
  const base = "https://github.com/lvmmkkj/Yin-Client/releases/download/v1.2.0/";
  const asset = (name: string, url = base + name, digest = `sha256:${"b".repeat(64)}`) => ({ name, browser_download_url: url, digest });
  const manifest = manifestFromRelease({
    tag_name: "v1.2.0",
    assets: [
      asset("yinclient-1.2.0.jar"),
      asset("yinclient-fabric-1.21.1-0.1.0.jar"),
      asset("yinclient-fabric-1.20.1-0.1.0.jar", "https://example.invalid/x.jar"),
      asset("yinclient-fabric-1.21.4-0.1.0.jar", base + "yinclient-fabric-1.21.4-0.1.0.jar", ""),
    ],
  });
  assert.ok(manifest && isYinManifest(manifest));
  assert.deepEqual(Object.keys(manifest.minecraft).sort(), ["1.21.1", "1.8.9"]);
  assert.equal(manifest.minecraft["1.8.9"]?.loader, "forge");
  assert.equal(manifest.minecraft["1.21.1"]?.extras?.length, 1);
  assert.equal(manifestFromRelease({ tag_name: "../x", assets: [] }), null);
  assert.equal(javaFor("26.1"), 25);
  assert.equal(javaFor("1.8.9"), 8);
});

test("Yin-Client: sem fallback e sem rede devolve unavailable", async () => {
  const connector = new YinClientConnector("https://example.invalid/", (async () => {
    throw new TypeError("fetch failed");
  }) as typeof fetch);
  const status = await connector.loadManifest();
  assert.equal(status.kind, "unavailable");
});

test("login Microsoft: erro XSTS traduz XErr para mensagem em português", async () => {
  const fetcher = (async (url: string | URL | Request) => {
    const u = String(url);
    if (u.includes("user.auth.xboxlive.com")) {
      return new Response(JSON.stringify({ Token: "xbl" }), { status: 200 });
    }
    if (u.includes("xsts.auth.xboxlive.com")) {
      return new Response(JSON.stringify({ XErr: 2148916233 }), { status: 401 });
    }
    return new Response("{}", { status: 500 });
  }) as typeof fetch;
  await assert.rejects(
    completeMinecraftLogin("ms", "refresh", fetcher),
    (error: unknown) => error instanceof AuthError && error.code === "NO_XBOX_ACCOUNT",
  );
});

/** PNG mínimo com IHDR válido (sem IDAT): basta para a validação de cabeçalho. */
function pngHeader(width: number, height: number, bitDepth = 8, colorType = 6): Buffer {
  const buf = Buffer.alloc(33);
  Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]).copy(buf, 0);
  buf.writeUInt32BE(13, 8);
  buf.write("IHDR", 12, "ascii");
  buf.writeUInt32BE(width, 16);
  buf.writeUInt32BE(height, 20);
  buf[24] = bitDepth;
  buf[25] = colorType;
  return buf;
}

test("skin: aceita 64x64 e 64x32, rejeita outros tamanhos, assinatura e profundidade", () => {
  assert.equal(validateSkinPng(pngHeader(64, 64)), null);
  assert.equal(validateSkinPng(pngHeader(64, 32)), null);
  assert.match(validateSkinPng(pngHeader(128, 128)) ?? "", /64x64/);
  assert.match(validateSkinPng(pngHeader(64, 64, 16)) ?? "", /8 bits/);
  const notPng = pngHeader(64, 64);
  notPng[0] = 0;
  assert.match(validateSkinPng(notPng) ?? "", /PNG válido/);
  assert.match(validateSkinPng(Buffer.alloc(10)) ?? "", /PNG/);
});

test("skin: caminho recusa UUID que escape da pasta", () => {
  assert.throws(() => skinPath("/data", "../../etc/passwd"), /UUID/);
  assert.ok(skinPath("/data", "b50ad385-829d-3141-a216-7e7d7539ba7f").endsWith("b50ad385-829d-3141-a216-7e7d7539ba7f.png"));
});

test("mods: desativar renomeia o jar com .disabled e ativar volta ao nome original", async () => {
  const { mkdtemp, mkdir, writeFile, readdir, rm } = await import("node:fs/promises");
  const os = await import("node:os");
  const { setModFileEnabled, installedFileName, removeModFile } = await import("../core/modrinth.js");
  const gameDir = await mkdtemp(path.join(os.tmpdir(), "yin-mod-"));
  try {
    await mkdir(path.join(gameDir, "mods"), { recursive: true });
    await writeFile(path.join(gameDir, "mods", "sodium.jar"), "x");
    const mod = { projectId: "AANobbMI", title: "Sodium", versionNumber: "1", fileName: "sodium.jar", dependency: false, enabled: true };
    await setModFileEnabled(gameDir, mod, false);
    assert.deepEqual(await readdir(path.join(gameDir, "mods")), ["sodium.jar.disabled"]);
    assert.equal(installedFileName({ ...mod, enabled: false }), "sodium.jar.disabled");
    await setModFileEnabled(gameDir, { ...mod, enabled: false }, true);
    assert.deepEqual(await readdir(path.join(gameDir, "mods")), ["sodium.jar"]);
    await removeModFile(gameDir, "sodium.jar");
    assert.deepEqual(await readdir(path.join(gameDir, "mods")), []);
  } finally {
    await rm(gameDir, { recursive: true, force: true });
  }
});

test("cosméticos: muda só a entrada Cosmetics do perfil ativo", async () => {
  const game = await mkdtemp(path.join(os.tmpdir(), "yin-cosm-"));
  const root = path.join(game, "yinclient");
  await mkdir(path.join(root, "profiles"), { recursive: true });
  await writeFile(path.join(root, "client.json"), JSON.stringify({ activeProfile: "PvP" }));
  await writeFile(path.join(root, "profiles", "PvP.json"), JSON.stringify({ version: 1, modules: { Zoom: { enabled: true } } }));

  await writeCosmetics(game, "1.8.9", true, { Capa: "Galáxia" });
  const saved = JSON.parse(await readFile(path.join(root, "profiles", "PvP.json"), "utf8"));
  assert.equal(saved.modules.Zoom.enabled, true);
  assert.equal(saved.modules.Cosmetics.settings.Capa, "Galáxia");
  assert.deepEqual((await readCosmetics(game, "1.8.9")).settings, { Capa: "Galáxia" });

  await writeCosmetics(game, "1.21.1", true, { Asas: "Anjo" });
  const modern = await readCosmetics(game, "1.21.1");
  assert.equal(modern.enabled, true);
  assert.deepEqual(modern.settings, { Asas: "Anjo" });

  await writeFile(path.join(root, "cosmeticos-suspensos.txt"), "x");
  await assert.rejects(writeCosmetics(game, "1.8.9", true, {}));
  await rm(game, { recursive: true, force: true });
});

test("ajustes do Java respeitam o coletor escolhido pelo usuário", () => {
  assert.ok(withSmoothFlags([], true).includes("-XX:+UseG1GC"));
  assert.deepEqual(withSmoothFlags(["-XX:+UseZGC"], true), ["-XX:+UseZGC"]);
  assert.deepEqual(withSmoothFlags(["-Da=1"], false), ["-Da=1"]);
});

test("login pela página: troca o código que volta em localhost usando PKCE", async () => {
  let sent: URLSearchParams | undefined;
  const login = await startBrowserLogin("app", async (_url, init) => {
    sent = init?.body as URLSearchParams;
    return new Response(JSON.stringify({ access_token: "a", refresh_token: "r" }));
  });
  const page = new URL(login.url);
  const redirect = page.searchParams.get("redirect_uri")!;
  // Um pedido com outro "state" não conclui o login.
  const stray = await fetch(`${redirect.replace("localhost", "127.0.0.1")}/?code=x&state=outro`);
  assert.equal(stray.status, 404);
  await fetch(`${redirect.replace("localhost", "127.0.0.1")}/?code=abc&state=${page.searchParams.get("state")}`);
  assert.equal((await login.tokens).refresh_token, "r");
  assert.equal(sent!.get("code"), "abc");
  assert.equal(sent!.get("redirect_uri"), redirect);
  const challenge = createHash("sha256").update(sent!.get("code_verifier")!).digest("base64url");
  assert.equal(page.searchParams.get("code_challenge"), challenge);
});

test("ping de servidor: lê ícone e jogadores e descarta ícone estranho", async () => {
  const icon = "data:image/png;base64,iVBORw0KGgo=";
  const server = createServer((socket) => {
    socket.once("data", () => {
      const body = Buffer.from(JSON.stringify({ favicon: icon, players: { online: 3, max: 20 } }), "utf8");
      const reply = Buffer.concat([varInt(0), varInt(body.length), body]);
      socket.end(Buffer.concat([varInt(reply.length), reply]));
    });
  });
  await new Promise<void>((resolve) => server.listen(0, "127.0.0.1", resolve));
  const status = await pingServer("127.0.0.1", (server.address() as { port: number }).port);
  server.close();
  assert.deepEqual(status, { favicon: icon, online: 3, max: 20 });
  assert.equal(parseStatus('{"favicon":"https://exemplo.com/x.png"}').favicon, null);
});

test("mods de desempenho: respeita o que já está na pasta e desliga sem apagar", async () => {
  const gameDir = await mkdtemp(path.join(os.tmpdir(), "yin-perf-"));
  const mods = path.join(gameDir, "mods");
  await mkdir(mods, { recursive: true });
  const list = PERFORMANCE_MODS["1.21.1"];
  // Todos presentes em alguma forma: nada é baixado.
  await writeFile(path.join(mods, modFile(list[0])), "a");
  await writeFile(path.join(mods, "lithium-fabric-0.1.jar.disabled"), "b");
  await writeFile(path.join(mods, "ferritecore-1.0.jar"), "c");
  await writeFile(path.join(mods, modFile(list[3])), "d");
  const offline = { fetcher: (async () => { throw new Error("sem rede"); }) as typeof fetch, retries: 0 };
  assert.deepEqual(await syncPerformanceMods(gameDir, "1.21.1", true, offline), []);

  await syncPerformanceMods(gameDir, "1.21.1", false, offline);
  const off = await readdir(mods);
  assert.ok(off.includes(`${modFile(list[0])}.yin-desligado`));
  assert.ok(off.includes("ferritecore-1.0.jar"), "mod que não é nosso fica como está");

  await syncPerformanceMods(gameDir, "1.21.1", true, offline);
  assert.ok((await readdir(mods)).includes(modFile(list[0])));
  assert.deepEqual(await syncPerformanceMods(gameDir, "1.8.9", true, offline), []);
});

test("atualização do launcher: só aceita versão mais nova, com soma e endereço do repositório", () => {
  const asset = {
    name: "YinLauncher-Instalador.exe",
    label: "Yin Launcher 0.10.0",
    digest: `sha256:${"a".repeat(64)}`,
    browser_download_url: "https://github.com/lvmmkkj/Yin-Client/releases/download/v1.0.0/YinLauncher-Instalador.exe",
  };
  const release = (changes: object) => ({ assets: [{ ...asset, ...changes }] });
  assert.equal(updateFromRelease(release({}), "0.9.1")?.version, "0.10.0");
  assert.equal(updateFromRelease(release({}), "0.10.0"), null);
  assert.equal(updateFromRelease(release({ digest: null }), "0.9.1"), null);
  assert.equal(updateFromRelease(release({ label: "" }), "0.9.1"), null);
  assert.equal(updateFromRelease(release({ browser_download_url: "https://exemplo.com/x.exe" }), "0.9.1"), null);
  assert.equal(isNewerVersion("1.0.0", "0.99.99"), true);
});

test("versão do launcher é a mesma no pacote e no Tauri", async () => {
  const root = new URL("../../", import.meta.url);
  const pkg = JSON.parse(await readFile(new URL("package.json", root), "utf8")) as { version: string };
  const tauri = JSON.parse(await readFile(new URL("src-tauri/tauri.conf.json", root), "utf8")) as { version: string };
  const cargo = /^version = "([^"]+)"/m.exec(await readFile(new URL("src-tauri/Cargo.toml", root), "utf8"))?.[1];
  assert.deepEqual([tauri.version, cargo], [pkg.version, pkg.version]);
});

test("loadVersionCatalog usa remoto, salva cache e cai para fallback offline", async () => {
  const dir = await mkdtemp(path.join(os.tmpdir(), "yin-catalog-"));
  try {
    const manifest = {
      latest: { release: "1.21.11", snapshot: "25w02a" },
      versions: [
        { id: "25w02a", type: "snapshot", url: "https://x/25w02a.json", sha1: "a", releaseTime: "2026-01-01T00:00:00Z" },
        { id: "1.21.11", type: "release", url: "https://x/1.21.11.json", sha1: "b", releaseTime: "2025-12-01T00:00:00Z" },
      ],
    };
    const remote = await loadVersionCatalog(dir, (async () => new Response(JSON.stringify(manifest), { status: 200 })) as typeof fetch);
    assert.equal(remote.source, "remote");
    assert.equal(remote.versions.length, 2);
    assert.equal(remote.versions[1]!.popular, true);

    const cached = await loadVersionCatalog(dir, (async () => { throw new Error("offline"); }) as typeof fetch);
    assert.equal(cached.source, "cache");
    assert.equal(cached.versions.length, 2);

    const emptyDir = await mkdtemp(path.join(os.tmpdir(), "yin-catalog-empty-"));
    try {
      const fallback = await loadVersionCatalog(emptyDir, (async () => { throw new Error("offline"); }) as typeof fetch);
      assert.equal(fallback.source, "fallback");
      assert.equal(fallback.versions.length, POPULAR_VERSIONS.length);
    } finally {
      await rm(emptyDir, { recursive: true, force: true });
    }
  } finally {
    await rm(dir, { recursive: true, force: true });
  }
});

test("Java exigido para snapshots", () => {
  assert.equal(requiredJavaMajor("24w14a"), 21);
  assert.equal(requiredJavaMajor("26w01a"), 25);
});

test("assets antigos: copia pelo nome e recusa caminho que escape da pasta", async () => {
  const dir = await mkdtemp(path.join(os.tmpdir(), "yin-legacy-"));
  try {
    const hash = "ab" + "0".repeat(38);
    await mkdir(path.join(dir, "objects", "ab"), { recursive: true });
    await writeFile(path.join(dir, "objects", "ab", hash), "som");
    const index = { virtual: true, objects: { "sound/step.ogg": { hash, size: 3 }, "../fora.txt": { hash, size: 3 } } };
    const target = path.join(dir, "virtual", "legacy");
    await copyByName(index, dir, target);
    assert.equal(await readFile(path.join(target, "sound", "step.ogg"), "utf8"), "som");
    assert.deepEqual((await readdir(path.join(dir, "virtual"))).sort(), ["legacy"]);
  } finally {
    await rm(dir, { recursive: true, force: true });
  }
});

test("mods: reconhece o mesmo mod em outra versão já na pasta", async () => {
  const dir = await mkdtemp(path.join(os.tmpdir(), "yin-mods-"));
  try {
    await mkdir(path.join(dir, "mods"), { recursive: true });
    await writeFile(path.join(dir, "mods", "fabric-api-0.102.0+1.21.jar"), "");
    await writeFile(path.join(dir, "mods", "sodium-fabric-0.5.13+mc1.20.1.jar.yin-desligado"), "");
    assert.equal(modPrefix("fabric-api-0.110.0+1.21.jar"), "fabric-api-");
    assert.equal(await findSameModFile(dir, "fabric-api-0.110.0+1.21.jar"), "fabric-api-0.102.0+1.21.jar");
    assert.equal(await findSameModFile(dir, "fabric-language-kotlin-1.12.0.jar"), null);
    await writeFile(path.join(dir, "mods", "fabric-api-extras-2.0.jar"), "");
    assert.equal(await findSameModFile(dir, "fabric-api-extras-2.1.jar"), "fabric-api-extras-2.0.jar");
    assert.equal(await findSameModFile(dir, "sodium-fabric-0.6.0+mc1.21.jar"), null);
  } finally {
    await rm(dir, { recursive: true, force: true });
  }
});
