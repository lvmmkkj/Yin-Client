import { useEffect, useState } from "react";
import { api, inTauri } from "./bridge";
import { HomePage } from "./pages/Home";
import { InstancesPage } from "./pages/Instances";
import { NewInstancePage } from "./pages/NewInstance";
import { AccountsPage } from "./pages/Accounts";
import { ConsolePage } from "./pages/Console";
import { SettingsPage, applyAccent } from "./pages/Settings";

type Page = "home" | "instances" | "new" | "accounts" | "console" | "settings";

const NAV: { id: Page; label: string }[] = [
  { id: "home", label: "Início" },
  { id: "instances", label: "Minhas instâncias" },
  { id: "new", label: "Nova instância" },
  { id: "accounts", label: "Contas" },
  { id: "console", label: "Console" },
  { id: "settings", label: "Configurações" },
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
          <span className="mark" aria-hidden>☯</span>
          <span>Yin Launcher</span>
        </div>
        <nav>
          {NAV.map((item) => (
            <button
              key={item.id}
              className={page === item.id ? "nav active" : "nav"}
              onClick={() => setPage(item.id)}
            >
              {item.label}
            </button>
          ))}
        </nav>
        {!inTauri && <p className="preview-tag">Prévia no navegador</p>}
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
