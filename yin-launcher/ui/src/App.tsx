import { useEffect, useState, type ReactNode } from "react";
import { api, inTauri } from "./bridge";
import { HomePage } from "./pages/Home";
import { InstancesPage } from "./pages/Instances";
import { NewInstancePage } from "./pages/NewInstance";
import { AccountsPage } from "./pages/Accounts";
import { ConsolePage } from "./pages/Console";
import { ModsPage } from "./pages/Mods";
import { SettingsPage, applyAppearance } from "./pages/Settings";
import { IconGear, IconHome, IconLayers, IconPlus, IconTerminal, IconUser } from "./components/Icons";

export type Page = "home" | "instances" | "new" | "accounts" | "console" | "settings" | "mods";

const TABS: { id: Page; label: string; icon: ReactNode }[] = [
  { id: "home", label: "Início", icon: <IconHome /> },
  { id: "instances", label: "Instâncias", icon: <IconLayers /> },
  { id: "new", label: "Nova instância", icon: <IconPlus /> },
  { id: "accounts", label: "Contas", icon: <IconUser /> },
];

export function App() {
  const [page, setPage] = useState<Page>("home");
  const [hasMicrosoft, setHasMicrosoft] = useState(false);
  const [modsInstanceId, setModsInstanceId] = useState("");
  // A tela de mods fica dentro de Instâncias, então a aba continua marcada.
  const activePage = page === "mods" ? "instances" : page;

  useEffect(() => {
    void api.getSettings().then((s) => applyAppearance(s)).catch(() => undefined);
  }, []);

  // A aba Contas só aparece sem conta Microsoft conectada. Confere ao trocar de tela.
  useEffect(() => {
    void api.listAccounts()
      .then((list) => setHasMicrosoft(list.some((a) => a.kind === "microsoft")))
      .catch(() => setHasMicrosoft(false));
  }, [page]);

  const visibleTabs = TABS.filter((tab) => tab.id !== "accounts" || !hasMicrosoft || page === "accounts");

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand">
          <span className="brand-mark" aria-hidden>☯</span>
          <div>
            <div className="brand-name">Yin Launcher</div>
            <div className="brand-sub">
              <span className={`dot ${inTauri ? "ok" : ""}`} aria-hidden />
              {inTauri ? "Conectado ao núcleo" : "Prévia no navegador"}
            </div>
          </div>
        </div>

        <nav className="tabs" aria-label="Principal">
          {visibleTabs.map((tab) => (
            <button
              key={tab.id}
              className={activePage === tab.id ? "tab active" : "tab"}
              onClick={() => setPage(tab.id)}
              aria-current={activePage === tab.id ? "page" : undefined}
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

      <main className="content">
        {page === "home" && <HomePage onNavigate={setPage} />}
        {page === "instances" && (
          <InstancesPage
            onNavigate={setPage}
            onOpenMods={(id) => {
              setModsInstanceId(id);
              setPage("mods");
            }}
          />
        )}
        {page === "mods" && <ModsPage instanceId={modsInstanceId} onBack={() => setPage("instances")} />}
        {page === "new" && <NewInstancePage onCreated={() => setPage("instances")} />}
        {page === "accounts" && <AccountsPage />}
        {page === "console" && <ConsolePage />}
        {page === "settings" && <SettingsPage />}
      </main>
    </div>
  );
}
