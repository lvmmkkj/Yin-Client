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
        private static readonly Color Fundo = Color.FromArgb(18, 20, 28);
        private static readonly Color Superficie = Color.FromArgb(34, 38, 51);
        private static readonly Color Destaque = Color.FromArgb(108, 140, 255);
        private static readonly Color Texto = Color.FromArgb(236, 238, 244);
        private static readonly Color Apagado = Color.FromArgb(150, 156, 176);

        private readonly TextBox pasta = new TextBox();
        private readonly Label forge = new Label();
        private readonly Button baixarForge;
        private readonly RadioButton proprio = new RadioButton();
        private readonly RadioButton comum = new RadioButton();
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
            ClientSize = new Size(520, 392);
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

            Rotulo("Pasta do Minecraft", 24, 90, Font, Texto);
            pasta.SetBounds(26, 114, 370, 24);
            pasta.BackColor = Superficie;
            pasta.ForeColor = Texto;
            pasta.BorderStyle = BorderStyle.FixedSingle;
            pasta.Text = Instalacao.PastaPadrao();
            pasta.TextChanged += delegate { Conferir(); };
            Controls.Add(pasta);
            Botao("Procurar...", 406, 111, 90, Superficie, delegate { Procurar(); });

            forge.SetBounds(24, 148, 340, 40);
            Controls.Add(forge);
            baixarForge = Botao("Baixar o Forge", 376, 148, 120, Superficie,
                delegate { Abrir(Instalacao.SiteDoForge); });

            Opcao(proprio, "Perfil próprio no Minecraft Launcher (recomendado: não mistura mods)", 196);
            Opcao(comum, "Pasta de mods comum (outros launchers)", 222);

            versoes.SetBounds(24, 256, 472, 20);
            versoes.ForeColor = Apagado;
            Controls.Add(versoes);
            instalar = Botao("Instalar", 24, 282, 472, Destaque, delegate { Comecar(); });
            instalar.Height = 40;
            instalar.Font = new Font("Segoe UI", 11F, FontStyle.Bold);
            instalar.ForeColor = Color.FromArgb(12, 14, 22);
            aviso.SetBounds(24, 332, 472, 48);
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
            proprio.Checked = temPerfis;
            comum.Checked = !temPerfis;
            Conferir();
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

        private void Opcao(RadioButton opcao, string texto, int y)
        {
            opcao.Text = texto;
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
                instalada = Instalacao.VersaoInstalada(Instalacao.PastaDeMods(pasta.Text, proprio.Checked));
            }
            catch (Exception erro)
            {
                // Um caminho pela metade, enquanto a pessoa digita.
                Debug.WriteLine(erro.Message);
            }
            forge.Text = versaoDoForge != null
                ? "Forge 1.8.9 encontrado."
                : "Forge 1.8.9 não encontrado. Baixe o instalador, use \"Install client\" e volte aqui.";
            forge.ForeColor = versaoDoForge != null ? Color.FromArgb(126, 214, 150) : Color.FromArgb(242, 179, 92);
            baixarForge.Visible = versaoDoForge == null;
            proprio.Enabled = temPerfis;
            if (!temPerfis && proprio.Checked)
            {
                comum.Checked = true;
            }
            versoes.Text = "Instalada: " + (instalada ?? "nenhuma") + "    Disponível: "
                + (publicacao != null ? publicacao.Versao : falhaDaBusca != null ? "?" : "procurando...");
            instalar.Text = instalada == null ? "Instalar"
                : publicacao != null && instalada == publicacao.Versao ? "Reinstalar" : "Atualizar";
            instalar.Enabled = versaoDoForge != null && publicacao != null && !trabalho.IsBusy;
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
            trabalho.RunWorkerAsync(new object[] { pasta.Text, proprio.Checked, publicacao });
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
            evento.Result = Instalacao.Instalar((string)pedido[0], (bool)pedido[1], alvo, conteudo);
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
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new Janela());
            return 0;
        }
    }
}
