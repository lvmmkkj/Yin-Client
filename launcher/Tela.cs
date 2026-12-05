using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Net;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;
using System.Windows.Forms;
using YinInstalador;

[assembly: AssemblyTitle("Yin Client Launcher")]
[assembly: AssemblyProduct("Yin Client")]
[assembly: AssemblyVersion("1.0.0.0")]

namespace YinLauncher
{
    /// <summary>O que a janela precisa do mundo de fora, trocável para ser testada sem rede.</summary>
    public sealed class Ambiente
    {
        public string ArquivoDeAjustes = Ajustes.ArquivoPadrao();
        public string DadosDoPrism = Prism.PastaPadrao();
        public Func<string, int, byte[]> Baixar = Instalacao.Baixar;
        public Action<ProcessStartInfo> Abrir = delegate(ProcessStartInfo pedido) { Process.Start(pedido); };
        public Func<string, string> AcharPrism = Nucleo.AcharPrism;
        public string PastaTemporaria = Path.GetTempPath();
        public Func<string, bool> Confirmar = delegate(string pergunta)
        {
            return MessageBox.Show(pergunta, "Yin Client", MessageBoxButtons.OKCancel, MessageBoxIcon.Question)
                == DialogResult.OK;
        };
    }

    public sealed partial class Tela : Form
    {
        private const string SemNovidades = "Não consegui buscar as novidades agora.";
        private static readonly int[] Memorias = { 0, 1024, 2048, 3072, 4096, 6144, 8192 };

        private readonly Ambiente ambiente;
        private readonly Ajustes ajustes;
        private readonly BackgroundWorker busca = new BackgroundWorker();
        private readonly BackgroundWorker trabalho = new BackgroundWorker();
        private readonly BackgroundWorker obtencao = new BackgroundWorker();
        private readonly Timer despedida = new Timer();
        private readonly List<int> memorias = new List<int>();

        private List<Instancia> instancias = new List<Instancia>();
        private Instancia escolhida;
        private string prism;
        private string dados;
        private Publicacao publicacao;
        private List<Novidade> notas;
        private bool procurando = true;
        private bool instaladorAberto;
        private string falhaDoPrism;
        private int pagina;
        private int memoriaAtual;
        private string instanciaNome = "";
        private string versaoTexto = "";
        private string botaoTexto = "JOGAR";
        private bool botaoAtivo;
        private string avisoTexto = "";
        private Color avisoCor = Desenho.Apagado;

        [DllImport("user32.dll")]
        private static extern bool ReleaseCapture();

        [DllImport("user32.dll")]
        private static extern IntPtr SendMessage(IntPtr janela, int mensagem, IntPtr a, IntPtr b);

        [DllImport("user32.dll")]
        private static extern bool SetProcessDPIAware();

        [DllImport("dwmapi.dll")]
        private static extern int DwmSetWindowAttribute(IntPtr janela, int atributo, ref int valor, int tamanho);

        public Tela(Ambiente ambiente)
        {
            this.ambiente = ambiente;
            ajustes = Ajustes.Ler(ambiente.ArquivoDeAjustes);

            Text = "Yin Client";
            BackColor = Desenho.Noite;
            AutoScaleMode = AutoScaleMode.None;
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterScreen;
            KeyPreview = true;
            try
            {
                Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
            }
            catch (ArgumentException)
            {
                // Sem ícone, a janela usa o do Windows.
            }
            PrepararPintura();

            busca.DoWork += Buscar;
            busca.RunWorkerCompleted += Encontrar;
            trabalho.DoWork += Preparar;
            trabalho.RunWorkerCompleted += Lancar;
            obtencao.DoWork += ObterPrism;
            obtencao.RunWorkerCompleted += InstalarPrism;
            despedida.Interval = 2500;
            despedida.Tick += delegate
            {
                despedida.Stop();
                if (ajustes.FecharAoJogar)
                {
                    Close();
                }
                else
                {
                    Conferir();
                }
            };
            // Quem acabou de instalar o Prism ou mexeu nas instâncias volta e já vê a mudança.
            Activated += delegate
            {
                if (!trabalho.IsBusy && !obtencao.IsBusy && !despedida.Enabled)
                {
                    Recarregar();
                }
            };
            FormClosed += delegate
            {
                animacao.Stop();
                despedida.Stop();
            };

            Recarregar();
            busca.RunWorkerAsync();
        }

        /// <summary>Uma janela sem moldura que ainda minimiza pela barra de tarefas e tem sombra.</summary>
        protected override CreateParams CreateParams
        {
            get
            {
                CreateParams parametros = base.CreateParams;
                parametros.Style |= 0x20000;
                parametros.ClassStyle |= 0x20000;
                return parametros;
            }
        }

        protected override void OnHandleCreated(EventArgs evento)
        {
            base.OnHandleCreated(evento);
            try
            {
                // Cantos arredondados do Windows 11; nas versões antigas nada muda.
                int arredondado = 2;
                DwmSetWindowAttribute(Handle, 33, ref arredondado, sizeof(int));
            }
            catch (DllNotFoundException)
            {
            }
        }

        private void Mostrar(int indice)
        {
            pagina = indice;
            rolagem = 0;
            sobre = null;
            Invalidate();
        }

        // ---- Estado ----

        private Instancia Escolhida()
        {
            return escolhida;
        }

        /// <summary>Procura de novo o Prism e as instâncias.</summary>
        private void Recarregar()
        {
            prism = ambiente.AcharPrism(ajustes.Prism);
            dados = Nucleo.Dados(prism, ambiente.DadosDoPrism);
            instancias = Prism.Instancias(dados);
            escolhida = Preferida(instancias);
            PreencherMemoria();
            Conferir();
        }

        /// <summary>A guardada; senão a que já tem o client; senão a chamada Yin Client. Nunca outra qualquer.</summary>
        private Instancia Preferida(List<Instancia> achadas)
        {
            Instancia escolha = achadas.Find(delegate(Instancia i) { return i.Id == ajustes.Instancia; });
            if (escolha == null)
            {
                escolha = achadas.Find(delegate(Instancia i) { return Instalacao.VersaoInstalada(i.Mods) != null; });
            }
            if (escolha == null)
            {
                escolha = achadas.Find(delegate(Instancia i) { return i.Nome == "Yin Client"; });
            }
            return escolha;
        }

        private void Conferir()
        {
            Instancia instancia = Escolhida();
            string instalada = instancia == null ? null : Instalacao.VersaoInstalada(instancia.Mods);
            instanciaNome = instancia == null ? "Sem instância" : instancia.Nome;
            bool baixar = publicacao != null
                && (instalada == null || Nucleo.MaisNova(publicacao.Versao, instalada));
            versaoTexto = instalada == null ? "Client não instalado"
                : baixar ? "Versão " + instalada + " → " + publicacao.Versao : "Versão " + instalada;
            Invalidate();
            if (trabalho.IsBusy || obtencao.IsBusy || despedida.Enabled)
            {
                botaoAtivo = false;
                return;
            }
            botaoAtivo = true;
            if (prism == null)
            {
                if (falhaDoPrism != null)
                {
                    botaoTexto = "ABRIR O SITE DO PRISM";
                    Dizer(falhaDoPrism + " Você pode baixar pelo site.", Desenho.Ruim);
                }
                else
                {
                    botaoTexto = "INSTALAR O PRISMLAUNCHER";
                    Dizer(instaladorAberto ? "Termine a instalação na janela do Prism e volte aqui."
                        : "O Yin joga pelo PrismLauncher. Se já tiver, aponte o caminho em Configurações.",
                        Desenho.Atencao);
                }
            }
            else if (instancia == null)
            {
                botaoTexto = "CRIAR INSTÂNCIA";
                Dizer("Vou criar uma instância 1.8.9 com Forge no Prism. Ou escolha uma sua em Configurações.",
                    Desenho.Apagado);
            }
            else if (procurando)
            {
                botaoTexto = "PROCURANDO ATUALIZAÇÕES...";
                botaoAtivo = false;
                Dizer("", Desenho.Apagado);
            }
            else
            {
                botaoTexto = !baixar ? "JOGAR" : instalada == null ? "INSTALAR E JOGAR" : "ATUALIZAR E JOGAR";
                botaoAtivo = publicacao != null || instalada != null;
                if (!File.Exists(Path.Combine(dados, "prismlauncher.cfg")))
                {
                    Dizer("Abra o Prism uma vez e entre com a sua conta antes de jogar.", Desenho.Atencao);
                }
                else if (publicacao == null)
                {
                    Dizer(instalada == null ? "Sem conexão com o GitHub, e o client ainda não está instalado."
                        : "Sem conexão com o GitHub: dá para jogar com a versão instalada.", Desenho.Atencao);
                }
                else
                {
                    Dizer(baixar ? "Há uma versão nova para baixar." : "Tudo em dia.",
                        baixar ? Desenho.Destaque : Desenho.Bom);
                }
            }
        }

        private void Dizer(string texto, Color cor)
        {
            avisoTexto = texto;
            avisoCor = cor;
            Invalidate();
        }

        private void Guardar()
        {
            try
            {
                ajustes.Gravar(ambiente.ArquivoDeAjustes);
            }
            catch (IOException)
            {
                // Sem gravar, a escolha vale só até fechar.
            }
            catch (UnauthorizedAccessException)
            {
            }
        }

        private void EscolherInstancia(Instancia nova)
        {
            escolhida = nova;
            ajustes.Instancia = nova.Id;
            Guardar();
            PreencherMemoria();
            Conferir();
        }

        private void AlternarFechar()
        {
            ajustes.FecharAoJogar = !ajustes.FecharAoJogar;
            Guardar();
            Invalidate();
        }

        [DllImport("kernel32.dll")]
        private static extern bool GetPhysicallyInstalledSystemMemory(out long quilobytes);

        private void PreencherMemoria()
        {
            long total;
            int limite = GetPhysicallyInstalledSystemMemory(out total) ? (int)(total / 1024) : 8192;
            memoriaAtual = 0;
            try
            {
                memoriaAtual = Escolhida() == null ? 0 : Nucleo.Memoria(Escolhida().Pasta);
            }
            catch (IOException)
            {
            }
            memorias.Clear();
            foreach (int valor in Memorias)
            {
                if (valor < limite)
                {
                    memorias.Add(valor);
                }
            }
            // Um valor escolhido à mão no Prism continua aparecendo.
            if (!memorias.Contains(memoriaAtual))
            {
                memorias.Add(memoriaAtual);
                memorias.Sort();
            }
        }

        private void EscolherMemoria(int valor)
        {
            if (Escolhida() == null || valor == memoriaAtual)
            {
                return;
            }
            try
            {
                Nucleo.GravarMemoria(Escolhida().Pasta, valor);
                memoriaAtual = valor;
                Invalidate();
                if (PrismAberto())
                {
                    MessageBox.Show(this, "Feche o PrismLauncher e abra de novo para a memória nova valer.", Text);
                }
            }
            catch (Exception erro)
            {
                MessageBox.Show(this, "Não consegui mudar a memória: " + erro.Message, Text);
            }
        }

        private static bool PrismAberto()
        {
            return Process.GetProcessesByName("prismlauncher").Length > 0;
        }

        // ---- Ações ----

        private void Principal()
        {
            if (prism == null)
            {
                PedirPrism();
            }
            else if (Escolhida() == null)
            {
                Criar();
            }
            else if (!trabalho.IsBusy)
            {
                botaoTexto = "PREPARANDO...";
                botaoAtivo = false;
                Dizer("Conferindo o client...", Desenho.Apagado);
                trabalho.RunWorkerAsync(new object[] { Escolhida(), publicacao });
            }
        }

        /// <summary>Baixa e abre o instalador oficial, depois que a pessoa concordar.</summary>
        private void PedirPrism()
        {
            if (falhaDoPrism != null)
            {
                falhaDoPrism = null;
                Abrir(new ProcessStartInfo(Nucleo.SiteDoPrism));
                return;
            }
            if (obtencao.IsBusy || !ambiente.Confirmar("Vou baixar o instalador oficial do PrismLauncher "
                + "(cerca de 25 MB, do GitHub do projeto) e abri-lo. A instalação é feita na janela dele.\n\n"
                + "O PrismLauncher é um programa de terceiros. Continuar?"))
            {
                return;
            }
            botaoTexto = "BAIXANDO O PRISM...";
            botaoAtivo = false;
            Dizer("Isso pode levar um minuto.", Desenho.Apagado);
            obtencao.RunWorkerAsync();
        }

        private void ObterPrism(object origem, DoWorkEventArgs evento)
        {
            bool arm = Environment.GetEnvironmentVariable("PROCESSOR_ARCHITECTURE") == "ARM64";
            Publicacao alvo = Nucleo.LerPrism(
                Encoding.UTF8.GetString(ambiente.Baixar(Nucleo.PrismRecente, 1024 * 1024)), arm);
            evento.Result = Nucleo.GuardarInstalador(ambiente.PastaTemporaria, alvo,
                ambiente.Baixar(alvo.Endereco, 80 * 1024 * 1024));
        }

        private void InstalarPrism(object origem, RunWorkerCompletedEventArgs evento)
        {
            if (evento.Error != null)
            {
                falhaDoPrism = evento.Error is WebException ? "O download do Prism falhou."
                    : evento.Error.Message;
            }
            else if (Abrir(new ProcessStartInfo((string)evento.Result)))
            {
                instaladorAberto = true;
            }
            else
            {
                falhaDoPrism = "O instalador do Prism não abriu.";
            }
            Recarregar();
        }

        private void Criar()
        {
            try
            {
                Instancia nova = Nucleo.CriarInstancia(dados, 2048, Desenho.Icone());
                ajustes.Instancia = nova.Id;
                Guardar();
                Recarregar();
                Mostrar(0);
                if (PrismAberto())
                {
                    Dizer("Instância criada. Se ela não aparecer no Prism, feche-o antes de jogar.", Desenho.Atencao);
                }
            }
            catch (Exception erro)
            {
                Dizer("Não consegui criar a instância: " + erro.Message, Desenho.Ruim);
            }
        }

        private void Buscar(object origem, DoWorkEventArgs evento)
        {
            Publicacao recente = null;
            List<Novidade> lista = null;
            try
            {
                recente = Instalacao.LerPublicacao(Encoding.UTF8.GetString(
                    ambiente.Baixar(Instalacao.Recente, 512 * 1024)));
                lista = Nucleo.LerNovidades(Encoding.UTF8.GetString(ambiente.Baixar(Nucleo.Versoes, 1024 * 1024)));
            }
            catch (WebException)
            {
            }
            catch (IOException)
            {
            }
            evento.Result = new object[] { recente, lista };
        }

        private void Encontrar(object origem, RunWorkerCompletedEventArgs evento)
        {
            procurando = false;
            if (evento.Error == null)
            {
                object[] achado = (object[])evento.Result;
                publicacao = (Publicacao)achado[0];
                notas = (List<Novidade>)achado[1];
            }
            Conferir();
        }

        private void Preparar(object origem, DoWorkEventArgs evento)
        {
            object[] pedido = (object[])evento.Argument;
            Instancia instancia = (Instancia)pedido[0];
            Publicacao alvo = (Publicacao)pedido[1];
            if (Nucleo.PrecisaBaixar(instancia, alvo))
            {
                byte[] conteudo = ambiente.Baixar(alvo.Endereco, 30 * 1024 * 1024);
                Instalacao.InstalarNaInstancia(instancia, alvo, conteudo);
            }
            evento.Result = instancia;
        }

        private void Lancar(object origem, RunWorkerCompletedEventArgs evento)
        {
            if (evento.Error != null)
            {
                Conferir();
                Dizer(evento.Error is WebException ? "O download falhou. Confira a internet e tente de novo."
                    : evento.Error.Message, Desenho.Ruim);
                return;
            }
            Instancia instancia = (Instancia)evento.Result;
            ajustes.Instancia = instancia.Id;
            Guardar();
            string argumentos = Nucleo.Argumentos(instancia);
            if (!Abrir(new ProcessStartInfo(prism, argumentos)))
            {
                return;
            }
            despedida.Start();
            Conferir();
            botaoTexto = "ABRINDO...";
            Dizer("O PrismLauncher vai abrir o jogo.", Desenho.Bom);
        }

        private bool Abrir(ProcessStartInfo pedido)
        {
            try
            {
                pedido.UseShellExecute = true;
                ambiente.Abrir(pedido);
                return true;
            }
            catch (Win32Exception erro)
            {
                Dizer("Não consegui abrir " + pedido.FileName + ": " + erro.Message, Desenho.Ruim);
                return false;
            }
        }

        private void AbrirPrism()
        {
            if (prism == null)
            {
                Mostrar(0);
                PedirPrism();
            }
            else
            {
                Abrir(new ProcessStartInfo(prism));
            }
        }

        private void AbrirPasta(string nome)
        {
            Instancia instancia = Escolhida();
            if (instancia == null)
            {
                MessageBox.Show(this, "Escolha ou crie uma instância primeiro.", Text);
                return;
            }
            string pasta = Path.Combine(Path.GetDirectoryName(instancia.Mods), nome);
            try
            {
                Directory.CreateDirectory(pasta);
                Abrir(new ProcessStartInfo(pasta));
            }
            catch (Exception erro)
            {
                MessageBox.Show(this, "Não consegui abrir a pasta: " + erro.Message, Text);
            }
        }

        private void Procurar()
        {
            using (OpenFileDialog escolha = new OpenFileDialog())
            {
                escolha.Title = "Onde está o PrismLauncher?";
                escolha.Filter = "PrismLauncher|prismlauncher.exe";
                if (escolha.ShowDialog(this) == DialogResult.OK)
                {
                    ajustes.Prism = escolha.FileName;
                    Guardar();
                    Recarregar();
                }
            }
        }

        [STAThread]
        public static void Main()
        {
            // Sem isto o Windows ampliaria a janela como uma imagem, borrada.
            SetProcessDPIAware();
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new Tela(new Ambiente()));
        }
    }
}
