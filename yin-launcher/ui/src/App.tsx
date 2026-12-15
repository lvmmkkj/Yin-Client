import { lazy, Suspense, useEffect, useState, type ReactNode } from "react";
import { api, applyLauncherUpdate, launcherUpdate, setMinimized, subscribeLauncherEvents } from "./bridge";
import { HomePage } from "./pages/Home";
import { applyAppearance } from "./appearance";
import { startLogs } from "./logs";
import { startRunning } from "./running";
import { IconGear, IconHome, IconLayers, IconNews, IconShirt, IconTerminal, IconUser } from "./components/Icons";
import logo from "./assets/logo.svg";

// Só o Início entra na abertura; as outras telas são carregadas quando visitadas.
const InstancesPage = lazy(() => import("./pages/Instances").then((m) => ({ default: m.InstancesPage })));
const InstancePage = lazy(() => import("./pages/InstanceSettings").then((m) => ({ default: m.InstancePage })));
const NewInstancePage = lazy(() => import("./pages/NewInstance").then((m) => ({ default: m.NewInstancePage })));
const NewsPage = lazy(() => import("./pages/News").then((m) => ({ default: m.NewsPage })));
const CosmeticsPage = lazy(() => import("./pages/Cosmetics").then((m) => ({ default: m.CosmeticsPage })));
const AccountsPage = lazy(() => import("./pages/Accounts").then((m) => ({ default: m.AccountsPage })));
const ConsolePage = lazy(() => import("./pages/Console").then((m) => ({ default: m.ConsolePage })));
const SettingsPage = lazy(() => import("./pages/Settings").then((m) => ({ default: m.SettingsPage })));

export type Page = "home" | "instances" | "instance" | "new" | "news" | "cosmetics" | "accounts" | "console" | "settings";

const TABS: { id: Page; label: string; icon: ReactNode }[] = [
  { id: "home", label: "Início", icon: <IconHome /> },
  { id: "instances", label: "Instâncias", icon: <IconLayers /> },
  { id: "news", label: "Novidades", icon: <IconNews /> },
  { id: "cosmetics", label: "Cosméticos", icon: <IconShirt /> },
  { id: "accounts", label: "Contas", icon: <IconUser /> },
];

export function App() {
  const [page, setPage] = useState<Page>("home");
  const [hasMicrosoft, setHasMicrosoft] = useState(false);
  const [instanceId, setInstanceId] = useState("");
  const [cosmeticsFor, setCosmeticsFor] = useState("");
  // Nova instância e Configurar ficam dentro de Instâncias, então a aba continua marcada.
  const activePage = page === "instance" || page === "new" ? "instances" : page;

  useEffect(() => {
    startLogs();
    startRunning();
    void api.getSettings().then(applyAppearance).catch(() => undefined);
  }, []);

  // Atualização do próprio launcher: instala sozinho na abertura.
  const [update, setUpdate] = useState<{ version: string; busy: boolean; error?: string } | null>(null);
  const install = (version: string) => {
    setUpdate({ version, busy: true });
    void applyLauncherUpdate().catch((e) => setUpdate({ version, busy: false, error: String(e) }));
  };
  useEffect(() => {
    void launcherUpdate().then((found) => {
      if (!found) return;
      if (found.auto) install(found.version);
      else setUpdate({ version: found.version, busy: false });
    }).catch(() => undefined);
  }, []);

  // O que fazer com a janela quando o jogo abre e fecha (Configurações → Jogo).
  useEffect(() => {
    let stop: () => void = () => undefined;
    let cancelled = false;
    let minimized = false;
    void subscribeLauncherEvents((event) => {
      if (event === "started") {
        void api.getSettings().then(async (s) => {
          if (s.consoleOnPlay) {
            setPage("console");
          }
          if (s.minimizeOnPlay) {
            minimized = true;
            await setMinimized(true);
          }
        });
      } else if (event === "exited" && minimized) {
        minimized = false;
        void setMinimized(false);
      }
    }).then((off) => {
      if (cancelled) {
        off();
      } else {
        stop = off;
      }
    });
    return () => {
      cancelled = true;
      stop();
    };
  }, []);

  // A aba Contas só aparece sem conta Microsoft conectada. Confere ao trocar de tela.
  useEffect(() => {
    void api.listAccounts()
      .then((list) => setHasMicrosoft(list.some((a) => a.kind === "microsoft")))
      .catch(() => setHasMicrosoft(false));
  }, [page]);

  const visibleTabs = TABS.filter((tab) => tab.id !== "accounts" || !hasMicrosoft || page === "accounts");
  const configure = (id: string) => {
    setInstanceId(id);
    setPage("instance");
  };
  const cosmetics = (id: string) => {
    setCosmeticsFor(id);
    setPage("cosmetics");
  };

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand">
          <img className="brand-mark" src={logo} alt="" />
          <div>
            <div className="brand-name">Yin Launcher</div>
          </div>
        </div>

        <nav className="tabs" aria-label="Principal">
          {visibleTabs.map((tab) => (
            <button
              key={tab.id}
              className={activePage === tab.id ? "tab active" : "tab"}
              onClick={() => { setCosmeticsFor(""); setPage(tab.id); }}
              aria-current={activePage === tab.id ? "page" : undefined}
              title={tab.label}
            >
              {tab.icon}
              <span>{tab.label}</span>
            </button>
          ))}
        </nav>

        <div className="top-actions">
          <button className={page === "console" ? "icon-btn active" : "icon-btn"} onClick={() => setPage("console")} title="Console" aria-label="Console">
            <IconTerminal />
          </button>
          <button className={page === "settings" ? "icon-btn active" : "icon-btn"} onClick={() => setPage("settings")} title="Configurações" aria-label="Configurações">
            <IconGear />
          </button>
        </div>
      </header>

      {update && (
        <div className={update.busy ? "update-bar busy" : "update-bar"} role="status">
          <span>
            {update.busy
              ? `Atualizando o Yin Launcher para a ${update.version}… ele reabre sozinho.`
              : update.error ?? `O Yin Launcher ${update.version} está disponível.`}
          </span>
          {!update.busy && <button className="btn" onClick={() => install(update.version)}>Atualizar agora</button>}
        </div>
      )}

      <main className="content" key={page}>
        <Suspense fallback={<p className="muted">Carregando…</p>}>
          {page === "home" && <HomePage onNavigate={setPage} onConfigure={configure} />}
          {page === "instances" && <InstancesPage onNavigate={setPage} onConfigure={configure} />}
          {page === "instance" && <InstancePage instanceId={instanceId} onNavigate={setPage} onCosmetics={cosmetics} onOpen={configure} />}
          {page === "new" && <NewInstancePage onCreated={() => setPage("instances")} onBack={() => setPage("instances")} />}
          {page === "news" && <NewsPage />}
          {page === "cosmetics" && <CosmeticsPage initialInstance={cosmeticsFor} onNavigate={setPage} />}
          {page === "accounts" && <AccountsPage onNavigate={setPage} />}
          {page === "console" && <ConsolePage />}
          {page === "settings" && <SettingsPage />}
        </Suspense>
      </main>
    </div>
  );
}
