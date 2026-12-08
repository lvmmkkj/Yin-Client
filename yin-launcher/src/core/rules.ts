import type { Rule } from "./types.js";

export interface RuleContext {
  osName: "windows" | "osx" | "linux";
  arch: "x86" | "x64" | "arm64";
  features?: Record<string, boolean>;
}

/** Contexto do sistema atual, derivado de process.platform / process.arch. */
export function currentContext(): RuleContext {
  const osName = process.platform === "win32" ? "windows" : process.platform === "darwin" ? "osx" : "linux";
  const arch = process.arch === "x64" ? "x64" : process.arch === "arm64" ? "arm64" : "x86";
  return { osName, arch };
}

/**
 * Avalia uma lista de regras no formato do Mojang. A regra padrão é "disallow";
 * uma regra com `allow` libera e uma com `disallow` bloqueia, na ordem em que aparecem.
 * Sem regras, o item vale sempre.
 */
export function evaluateRules(rules: Rule[] | undefined, ctx: RuleContext): boolean {
  if (!rules || rules.length === 0) {
    return true;
  }
  let allowed = false;
  for (const rule of rules) {
    if (!ruleMatches(rule, ctx)) {
      continue;
    }
    allowed = rule.action === "allow";
  }
  return allowed;
}

function ruleMatches(rule: Rule, ctx: RuleContext): boolean {
  if (rule.os) {
    if (rule.os.name && rule.os.name !== ctx.osName) {
      return false;
    }
    if (rule.os.arch && rule.os.arch !== ctx.arch) {
      return false;
    }
    // rule.os.version (regex da versão do SO) só aparece em regras de Windows 10+ para
    // bibliotecas opcionais; o launcher não a usa e deixa a regra passar.
  }
  if (rule.features) {
    for (const [feature, wanted] of Object.entries(rule.features)) {
      const has = ctx.features?.[feature] === true;
      if (has !== wanted) {
        return false;
      }
    }
  }
  return true;
}
