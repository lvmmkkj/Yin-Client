using System;
using System.Collections.Generic;
using System.IO;
using System.Net;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;

namespace YinInstalador
{
    /// <summary>A versão publicada mais recente.</summary>
    public sealed class Publicacao
    {
        public string Versao;
        public string Arquivo;
        public string Endereco;
        public string Sha256;
    }

    /// <summary>Tudo o que o instalador faz, sem a janela.</summary>
    public static class Instalacao
    {
        public const string Recente = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases/latest";
        public const string Downloads = "https://github.com/lvmmkkj/Yin-Client/releases/download/";
        public const string SiteDoForge = "https://files.minecraftforge.net/net/minecraftforge/forge/index_1.8.9.html";
        private const string Perfil = "yinclient";
        private static readonly Regex JarDoClient = new Regex(@"^yinclient-\d+(\.\d+)*\.jar$");
        private static readonly string[] Preferencias = { "options.txt", "optionsof.txt", "servers.dat" };

        public static string PastaPadrao()
        {
            return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), ".minecraft");
        }

        /// <summary>A pasta de jogo própria, ao lado da pasta do Minecraft.</summary>
        public static string PastaPropria(string minecraft)
        {
            string acima = Path.GetDirectoryName(Path.GetFullPath(minecraft).TrimEnd(Path.DirectorySeparatorChar));
            return Path.Combine(acima, ".yinclient");
        }

        /// <returns>O nome da versão do Forge 1.8.9 instalada, ou null.</returns>
        public static string AcharForge(string minecraft)
        {
            string versoes = Path.Combine(minecraft, "versions");
            if (!Directory.Exists(versoes))
            {
                return null;
            }
            string achada = null;
            foreach (string pasta in Directory.GetDirectories(versoes))
            {
                string nome = Path.GetFileName(pasta);
                string descricao = Path.Combine(pasta, nome + ".json");
                if (nome.IndexOf("1.8.9", StringComparison.Ordinal) < 0 || !File.Exists(descricao))
                {
                    continue;
                }
                if (File.ReadAllText(descricao).Contains("net.minecraftforge.fml.common.launcher.FMLTweaker")
                    && (achada == null || nome.Contains("11.15.1.2318")))
                {
                    achada = nome;
                }
            }
            return achada;
        }

        public static bool TemPerfis(string minecraft)
        {
            return ArquivosDePerfis(minecraft).Count > 0;
        }

        private static List<string> ArquivosDePerfis(string minecraft)
        {
            List<string> achados = new List<string>();
            foreach (string nome in new[] { "launcher_profiles.json", "launcher_profiles_microsoft_store.json" })
            {
                string arquivo = Path.Combine(minecraft, nome);
                if (File.Exists(arquivo))
                {
                    achados.Add(arquivo);
                }
            }
            return achados;
        }

        public static Publicacao LerPublicacao(string json)
        {
            try
            {
                Dictionary<string, object> raiz = Json().Deserialize<Dictionary<string, object>>(json);
                string versao = Regex.Replace((string)raiz["tag_name"], "^v", "");
                if (!Regex.IsMatch(versao, @"^\d{1,4}(\.\d{1,4}){1,3}$"))
                {
                    throw new InvalidDataException("A versão publicada tem um formato inesperado.");
                }
                string arquivo = "yinclient-" + versao + ".jar";
                foreach (object item in (System.Collections.IEnumerable)raiz["assets"])
                {
                    Dictionary<string, object> anexo = (Dictionary<string, object>)item;
                    if ((string)anexo["name"] != arquivo)
                    {
                        continue;
                    }
                    string endereco = (string)anexo["browser_download_url"];
                    string assinatura = (string)anexo["digest"];
                    if (endereco != Downloads + "v" + versao + "/" + arquivo
                        || !Regex.IsMatch(assinatura, "^sha256:[0-9a-f]{64}$"))
                    {
                        throw new InvalidDataException("O arquivo publicado tem endereço ou assinatura inesperados.");
                    }
                    return new Publicacao
                    {
                        Versao = versao,
                        Arquivo = arquivo,
                        Endereco = endereco,
                        Sha256 = assinatura.Substring(7)
                    };
                }
                throw new InvalidDataException("A versão publicada não tem o arquivo do client.");
            }
            catch (InvalidDataException)
            {
                throw;
            }
            catch (Exception erro)
            {
                throw new InvalidDataException("O GitHub respondeu de um jeito inesperado.", erro);
            }
        }

        public static Publicacao ProcurarPublicacao()
        {
            return LerPublicacao(Encoding.UTF8.GetString(Baixar(Recente, 512 * 1024)));
        }

        public static byte[] Baixar(string endereco, int limite)
        {
            // TLS 1.2, que o .NET 4 não liga sozinho.
            ServicePointManager.SecurityProtocol |= (SecurityProtocolType)3072;
            HttpWebRequest pedido = (HttpWebRequest)WebRequest.Create(endereco);
            pedido.UserAgent = "YinClient";
            pedido.Timeout = 20000;
            pedido.ReadWriteTimeout = 30000;
            using (WebResponse resposta = pedido.GetResponse())
            using (Stream entrada = resposta.GetResponseStream())
            using (MemoryStream corpo = new MemoryStream())
            {
                byte[] bloco = new byte[16384];
                for (int lido = entrada.Read(bloco, 0, bloco.Length); lido > 0;
                    lido = entrada.Read(bloco, 0, bloco.Length))
                {
                    corpo.Write(bloco, 0, lido);
                    if (corpo.Length > limite)
                    {
                        throw new InvalidDataException("A resposta veio grande demais.");
                    }
                }
                return corpo.ToArray();
            }
        }

        public static bool Confere(Publicacao publicacao, byte[] conteudo)
        {
            using (SHA256 conta = SHA256.Create())
            {
                string soma = BitConverter.ToString(conta.ComputeHash(conteudo)).Replace("-", "").ToLowerInvariant();
                return soma == publicacao.Sha256;
            }
        }

        /// <returns>A versão do client que está na pasta, ou null.</returns>
        public static string VersaoInstalada(string mods)
        {
            if (!Directory.Exists(mods))
            {
                return null;
            }
            foreach (string arquivo in Directory.GetFiles(mods, "yinclient-*.jar"))
            {
                string nome = Path.GetFileName(arquivo);
                if (JarDoClient.IsMatch(nome))
                {
                    return nome.Substring(10, nome.Length - 14);
                }
            }
            return null;
        }

        public static string PastaDeMods(string minecraft, bool perfilProprio)
        {
            return perfilProprio
                ? Path.Combine(PastaPropria(minecraft), "mods")
                : Path.Combine(Path.Combine(minecraft, "mods"), "1.8.9");
        }

        /// <summary>
        /// Coloca o client na pasta escolhida e, no modo de perfil próprio, cria o perfil no launcher.
        /// </summary>
        /// <returns>O que dizer ao usuário.</returns>
        public static string Instalar(string minecraft, bool perfilProprio, Publicacao publicacao, byte[] conteudo)
        {
            if (!Confere(publicacao, conteudo))
            {
                throw new InvalidDataException("O arquivo baixado não confere com o publicado. Tente de novo.");
            }
            string forge = AcharForge(minecraft);
            if (forge == null)
            {
                throw new InvalidOperationException("Instale primeiro o Forge 1.8.9.");
            }
            // Na pasta comum, uma versão deixada direto em "mods" seria carregada junto.
            Colocar(PastaDeMods(minecraft, perfilProprio), publicacao, conteudo,
                perfilProprio ? null : Path.Combine(minecraft, "mods"));
            if (!perfilProprio)
            {
                return "Yin Client " + publicacao.Versao + " instalado. Abra o jogo com o Forge 1.8.9.";
            }
            string jogo = PastaPropria(minecraft);
            foreach (string nome in Preferencias)
            {
                string origem = Path.Combine(minecraft, nome);
                string copia = Path.Combine(jogo, nome);
                if (File.Exists(origem) && !File.Exists(copia))
                {
                    File.Copy(origem, copia);
                }
            }
            CriarPerfil(minecraft, forge, jogo);
            return "Yin Client " + publicacao.Versao + " instalado. No Minecraft Launcher, escolha o perfil Yin Client.";
        }

        /// <summary>Coloca o client nos mods de uma instância do PrismLauncher.</summary>
        /// <returns>O que dizer ao usuário.</returns>
        public static string InstalarNaInstancia(Instancia instancia, Publicacao publicacao, byte[] conteudo)
        {
            if (!Confere(publicacao, conteudo))
            {
                throw new InvalidDataException("O arquivo baixado não confere com o publicado. Tente de novo.");
            }
            Colocar(instancia.Mods, publicacao, conteudo, Path.Combine(instancia.Mods, "1.8.9"));
            return "Yin Client " + publicacao.Versao + " instalado. Abra a instância " + instancia.Nome
                + " no PrismLauncher.";
        }

        /// <summary>Grava o jar na pasta e tira as versões antigas dela e da pasta vizinha.</summary>
        private static void Colocar(string mods, Publicacao publicacao, byte[] conteudo, string vizinha)
        {
            Directory.CreateDirectory(mods);
            string destino = Path.Combine(mods, publicacao.Arquivo);
            string provisorio = destino + ".novo";
            File.WriteAllBytes(provisorio, conteudo);
            try
            {
                RemoverAntigos(mods);
                if (vizinha != null)
                {
                    RemoverAntigos(vizinha);
                }
                File.Move(provisorio, destino);
            }
            catch (UnauthorizedAccessException)
            {
                throw EmUso(provisorio);
            }
            catch (IOException)
            {
                throw EmUso(provisorio);
            }
        }

        /// <summary>O Windows não deixa apagar um mod que o jogo está usando.</summary>
        private static IOException EmUso(string provisorio)
        {
            File.Delete(provisorio);
            return new IOException("Feche o Minecraft e tente de novo: a versão antiga está em uso.");
        }

        private static void RemoverAntigos(string pasta)
        {
            if (!Directory.Exists(pasta))
            {
                return;
            }
            foreach (string arquivo in Directory.GetFiles(pasta, "yinclient-*.jar"))
            {
                if (JarDoClient.IsMatch(Path.GetFileName(arquivo)))
                {
                    File.Delete(arquivo);
                }
            }
        }

        /// <summary>Acrescenta ou atualiza o perfil, guardando uma cópia do arquivo original.</summary>
        public static void CriarPerfil(string minecraft, string forge, string jogo)
        {
            List<string> arquivos = ArquivosDePerfis(minecraft);
            if (arquivos.Count == 0)
            {
                throw new InvalidOperationException(
                    "Não achei os perfis do launcher. Abra o Minecraft Launcher uma vez ou use a pasta comum.");
            }
            foreach (string arquivo in arquivos)
            {
                Dictionary<string, object> raiz;
                try
                {
                    raiz = Json().Deserialize<Dictionary<string, object>>(File.ReadAllText(arquivo));
                }
                catch (ArgumentException erro)
                {
                    throw new InvalidDataException("O arquivo de perfis do launcher está ilegível.", erro);
                }
                string copia = arquivo + ".antes-do-yin";
                if (!File.Exists(copia))
                {
                    File.Copy(arquivo, copia);
                }
                if (!raiz.ContainsKey("profiles"))
                {
                    raiz["profiles"] = new Dictionary<string, object>();
                }
                Dictionary<string, object> perfis = (Dictionary<string, object>)raiz["profiles"];
                string agora = DateTime.UtcNow.ToString("yyyy-MM-dd'T'HH:mm:ss.fff'Z'",
                    System.Globalization.CultureInfo.InvariantCulture);
                Dictionary<string, object> perfil = perfis.ContainsKey(Perfil)
                    ? (Dictionary<string, object>)perfis[Perfil]
                    : new Dictionary<string, object> { { "created", agora }, { "icon", "Furnace" } };
                perfil["name"] = "Yin Client";
                perfil["type"] = "custom";
                perfil["lastVersionId"] = forge;
                perfil["gameDir"] = jogo;
                perfil["lastUsed"] = agora;
                perfis[Perfil] = perfil;
                File.WriteAllText(arquivo, Json().Serialize(raiz), new UTF8Encoding(false));
            }
        }

        private static JavaScriptSerializer Json()
        {
            JavaScriptSerializer json = new JavaScriptSerializer();
            json.MaxJsonLength = 16 * 1024 * 1024;
            return json;
        }
    }
}
