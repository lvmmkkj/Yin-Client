using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;
using YinInstalador;

namespace YinLauncher
{
    /// <summary>
    /// Atualiza o próprio launcher: baixa o YinClient-Launcher.exe da última release,
    /// confere a soma sha256 publicada pelo GitHub, troca o .exe e reabre.
    /// Qualquer falha é silenciosa: o launcher abre na versão atual.
    /// </summary>
    public static class AutoAtualizacao
    {
        private const string Arquivo = "YinClient-Launcher.exe";

        /// <returns>true quando o launcher novo foi aberto e este deve fechar.</returns>
        public static bool Tentar()
        {
            string atual = Process.GetCurrentProcess().MainModule.FileName;
            string velho = atual + ".old";
            string novo = atual + ".new";
            try { if (File.Exists(velho)) File.Delete(velho); } catch { }

            foreach (string arg in Environment.GetCommandLineArgs())
            {
                if (arg == "--atualizado" || arg == "--sem-atualizar") return false;
            }

            try
            {
                string json = Encoding.UTF8.GetString(Instalacao.Baixar(Instalacao.Recente, 512 * 1024));
                Dictionary<string, object> raiz = new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(json);
                string versao = Regex.Replace((string)raiz["tag_name"], "^v", "");
                if (!Regex.IsMatch(versao, @"^\d{1,4}(\.\d{1,4}){1,3}$") || !MaisNova(versao, VersaoLauncher.Atual))
                {
                    return false;
                }

                foreach (object item in (System.Collections.IEnumerable)raiz["assets"])
                {
                    Dictionary<string, object> anexo = (Dictionary<string, object>)item;
                    if ((string)anexo["name"] != Arquivo) continue;

                    string endereco = (string)anexo["browser_download_url"];
                    string assinatura = anexo.ContainsKey("digest") ? anexo["digest"] as string : null;
                    if (endereco != Instalacao.Downloads + "v" + versao + "/" + Arquivo
                        || assinatura == null || !Regex.IsMatch(assinatura, "^sha256:[0-9a-f]{64}$"))
                    {
                        return false;
                    }

                    byte[] conteudo = Instalacao.Baixar(endereco, 32 * 1024 * 1024);
                    using (SHA256 conta = SHA256.Create())
                    {
                        string soma = BitConverter.ToString(conta.ComputeHash(conteudo)).Replace("-", "").ToLowerInvariant();
                        if (soma != assinatura.Substring(7)) return false;
                    }

                    File.WriteAllBytes(novo, conteudo);
                    File.Move(atual, velho);
                    try
                    {
                        File.Move(novo, atual);
                    }
                    catch
                    {
                        File.Move(velho, atual);
                        throw;
                    }
                    Process.Start(new ProcessStartInfo(atual, "--atualizado") { UseShellExecute = false });
                    return true;
                }
            }
            catch
            {
                try { if (File.Exists(novo)) File.Delete(novo); } catch { }
            }
            return false;
        }

        private static bool MaisNova(string a, string b)
        {
            if (!Regex.IsMatch(b ?? "", @"^\d{1,4}(\.\d{1,4}){1,3}$")) return false; // build "dev"
            string[] x = a.Split('.'), y = b.Split('.');
            for (int i = 0; i < Math.Max(x.Length, y.Length); i++)
            {
                int p = i < x.Length ? int.Parse(x[i]) : 0;
                int q = i < y.Length ? int.Parse(y[i]) : 0;
                if (p != q) return p > q;
            }
            return false;
        }
    }
}
