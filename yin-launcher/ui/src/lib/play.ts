import { get, writable } from "svelte/store";
import { api, type AccountView, type InstanceView } from "./bridge";
import { launch } from "./running";

/** Instância e conta escolhidas para o Jogar, as mesmas na barra lateral e no Início. */
export const instances = writable<InstanceView[] | null>(null);
export const accounts = writable<AccountView[] | null>(null);
export const chosenInstance = writable("");
export const chosenAccount = writable("");

/** Relê instâncias e contas, mantendo a escolha quando ela ainda existe. */
export async function refreshPlay(): Promise<void> {
  const [list, people] = await Promise.all([api.listInstances(), api.listAccounts()]);
  const recent = [...list].sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0));
  instances.set(recent);
  accounts.set(people);
  chosenInstance.update((id) => (recent.some((i) => i.id === id) ? id : recent[0]?.id ?? ""));
  chosenAccount.update((uuid) => (people.some((a) => a.uuid === uuid) ? uuid : people[0]?.uuid ?? ""));
}

/** Abre o jogo e devolve os avisos do launcher. */
export async function playChosen(instanceId = get(chosenInstance), serverId?: string, repair?: boolean): Promise<string[]> {
  const account = get(chosenAccount);
  const result = await launch(instanceId, () => api.play(instanceId, account, serverId, repair));
  void refreshPlay().catch(() => undefined);
  return result.notes;
}
