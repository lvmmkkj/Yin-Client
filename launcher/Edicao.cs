using System;
using System.Collections.Generic;
using System.IO;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;
using YinInstalador;

namespace YinLauncher
{
    /// <summary>Uma versão do Minecraft que o launcher sabe montar.</summary>
    public sealed class Edicao
    {
        public const string Classica = "1.8.9";
        public const string FabricLoader = "0.20.1";
        private const string FabricMaven = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/";

        public string Jogo;
        /// <summary>A versão do Fabric API, ou null na 1.8.9, que usa Forge.</summary>
        public string FabricApi;
        public string FabricApiSha256;

        public static readonly Edicao[] Todas =
        {
            new Edicao { Jogo = Classica },
            new Edicao
            {
                Jogo = "1.20.1", FabricApi = "0.92.13+1.20.1",
                FabricApiSha256 = "a3800ddf4f17e659702a3dd3df7cf8422d7362be257bbe56770b530487f682ca"
            },
            new Edicao
            {
                Jogo = "1.20.4", FabricApi = "0.97.3+1.20.4",
                FabricApiSha256 = "5c11c93b21e0fbcd83dd11c6059479143f3d422bceac4153c3e55806ba9371f1"
            },
            new Edicao
            {
                Jogo = "1.21", FabricApi = "0.102.0+1.21",
                FabricApiSha256 = "7ec0e5a11e77957fe1ed0328487921a8211bb7eace14298cd74635bec61a3f26"
            },
            new Edicao
            {
                Jogo = "1.21.1", FabricApi = "0.116.19+1.21.1",
                FabricApiSha256 = "45eaea339da225d036151f1781566fd57359679f565e4677e040e448617db86d"
            },
            new Edicao
            {
                Jogo = "1.21.4", FabricApi = "0.119.4+1.21.4",
                FabricApiSha256 = "d183bacb845167f09264c2f90322b7ecffe8826debda6f60e597889264bef4af"
            },
            new Edicao
            {
                Jogo = "1.21.6", FabricApi = "0.128.1+1.21.6",
                FabricApiSha256 = "6611f591b1f5eabc7246404ae2b73eb9370acf12a5c1c95ae02e93543071cbe3"
            },
            new Edicao
            {
                Jogo = "1.21.7", FabricApi = "0.129.0+1.21.7",
                FabricApiSha256 = "db5f16fe1aa577f46d363bf8d7a97054249f0962d82d0ef18d19ca4d5e162768"
            },
            new Edicao
            {
                Jogo = "1.21.8", FabricApi = "0.136.1+1.21.8",
                FabricApiSha256 = "24c2c9c7fa1f969982ddf142a5f17b356b88a5eb1cb1ece9c287a588f3451233"
            },
            new Edicao
            {
                Jogo = "1.21.9", FabricApi = "0.133.14+1.21.9",
                FabricApiSha256 = "cb76e917c48e82e2d63255104629399622334ff3a34878dc53bc91ae8c608abd"
            },
            new Edicao
            {
                Jogo = "1.21.10", FabricApi = "0.138.4+1.21.10",
                FabricApiSha256 = "4dd5d07067d5cf3e874d2780806c3da223819d39b28d6296c1005a36f2d0a5e4"
            },
            new Edicao
            {
                Jogo = "1.21.11", FabricApi = "0.141.7+1.21.11",
                FabricApiSha256 = "63bcf20cf433fd6eade427be0303827b0b84c2bc48669a40037276c5e339c6be"
            },
            new Edicao
            {
                Jogo = "26.1", FabricApi = "0.155.4+26.1.2",
                FabricApiSha256 = "f040cd5cc5c0f8f904eb0129157006f7fc260c5b64a44965bcd2c72ae7b624a6"
            },
            new Edicao
            {
                Jogo = "26.4", FabricApi = "0.169.4+26.4",
                FabricApiSha256 = "789eaeb483dc47eb26946550e3df675c44051d92f7c5d1658a585e9c5fcc29a7"
            }
        };

        public bool Fabric
        {
            get { return FabricApi != null; }
        }

        public string Carregador
        {
            get { return Fabric ? "Fabric" : "Forge"; }
        }

        /// <returns>A edição pedida, ou a 1.8.9 quando o nome não é conhecido.</returns>
        public static Edicao De(string jogo)
        {
            foreach (Edicao edicao in Todas)
            {
                if (edicao.Jogo == jogo)
                {
                    return edicao;
                }
            }
            return Todas[0];
        }

        private Regex Jar()
        {
            return new Regex("^yinclient-fabric-" + Regex.Escape(Jogo) + @"-(\d{1,4}(\.\d{1,4}){1,3})\.jar$");
        }

        /// <returns>A versão do client que está na pasta de mods, ou null.</returns>
        public string VersaoInstalada(string mods)
        {
            if (!Fabric)
            {
                return Instalacao.VersaoInstalada(mods);
            }
            if (!Directory.Exists(mods))
            {
                return null;
            }
            foreach (string arquivo in Directory.GetFiles(mods, "yinclient-fabric-*.jar"))
            {
                Match nome = Jar().Match(Path.GetFileName(arquivo));
                if (nome.Success)
                {
                    return nome.Groups[1].Value;
                }
            }
            return null;
        }

        /// <param name="json">A resposta do GitHub sobre a publicação mais recente.</param>
        /// <returns>O arquivo desta edição, ou null se a publicação não o tem.</returns>
        public Publicacao Ler(string json)
        {
            if (!Fabric)
            {
                return Instalacao.LerPublicacao(json);
            }
            try
            {
                JavaScriptSerializer leitor = new JavaScriptSerializer();
                leitor.MaxJsonLength = 16 * 1024 * 1024;
                Dictionary<string, object> raiz = leitor.Deserialize<Dictionary<string, object>>(json);
                string etiqueta = (string)raiz["tag_name"];
                if (!Regex.IsMatch(etiqueta, @"^v\d{1,4}(\.\d{1,4}){1,3}$"))
                {
                    throw new InvalidDataException("A versão publicada tem um formato inesperado.");
                }
                foreach (object item in (System.Collections.IEnumerable)raiz["assets"])
                {
                    Dictionary<string, object> anexo = (Dictionary<string, object>)item;
                    string arquivo = (string)anexo["name"];
                    Match nome = Jar().Match(arquivo);
                    if (!nome.Success)
                    {
                        continue;
                    }
                    string endereco = (string)anexo["browser_download_url"];
                    string assinatura = (string)anexo["digest"];
                    if (endereco != Instalacao.Downloads + etiqueta + "/" + arquivo
                        || !Regex.IsMatch(assinatura, "^sha256:[0-9a-f]{64}$"))
                    {
                        throw new InvalidDataException("O arquivo publicado tem endereço ou assinatura inesperados.");
                    }
                    return new Publicacao
                    {
                        Versao = nome.Groups[1].Value,
                        Arquivo = arquivo,
                        Endereco = endereco,
                        Sha256 = assinatura.Substring(7)
                    };
                }
                return null;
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

        /// <returns>O Fabric API a baixar, ou null se a pasta de mods já tem algum.</returns>
        public Publicacao FaltaFabricApi(string mods)
        {
            // Um Fabric API colocado pela pessoa fica como está: dois juntos impedem o jogo de abrir.
            if (!Fabric || (Directory.Exists(mods) && Directory.GetFiles(mods, "fabric-api-*.jar").Length > 0))
            {
                return null;
            }
            string arquivo = "fabric-api-" + FabricApi + ".jar";
            return new Publicacao
            {
                Versao = FabricApi,
                Arquivo = arquivo,
                Endereco = FabricMaven + FabricApi.Replace("+", "%2B") + "/" + arquivo.Replace("+", "%2B"),
                Sha256 = FabricApiSha256
            };
        }

        /// <summary>Grava um jar conferido na pasta de mods; o do client substitui as versões antigas.</summary>
        public void Colocar(string mods, Publicacao publicacao, byte[] conteudo)
        {
            if (!Instalacao.Confere(publicacao, conteudo))
            {
                throw new InvalidDataException("O arquivo baixado não confere com o publicado. Tente de novo.");
            }
            Directory.CreateDirectory(mods);
            string destino = Path.Combine(mods, publicacao.Arquivo);
            string provisorio = destino + ".novo";
            File.WriteAllBytes(provisorio, conteudo);
            try
            {
                if (Jar().IsMatch(publicacao.Arquivo))
                {
                    foreach (string antigo in Directory.GetFiles(mods, "yinclient-fabric-*.jar"))
                    {
                        if (Jar().IsMatch(Path.GetFileName(antigo)))
                        {
                            File.Delete(antigo);
                        }
                    }
                }
                File.Delete(destino);
                File.Move(provisorio, destino);
            }
            catch (Exception erro)
            {
                if (!(erro is IOException) && !(erro is UnauthorizedAccessException))
                {
                    throw;
                }
                File.Delete(provisorio);
                throw new IOException("Feche o Minecraft e tente de novo: a versão antiga está em uso.", erro);
            }
        }
    }
}
