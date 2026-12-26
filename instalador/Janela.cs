using System;
using System.ComponentModel;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Net;
using System.Reflection;
using System.Windows.Forms;

[assembly: AssemblyTitle("Instalador do Yin Client")]
[assembly: AssemblyProduct("Yin Client")]
[assembly: AssemblyVersion("1.0.0.0")]

namespace YinInstalador
{
    public sealed class Janela : Form
    {
        private static readonly Color Fundo = Color.FromArgb(11, 14, 21);
        private static readonly Color Superficie = Color.FromArgb(27, 33, 48);
        private static readonly Color Destaque = Color.FromArgb(108, 140, 255);
        private static readonly Color Texto = Color.FromArgb(236, 238, 244);
        private static readonly Color Apagado = Color.FromArgb(150, 156, 176);

        private readonly TextBox pasta = new TextBox();
        private readonly Label forge = new Label();
        private readonly Button baixarForge;
        private readonly RadioButton proprio = new RadioButton();
        private readonly RadioButton comum = new RadioButton();
        private readonly RadioButton prism = new RadioButton();
        private readonly ComboBox instancias = new ComboBox();
        private readonly Button procurar;
        private readonly Label versoes = new Label();
        private readonly Label aviso = new Label();
        private readonly Button instalar;
        private readonly BackgroundWorker busca = new BackgroundWorker();
        private readonly BackgroundWorker trabalho = new BackgroundWorker();
        private Publicacao publicacao;
        private string falhaDaBusca;

        public Janela()
        {
            Text = "Instalador do Yin Client";
            BackColor = Fundo;
            ForeColor = Texto;
            Font = new Font("Segoe UI", 9.5F);
            AutoScaleDimensions = new SizeF(96F, 96F);
            AutoScaleMode = AutoScaleMode.Dpi;
            ClientSize = new Size(520, 446);
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            try
            {
                Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
            }
            catch (ArgumentException)
            {
                // Sem ícone, a janela usa o do Windows.
            }

            Rotulo("YIN CLIENT", 24, 18, new Font("Segoe UI", 18F, FontStyle.Bold), Destaque);
            Rotulo("Minecraft 1.8.9 com Forge", 26, 54, Font, Apagado);
            PictureBox simbolo = new PictureBox();
            simbolo.SetBounds(448, 22, 48, 48);
            simbolo.Image = Icones.Simbolo(48, Destaque);
            Controls.Add(simbolo);

            Rotulo("Pasta do Minecraft", 24, 90, Font, Texto);
            pasta.SetBounds(26, 114, 370, 24);
            pasta.BackColor = Superficie;
            pasta.ForeColor = Texto;
            pasta.BorderStyle = BorderStyle.FixedSingle;
            pasta.Text = Instalacao.PastaPadrao();
            pasta.TextChanged += delegate { Conferir(); };
            Controls.Add(pasta);
            procurar = Botao("Procurar", 402, 111, 94, Superficie, delegate { Procurar(); });
            ComIcone(procurar, Icones.Pasta(Texto));

            forge.SetBounds(24, 148, 340, 40);
            Controls.Add(forge);
            baixarForge = Botao("Baixar o Forge", 376, 148, 120, Superficie,
                delegate { Abrir(Instalacao.SiteDoForge); });
            ComIcone(baixarForge, Icones.Baixar(Texto));

            Opcao(proprio, "Perfil próprio no Minecraft Launcher (recomendado: não mistura mods)", 196, Icones.Perfil(Destaque));
            Opcao(comum, "Pasta de mods comum (outros launchers)", 222, Icones.Pasta(Destaque));
            Opcao(prism, "Instância do PrismLauncher com Forge 1.8.9", 248, Icones.Cubo(Destaque));
            instancias.SetBounds(46, 274, 450, 26);
            instancias.DropDownStyle = ComboBoxStyle.DropDownList;
            instancias.FlatStyle = FlatStyle.Flat;
            instancias.BackColor = Superficie;
            instancias.ForeColor = Texto;
            instancias.Items.AddRange(Prism.Instancias(Prism.PastaPadrao()).ToArray());
            if (instancias.Items.Count > 0)
            {
                instancias.SelectedIndex = 0;
            }
            else
            {
                // Sem instância, a opção desativada ficaria ilegível no fundo escuro.
                prism.Visible = false;
                instancias.Visible = false;
                prism.Enabled = false;
            }
            instancias.SelectedIndexChanged += delegate { Conferir(); };
            Controls.Add(instancias);

            versoes.SetBounds(24, 310, 472, 20);
            versoes.ForeColor = Apagado;
            Controls.Add(versoes);
            instalar = Botao("Instalar", 24, 336, 472, Destaque, delegate { Comecar(); });
            instalar.Height = 40;
            ComIcone(instalar, Icones.Baixar(Color.FromArgb(11, 14, 21)));
            instalar.Font = new Font("Segoe UI", 11F, FontStyle.Bold);
            instalar.ForeColor = Color.FromArgb(11, 14, 21);
            aviso.SetBounds(24, 386, 472, 48);
            aviso.ForeColor = Apagado;
            Controls.Add(aviso);

            busca.DoWork += delegate
            {
                try
                {
                    publicacao = Instalacao.ProcurarPublicacao();
                }
                catch (Exception erro)
                {
                    falhaDaBusca = Explicar(erro);
                }
            };
            busca.RunWorkerCompleted += delegate
            {
                if (falhaDaBusca != null)
                {
                    aviso.Text = falhaDaBusca;
                }
                Conferir();
            };
            trabalho.DoWork += Trabalhar;
            trabalho.RunWorkerCompleted += Terminar;

            bool temPerfis = Instalacao.TemPerfis(pasta.Text);
            // Quem só tem o Prism já cai na opção dele.
            if (instancias.Items.Count > 0 && Instalacao.AcharForge(pasta.Text) == null)
            {
                prism.Checked = true;
            }
            else
            {
                proprio.Checked = temPerfis;
                comum.Checked = !temPerfis;
            }
            Conferir();
            Shown += delegate { pasta.Select(pasta.Text.Length, 0); };
            busca.RunWorkerAsync();
        }

        private void Rotulo(string texto, int x, int y, Font fonte, Color cor)
        {
            Label rotulo = new Label();
            rotulo.AutoSize = true;
            rotulo.Location = new Point(x, y);
            rotulo.Font = fonte;
            rotulo.ForeColor = cor;
            rotulo.Text = texto;
            Controls.Add(rotulo);
        }

        private Button Botao(string texto, int x, int y, int largura, Color cor, EventHandler acao)
        {
            Button botao = new Button();
            botao.Text = texto;
            botao.SetBounds(x, y, largura, 30);
            botao.FlatStyle = FlatStyle.Flat;
            botao.FlatAppearance.BorderSize = 0;
            botao.BackColor = cor;
            botao.ForeColor = Texto;
            botao.Cursor = Cursors.Hand;
            botao.Click += acao;
            Controls.Add(botao);
            return botao;
        }

        private static void ComIcone(Button botao, Image icone)
        {
            botao.Image = icone;
            botao.TextImageRelation = TextImageRelation.ImageBeforeText;
        }

        private void Opcao(RadioButton opcao, string texto, int y, Image icone)
        {
            opcao.Text = texto;
            opcao.Image = icone;
            opcao.ImageAlign = ContentAlignment.MiddleLeft;
            opcao.TextImageRelation = TextImageRelation.ImageBeforeText;
            opcao.SetBounds(26, y, 470, 24);
            opcao.CheckedChanged += delegate { Conferir(); };
            Controls.Add(opcao);
        }

        /// <summary>Atualiza o que a janela mostra sobre a pasta escolhida.</summary>
        private void Conferir()
        {
            if (instalar == null)
            {
                return;
            }
            string versaoDoForge = null;
            string instalada = null;
            bool temPerfis = false;
            try
            {
                versaoDoForge = Instalacao.AcharForge(pasta.Text);
                temPerfis = Instalacao.TemPerfis(pasta.Text);
                string mods = prism.Checked
                    ? Escolhida().Mods
                    : Instalacao.PastaDeMods(pasta.Text, proprio.Checked);
                instalada = Instalacao.VersaoInstalada(mods);
            }
            catch (Exception erro)
            {
                // Um caminho pela metade, enquanto a pessoa digita.
                Debug.WriteLine(erro.Message);
            }
            // O Prism cuida do próprio Forge e não usa a pasta do Minecraft.
            bool pronto = prism.Checked || versaoDoForge != null;
            pasta.Enabled = !prism.Checked;
            procurar.Enabled = !prism.Checked;
            instancias.Enabled = prism.Checked;
            forge.Text = prism.Checked
                ? "A instância escolhida já tem o Forge 1.8.9."
                : versaoDoForge != null
                    ? "Forge 1.8.9 encontrado."
                    : "Forge 1.8.9 não encontrado. Baixe o instalador, use \"Install client\" e volte aqui.";
            forge.ForeColor = pronto ? Color.FromArgb(126, 214, 150) : Color.FromArgb(242, 179, 92);
            baixarForge.Visible = !pronto;
            proprio.Enabled = temPerfis;
            if (!temPerfis && proprio.Checked)
            {
                comum.Checked = true;
            }
            versoes.Text = "Instalada: " + (instalada ?? "nenhuma") + "    Disponível: "
                + (publicacao != null ? publicacao.Versao : falhaDaBusca != null ? "?" : "procurando...");
            instalar.Text = instalada == null ? "Instalar"
                : publicacao != null && instalada == publicacao.Versao ? "Reinstalar" : "Atualizar";
            instalar.Enabled = pronto && publicacao != null && !trabalho.IsBusy;
        }

        private Instancia Escolhida()
        {
            return (Instancia)instancias.SelectedItem;
        }

        private void Procurar()
        {
            using (FolderBrowserDialog escolha = new FolderBrowserDialog())
            {
                escolha.Description = "Escolha a pasta .minecraft";
                escolha.SelectedPath = pasta.Text;
                if (escolha.ShowDialog(this) == DialogResult.OK)
                {
                    pasta.Text = escolha.SelectedPath;
                }
            }
        }

        private void Comecar()
        {
            if (proprio.Checked && LauncherAberto()
                && MessageBox.Show(this, "O Minecraft Launcher parece aberto e pode apagar o perfil novo. "
                    + "Feche-o e clique em OK.", Text, MessageBoxButtons.OKCancel) != DialogResult.OK)
            {
                return;
            }
            aviso.ForeColor = Apagado;
            aviso.Text = "Baixando e instalando...";
            trabalho.RunWorkerAsync(new object[]
                { pasta.Text, proprio.Checked, publicacao, prism.Checked ? Escolhida() : null });
            instalar.Enabled = false;
        }

        private static bool LauncherAberto()
        {
            return Process.GetProcessesByName("MinecraftLauncher").Length > 0;
        }

        private void Trabalhar(object origem, DoWorkEventArgs evento)
        {
            object[] pedido = (object[])evento.Argument;
            Publicacao alvo = (Publicacao)pedido[2];
            byte[] conteudo = Instalacao.Baixar(alvo.Endereco, 30 * 1024 * 1024);
            Instancia instancia = (Instancia)pedido[3];
            evento.Result = instancia != null
                ? Instalacao.InstalarNaInstancia(instancia, alvo, conteudo)
                : Instalacao.Instalar((string)pedido[0], (bool)pedido[1], alvo, conteudo);
        }

        private void Terminar(object origem, RunWorkerCompletedEventArgs evento)
        {
            Conferir();
            if (evento.Error != null)
            {
                aviso.ForeColor = Color.FromArgb(240, 116, 110);
                aviso.Text = Explicar(evento.Error);
            }
            else
            {
                aviso.ForeColor = Color.FromArgb(126, 214, 150);
                aviso.Text = (string)evento.Result + " As próximas versões entram sozinhas.";
            }
        }

        private static string Explicar(Exception erro)
        {
            if (erro is WebException)
            {
                return "Não consegui falar com o GitHub. Confira a internet e abra o instalador de novo.";
            }
            if (erro is InvalidDataException || erro is InvalidOperationException || erro is IOException)
            {
                return erro.Message;
            }
            return "Algo deu errado: " + erro.Message;
        }

        private static void Abrir(string endereco)
        {
            try
            {
                Process.Start(endereco);
            }
            catch (Win32Exception)
            {
                MessageBox.Show("Abra no navegador: " + endereco);
            }
        }

        [STAThread]
        public static int Main(string[] argumentos)
        {
            // Sem janela: --instalar <pasta do Minecraft> [--comum]
            if (argumentos.Length >= 2 && argumentos[0] == "--instalar")
            {
                try
                {
                    Publicacao alvo = Instalacao.ProcurarPublicacao();
                    bool perfil = argumentos.Length < 3 || argumentos[2] != "--comum";
                    byte[] conteudo = Instalacao.Baixar(alvo.Endereco, 30 * 1024 * 1024);
                    Console.WriteLine(Instalacao.Instalar(argumentos[1], perfil, alvo, conteudo));
                    return 0;
                }
                catch (Exception erro)
                {
                    Console.WriteLine(Explicar(erro));
                    return 1;
                }
            }
            // Sem janela: --instalar-prism <pasta da instância>
            if (argumentos.Length >= 2 && argumentos[0] == "--instalar-prism")
            {
                try
                {
                    Instancia instancia = Prism.Ler(argumentos[1]);
                    if (instancia == null)
                    {
                        Console.WriteLine("Essa pasta não é uma instância com Forge 1.8.9.");
                        return 1;
                    }
                    Publicacao alvo = Instalacao.ProcurarPublicacao();
                    byte[] conteudo = Instalacao.Baixar(alvo.Endereco, 30 * 1024 * 1024);
                    Console.WriteLine(Instalacao.InstalarNaInstancia(instancia, alvo, conteudo));
                    return 0;
                }
                catch (Exception erro)
                {
                    Console.WriteLine(Explicar(erro));
                    return 1;
                }
            }
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new Janela());
            return 0;
        }
    }
}
