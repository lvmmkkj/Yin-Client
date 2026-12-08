import { useEffect, useState, type ReactNode } from "react";
import { api, inTauri } from "./bridge";
import { HomePage } from "./pages/Home";
import { InstancesPage } from "./pages/Instances";
import { NewInstancePage } from "./pages/NewInstance";
import { AccountsPage } from "./pages/Accounts";
import { ConsolePage } from "./pages/Console";
import { SettingsPage, applyAccent } from "./pages/Settings";
import { IconGear, IconHome, IconLayers, IconPlus, IconTerminal, IconUser } from "./components/Icons";

export type Page = "home" | "instances" | "new" | "accounts" | "console" | "settings";

const MAIN: { id: Page; label: string; icon: ReactNode }[] = [
  { id: "home", label: "Início", icon: <IconHome /> },
  { id: "instances", label: "Instâncias", icon: <IconLayers /> },
  { id: "new", label: "Nova instância", icon: <IconPlus /> },
  { id: "accounts", label: "Contas", icon: <IconUser /> },
];

const TOOLS: { id: Page; label: string; icon: ReactNode }[] = [
  { id: "console", label: "Console", icon: <IconTerminal /> },
  { id: "settings", label: "Configurações", icon: <IconGear /> },
];

export function App() {
  const [page, setPage] = useState<Page>("home");

  useEffect(() => {
    void api.getSettings().then((s) => applyAccent(s.accent)).catch(() => undefined);
  }, []);

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark" aria-hidden>☯</span>
          <div>
            <div className="brand-name">Yin Launcher</div>
            <div className="brand-sub">Yin-Client</div>
          </div>
        </div>

        <nav className="nav-group" aria-label="Principal">
          <div className="nav-label">Jogar</div>
          {MAIN.map((item) => (
            <NavButton key={item.id} item={item} active={page === item.id} onClick={() => setPage(item.id)} />
          ))}
        </nav>

        <nav className="nav-group" aria-label="Ferramentas">
          <div className="nav-label">Ferramentas</div>
          {TOOLS.map((item) => (
            <NavButton key={item.id} item={item} active={page === item.id} onClick={() => setPage(item.id)} />
          ))}
        </nav>

        <div className="sidebar-foot">
          <span className={`dot ${inTauri ? "ok" : ""}`} aria-hidden />
          {inTauri ? "Conectado ao núcleo" : "Prévia no navegador"}
        </div>
      </aside>

      <main className="content">
        {page === "home" && <HomePage onNavigate={setPage} />}
        {page === "instances" && <InstancesPage onNavigate={setPage} />}
        {page === "new" && <NewInstancePage onCreated={() => setPage("instances")} />}
        {page === "accounts" && <AccountsPage />}
        {page === "console" && <ConsolePage />}
        {page === "settings" && <SettingsPage />}
      </main>
    </div>
  );
}

function NavButton({ item, active, onClick }: { item: { label: string; icon: ReactNode }; active: boolean; onClick: () => void }) {
  return (
    <button className={active ? "nav active" : "nav"} onClick={onClick} aria-current={active ? "page" : undefined}>
      {item.icon}
      <span>{item.label}</span>
    </button>
  );
}
