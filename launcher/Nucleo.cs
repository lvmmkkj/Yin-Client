using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;
using YinInstalador;

namespace YinLauncher
{
    /// <summary>As escolhas do usuário, guardadas em um arquivo "chave=valor".</summary>
    public sealed class Ajustes
    {
        public string Prism = "";
        public string Instancia = "";
        public bool FecharAoJogar = true;
        /// <summary>Instalar os mods de desempenho nas versões em Fabric.</summary>
        public bool Desempenho = true;
        /// <summary>A versão do jogo escolhida no launcher.</summary>
        public string Versao = Edicao.Classica;
        private readonly Dictionary<string, string> outras = new Dictionary<string, string>();

        /// <returns>A instância guardada para a versão, ou vazio.</returns>
        public string InstanciaDe(string versao)
        {
            if (versao == Edicao.Classica)
            {
                return Instancia;
            }
            string id;
            return outras.TryGetValue(versao, out id) ? id : "";
        }

        public void Lembrar(string versao, string id)
        {
            if (versao == Edicao.Classica)
            {
                Instancia = id;
            }
            else
            {
                outras[versao] = id;
            }
        }

        public static string ArquivoPadrao()
        {
            return Path.Combine(Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "YinClient"), "launcher.ini");
        }

        /// <summary>Um arquivo ausente ou ilegível vira os valores iniciais.</summary>
        public static Ajustes Ler(string arquivo)
        {
            Ajustes ajustes = new Ajustes();
            try
            {
                if (File.Exists(arquivo))
                {
                    foreach (string linha in File.ReadAllLines(arquivo, Encoding.UTF8))
                    {
                        int corte = linha.IndexOf('=');
                        if (corte < 0)
                        {
                            continue;
                        }
                        string chave = linha.Substring(0, corte);
                        string valor = linha.Substring(corte + 1);
                        if (chave == "prism")
                        {
                            ajustes.Prism = valor;
                        }
                        else if (chave == "instancia")
                        {
                            ajustes.Instancia = valor;
                        }
                        else if (chave == "versao")
                        {
                            ajustes.Versao = Edicao.De(valor).Jogo;
                        }
                        else if (chave.StartsWith("instancia.", StringComparison.Ordinal))
                        {
                            ajustes.Lembrar(chave.Substring(10), valor);
                        }
                        else if (chave == "desempenho")
                        {
                            ajustes.Desempenho = valor != "nao";
                        }
                        else if (chave == "fechar")
                        {
                            ajustes.FecharAoJogar = valor != "nao";
                        }
                    }
                }
            }
            catch (IOException)
            {
            }
            catch (UnauthorizedAccessException)
            {
            }
            return ajustes;
        }

        public void Gravar(string arquivo)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(arquivo));
            List<string> linhas = new List<string>
            {
                "prism=" + Prism,
                "instancia=" + Instancia,
                "fechar=" + (FecharAoJogar ? "sim" : "nao"),
                "versao=" + Versao,
                "desempenho=" + (Desempenho ? "sim" : "nao")
            };
            foreach (KeyValuePair<string, string> outra in outras)
            {
                linhas.Add("instancia." + outra.Key + "=" + outra.Value);
            }
            File.WriteAllLines(arquivo, linhas.ToArray(), new UTF8Encoding(false));
        }
    }

    /// <summary>Uma entrada da aba de novidades.</summary>
    public sealed class Novidade
    {
        public string Titulo;
        public string Texto;
    }

    /// <summary>
    /// O que o launcher faz, sem a janela. Quem baixa o jogo e cuida da conta é o PrismLauncher:
    /// nada aqui lê ou grava contas.
    /// </summary>
    public static class Nucleo
    {
        public const string Apoio = "https://livepix.gg/lvmmkkj";
        public const string SiteDoPrism = "https://prismlauncher.org/download/windows/";
        public const string Versoes = "https://api.github.com/repos/lvmmkkj/Yin-Client/releases?per_page=8";
        public const string Forge = "11.15.1.2318";
        public const string PrismRecente =
            "https://api.github.com/repos/PrismLauncher/PrismLauncher/releases/latest";
        private const string PrismDownloads = "https://github.com/PrismLauncher/PrismLauncher/releases/download/";
        private const string NomeDaInstancia = "Yin Client";
        private const string Icone = "yinclient";

        /// <returns>O prismlauncher.exe: o escolhido, se existir, ou um dos lugares comuns; senão null.</returns>
        public static string AcharPrism(string escolhido)
        {
            List<string> lugares = new List<string>();
            lugares.Add(escolhido);
            string local = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            lugares.Add(Path.Combine(local, @"Programs\PrismLauncher\prismlauncher.exe"));
            foreach (string variavel in new[] { "ProgramW6432", "ProgramFiles", "ProgramFiles(x86)" })
            {
                string raiz = Environment.GetEnvironmentVariable(variavel);
                if (!string.IsNullOrEmpty(raiz))
                {
                    lugares.Add(Path.Combine(raiz, @"PrismLauncher\prismlauncher.exe"));
                }
            }
            string usuario = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            lugares.Add(Path.Combine(usuario, @"scoop\apps\prismlauncher\current\prismlauncher.exe"));
            foreach (string lugar in lugares)
            {
                if (!string.IsNullOrEmpty(lugar) && File.Exists(lugar))
                {
                    return lugar;
                }
            }
            return null;
        }

        /// <summary>O instalador oficial para Windows, na versão publicada pelo próprio PrismLauncher.</summary>
        /// <param name="arm">Se o processador é ARM.</param>
        public static Publicacao LerPrism(string json, bool arm)
        {
            try
            {
                Dictionary<string, object> raiz =
                    new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(json);
                string versao = (string)raiz["tag_name"];
                if (!Regex.IsMatch(versao, @"^\d{1,4}(\.\d{1,4}){1,3}$"))
                {
                    throw new InvalidDataException("A versão do Prism tem um formato inesperado.");
                }
                string arquivo = "PrismLauncher-Windows-MSVC-" + (arm ? "arm64-" : "") + "Setup-" + versao + ".exe";
                foreach (object item in (System.Collections.IEnumerable)raiz["assets"])
                {
                    Dictionary<string, object> anexo = (Dictionary<string, object>)item;
                    if ((string)anexo["name"] != arquivo)
                    {
                        continue;
                    }
                    string endereco = (string)anexo["browser_download_url"];
                    string assinatura = (string)anexo["digest"];
                    if (endereco != PrismDownloads + versao + "/" + arquivo
                        || !Regex.IsMatch(assinatura, "^sha256:[0-9a-f]{64}$"))
                    {
                        throw new InvalidDataException("O instalador do Prism tem endereço ou assinatura inesperados.");
                    }
                    return new Publicacao
                    {
                        Versao = versao,
                        Arquivo = arquivo,
                        Endereco = endereco,
                        Sha256 = assinatura.Substring(7)
                    };
                }
                throw new InvalidDataException("Não achei o instalador do Prism para Windows.");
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

        /// <summary>Só grava o instalador se ele for exatamente o publicado, em uma pasta nova.</summary>
        /// <returns>O caminho do instalador.</returns>
        public static string GuardarInstalador(string temporaria, Publicacao publicacao, byte[] conteudo)
        {
            if (!Instalacao.Confere(publicacao, conteudo))
            {
                throw new InvalidDataException("O instalador baixado não confere com o publicado. Tente de novo.");
            }
            string pasta = Path.Combine(temporaria, "YinClient-Prism-" + Guid.NewGuid().ToString("N"));
            Directory.CreateDirectory(pasta);
            string arquivo = Path.Combine(pasta, publicacao.Arquivo);
            File.WriteAllBytes(arquivo, conteudo);
            return arquivo;
        }

        /// <summary>A pasta de dados: a do próprio programa na versão portátil, senão a do usuário.</summary>
        public static string Dados(string prism, string padrao)
        {
            if (prism != null)
            {
                string pasta = Path.GetDirectoryName(prism);
                if (File.Exists(Path.Combine(pasta, "portable.txt")))
                {
                    return pasta;
                }
            }
            return padrao;
        }

        /// <returns>Os argumentos que fazem o Prism abrir direto a instância.</returns>
        public static string Argumentos(Instancia instancia)
        {
            return "--launch \"" + instancia.Id + "\"";
        }

        /// <returns>O nome dado às instâncias criadas pelo launcher.</returns>
        public static string NomePadrao(Edicao edicao)
        {
            return edicao.Fabric ? NomeDaInstancia + " " + edicao.Jogo : NomeDaInstancia;
        }

        /// <summary>
        /// Cria uma instância da versão. O Prism baixa o jogo e o Java na primeira vez que ela abrir.
        /// </summary>
        public static Instancia CriarInstancia(string dados, Edicao edicao, int memoria, byte[] icone)
        {
            string raiz = Prism.PastaDeInstancias(dados);
            string nome = NomePadrao(edicao);
            string pasta = Path.Combine(raiz, nome);
            for (int numero = 2; Directory.Exists(pasta) || File.Exists(pasta); numero++)
            {
                pasta = Path.Combine(raiz, nome + " (" + numero.ToString(CultureInfo.InvariantCulture) + ")");
            }
            Directory.CreateDirectory(Path.Combine(Path.Combine(pasta, "minecraft"), "mods"));
            string chave = "default";
            if (icone != null)
            {
                string icones = Path.Combine(dados, "icons");
                Directory.CreateDirectory(icones);
                File.WriteAllBytes(Path.Combine(icones, Icone + ".png"), icone);
                chave = Icone;
            }
            // Nas versões com Fabric, o Prism acrescenta sozinho as bibliotecas de que cada uma depende.
            string partes = edicao.Fabric
                ? Parte("net.minecraft", edicao.Jogo, ", \"important\": true") + ",\n"
                    + Parte("net.fabricmc.intermediary", edicao.Jogo, ", \"dependencyOnly\": true") + ",\n"
                    + Parte("net.fabricmc.fabric-loader", Edicao.FabricLoader, "")
                : Parte("org.lwjgl", "2.9.4-nightly-20150209", ", \"dependencyOnly\": true") + ",\n"
                    + Parte("net.minecraft", edicao.Jogo, ", \"important\": true") + ",\n"
                    + Parte("net.minecraftforge", Forge, "");
            File.WriteAllText(Path.Combine(pasta, "mmc-pack.json"),
                "{\n  \"components\": [\n" + partes + "\n  ],\n  \"formatVersion\": 1\n}\n",
                new UTF8Encoding(false));
            File.WriteAllText(Path.Combine(pasta, "instance.cfg"),
                "[General]\nConfigVersion=1.3\nInstanceType=OneSix\nname=" + Path.GetFileName(pasta)
                + "\niconKey=" + chave + "\n", new UTF8Encoding(false));
            GravarMemoria(pasta, memoria);
            return Prism.Ler(pasta, edicao.Jogo);
        }

        private static string Parte(string uid, string versao, string extra)
        {
            return "    { \"uid\": \"" + uid + "\", \"version\": \"" + versao + "\"" + extra + " }";
        }

        /// <returns>A memória máxima própria da instância em MB, ou 0 se ela usa a do Prism.</returns>
        public static int Memoria(string pasta)
        {
            string arquivo = Path.Combine(pasta, "instance.cfg");
            if (Prism.Valor(arquivo, "OverrideMemory") != "true")
            {
                return 0;
            }
            int valor;
            return int.TryParse(Prism.Valor(arquivo, "MaxMemAlloc"), out valor) ? valor : 0;
        }

        /// <summary>Muda só as chaves de memória; o resto do arquivo fica como estava.</summary>
        /// <param name="memoria">Em MB; 0 volta a usar a do Prism.</param>
        public static void GravarMemoria(string pasta, int memoria)
        {
            string arquivo = Path.Combine(pasta, "instance.cfg");
            List<string> linhas = new List<string>(File.ReadAllLines(arquivo, Encoding.UTF8));
            if (memoria <= 0)
            {
                Definir(linhas, "OverrideMemory", "false");
            }
            else
            {
                Definir(linhas, "OverrideMemory", "true");
                Definir(linhas, "MaxMemAlloc", memoria.ToString(CultureInfo.InvariantCulture));
                Definir(linhas, "MinMemAlloc", Math.Min(512, memoria).ToString(CultureInfo.InvariantCulture));
            }
            string provisorio = arquivo + ".novo";
            File.WriteAllText(provisorio, string.Join("\n", linhas.ToArray()) + "\n", new UTF8Encoding(false));
            File.Copy(provisorio, arquivo, true);
            File.Delete(provisorio);
        }

        private static void Definir(List<string> linhas, string chave, string valor)
        {
            int secao = linhas.IndexOf("[General]");
            if (secao < 0)
            {
                linhas.Insert(0, "[General]");
                secao = 0;
            }
            int fim = secao + 1;
            while (fim < linhas.Count && !linhas[fim].StartsWith("[", StringComparison.Ordinal))
            {
                if (linhas[fim].StartsWith(chave + "=", StringComparison.Ordinal))
                {
                    linhas[fim] = chave + "=" + valor;
                    return;
                }
                fim++;
            }
            linhas.Insert(secao + 1, chave + "=" + valor);
        }

        /// <summary>Compara número a número: 0.10.0 é mais nova que 0.9.1.</summary>
        public static bool MaisNova(string candidata, string atual)
        {
            string[] a = candidata.Split('.');
            string[] b = atual.Split('.');
            for (int i = 0; i < Math.Max(a.Length, b.Length); i++)
            {
                int x = 0;
                int y = 0;
                if (i < a.Length)
                {
                    int.TryParse(a[i], out x);
                }
                if (i < b.Length)
                {
                    int.TryParse(b[i], out y);
                }
                if (x != y)
                {
                    return x > y;
                }
            }
            return false;
        }

        /// <param name="publicacao">A versão publicada, ou null quando não deu para consultar.</param>
        /// <returns>Se é preciso baixar o client antes de jogar.</returns>
        public static bool PrecisaBaixar(Edicao edicao, Instancia instancia, Publicacao publicacao)
        {
            string instalada = edicao.VersaoInstalada(instancia.Mods);
            if (publicacao == null)
            {
                if (instalada == null)
                {
                    throw new InvalidOperationException(
                        "O client ainda não está nesta instância e não consegui baixar. Confira a internet.");
                }
                return false;
            }
            return instalada == null || MaisNova(publicacao.Versao, instalada);
        }

        public static List<Novidade> LerNovidades(string json)
        {
            List<Novidade> lista = new List<Novidade>();
            try
            {
                foreach (object item in (System.Collections.IEnumerable)new JavaScriptSerializer()
                    .DeserializeObject(json))
                {
                    Dictionary<string, object> versao = (Dictionary<string, object>)item;
                    object nome;
                    object corpo;
                    versao.TryGetValue("name", out nome);
                    versao.TryGetValue("body", out corpo);
                    lista.Add(new Novidade
                    {
                        Titulo = (nome as string) ?? (string)versao["tag_name"],
                        Texto = Simples((corpo as string) ?? "")
                    });
                }
            }
            catch (Exception erro)
            {
                throw new InvalidDataException("O GitHub respondeu de um jeito inesperado.", erro);
            }
            return lista;
        }

        /// <summary>Tira a marcação das notas, que aqui são mostradas como texto.</summary>
        public static string Simples(string notas)
        {
            string texto = notas.Replace("\r\n", "\n");
            texto = Regex.Replace(texto, @"\[([^\]]*)\]\([^)]*\)", "$1");
            texto = Regex.Replace(texto, @"(?m)^#{1,6}\s*", "");
            texto = Regex.Replace(texto, @"(?m)^(\s*)[-*]\s+", "$1• ");
            texto = texto.Replace("**", "").Replace("`", "");
            // Linhas quebradas à mão dentro de um item voltam a ser uma só.
            texto = Regex.Replace(texto, @"\n[ \t]+(?=[^\s•])", " ");
            return texto.Trim();
        }
    }
}
