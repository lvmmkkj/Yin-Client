using System;
using System.Collections.Generic;
using System.IO;
using System.Web.Script.Serialization;

namespace YinInstalador
{
    /// <summary>Uma instância do PrismLauncher que roda o Yin Client.</summary>
    public sealed class Instancia
    {
        public string Nome;
        /// <summary>O nome da pasta, que é como o Prism identifica a instância.</summary>
        public string Id;
        public string Pasta;
        public string Mods;

        public override string ToString()
        {
            return Nome;
        }
    }

    /// <summary>
    /// Encontra as instâncias do PrismLauncher de uma versão do jogo: Forge na 1.8.9, Fabric nas demais.
    /// Só lê a configuração dele.
    /// </summary>
    public static class Prism
    {
        public static string PastaPadrao()
        {
            return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "PrismLauncher");
        }

        /// <returns>As instâncias compatíveis, em ordem de nome. Vazia se não houver Prism.</returns>
        public static List<Instancia> Instancias(string dados)
        {
            return Instancias(dados, "1.8.9");
        }

        public static List<Instancia> Instancias(string dados, string versaoDoJogo)
        {
            List<Instancia> achadas = new List<Instancia>();
            try
            {
                string raiz = PastaDeInstancias(dados);
                if (Directory.Exists(raiz))
                {
                    foreach (string pasta in Directory.GetDirectories(raiz))
                    {
                        Instancia instancia = Ler(pasta, versaoDoJogo);
                        if (instancia != null)
                        {
                            achadas.Add(instancia);
                        }
                    }
                }
            }
            catch (IOException)
            {
                // Sem acesso à pasta, o instalador segue sem o Prism.
            }
            catch (UnauthorizedAccessException)
            {
            }
            catch (ArgumentException)
            {
                // Um caminho inválido na configuração.
            }
            achadas.Sort(delegate(Instancia a, Instancia b)
            {
                return string.Compare(a.Nome, b.Nome, StringComparison.CurrentCultureIgnoreCase);
            });
            return achadas;
        }

        /// <summary>A pasta de instâncias, que o usuário pode ter mudado nas opções do launcher.</summary>
        public static string PastaDeInstancias(string dados)
        {
            string escolhida = Valor(Path.Combine(dados, "prismlauncher.cfg"), "InstanceDir");
            if (string.IsNullOrEmpty(escolhida))
            {
                escolhida = "instances";
            }
            return Path.Combine(dados, escolhida.Replace('/', Path.DirectorySeparatorChar));
        }

        /// <returns>A instância, ou null se a pasta não for uma de Forge 1.8.9.</returns>
        public static Instancia Ler(string pasta)
        {
            return Ler(pasta, "1.8.9");
        }

        /// <returns>A instância, ou null se a pasta não for da versão pedida.</returns>
        public static Instancia Ler(string pasta, string versaoDoJogo)
        {
            string pacote = Path.Combine(pasta, "mmc-pack.json");
            if (!File.Exists(pacote) || !Serve(File.ReadAllText(pacote), versaoDoJogo))
            {
                return null;
            }
            string jogo = Path.Combine(pasta, "minecraft");
            string comPonto = Path.Combine(pasta, ".minecraft");
            if (!Directory.Exists(jogo) && Directory.Exists(comPonto))
            {
                jogo = comPonto;
            }
            string nome = Valor(Path.Combine(pasta, "instance.cfg"), "name");
            return new Instancia
            {
                Nome = string.IsNullOrEmpty(nome) ? Path.GetFileName(pasta) : nome,
                Mods = Path.Combine(jogo, "mods"),
                Id = Path.GetFileName(pasta.TrimEnd(Path.DirectorySeparatorChar)),
                Pasta = pasta
            };
        }

        private static bool Serve(string json, string versaoDoJogo)
        {
            try
            {
                Dictionary<string, object> raiz = new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(json);
                bool minecraft = false;
                bool carregador = false;
                string esperado = versaoDoJogo == "1.8.9" ? "net.minecraftforge" : "net.fabricmc.fabric-loader";
                foreach (object item in (System.Collections.IEnumerable)raiz["components"])
                {
                    Dictionary<string, object> parte = (Dictionary<string, object>)item;
                    object id;
                    object versao;
                    if (!parte.TryGetValue("uid", out id))
                    {
                        continue;
                    }
                    parte.TryGetValue("version", out versao);
                    minecraft |= "net.minecraft".Equals(id) && versaoDoJogo.Equals(versao);
                    carregador |= esperado.Equals(id);
                }
                return minecraft && carregador;
            }
            catch (Exception)
            {
                // Um arquivo quebrado só tira essa instância da lista.
                return false;
            }
        }

        /// <returns>O valor de uma chave num arquivo "chave=valor", ou null.</returns>
        internal static string Valor(string arquivo, string chave)
        {
            if (!File.Exists(arquivo))
            {
                return null;
            }
            foreach (string linha in File.ReadAllLines(arquivo))
            {
                if (linha.StartsWith(chave + "=", StringComparison.Ordinal))
                {
                    string valor = linha.Substring(chave.Length + 1).Trim();
                    if (valor.Length > 1 && valor[0] == '"' && valor[valor.Length - 1] == '"')
                    {
                        valor = valor.Substring(1, valor.Length - 2);
                    }
                    return valor.Replace(@"\\", @"\");
                }
            }
            return null;
        }
    }
}
