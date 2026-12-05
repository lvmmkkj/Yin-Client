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
    }

    public sealed class Tela : Form
    {
        private static readonly Color Fundo = Color.FromArgb(18, 20, 28);
        private static readonly Color Lateral = Color.FromArgb(13, 15, 21);
        private static readonly Color Superficie = Color.FromArgb(27, 30, 41);
        private static readonly Color Elevada = Color.FromArgb(40, 45, 60);
        private static readonly Color Destaque = Color.FromArgb(108, 140, 255);
        private static readonly Color Texto = Color.FromArgb(236, 238, 244);
        private static readonly Color Apagado = Color.FromArgb(150, 156, 176);
        private static readonly Color Bom = Color.FromArgb(126, 214, 150);
        private static readonly Color Atencao = Color.FromArgb(242, 179, 92);
        private static readonly Color Ruim = Color.FromArgb(240, 116, 110);
        private static readonly int[] Memorias = { 0, 1024, 2048, 3072, 4096, 6144, 8192 };

        private readonly Ambiente ambiente;
        private readonly Ajustes ajustes;
        private readonly List<Panel> paginas = new List<Panel>();
        private readonly List<Button> abas = new List<Button>();
        private readonly Panel marca = new Panel();
        private readonly Label nomeDaInstancia = new Label();
        private readonly Label versoes = new Label();
        private readonly Label aviso = new Label();
        private readonly Label destaqueTitulo = new Label();
        private readonly Label destaqueTexto = new Label();
        private readonly Button jogar;
        private readonly TextBox novidades = new TextBox();
        private readonly ComboBox instancias = new ComboBox();
        private readonly ComboBox memoria = new ComboBox();
        private readonly TextBox caminhoDoPrism = new TextBox();
        private readonly CheckBox fechar = new CheckBox();
        private readonly Button criarOutra;
        private readonly BackgroundWorker busca = new BackgroundWorker();
        private readonly BackgroundWorker trabalho = new BackgroundWorker();
        private readonly Timer despedida = new Timer();
        private readonly List<int> memoriasOferecidas = new List<int>();

        private string prism;
        private string dados;
        private Publicacao publicacao;
        private List<Novidade> notas;
        private bool procurando = true;
        private bool preenchendo;

        public Tela(Ambiente ambiente)
        {
            this.ambiente = ambiente;
            ajustes = Ajustes.Ler(ambiente.ArquivoDeAjustes);

            Text = "Yin Client";
            BackColor = Fundo;
            ForeColor = Texto;
            Font = new Font("Segoe UI", 9.5F);
            AutoScaleDimensions = new SizeF(96F, 96F);
            AutoScaleMode = AutoScaleMode.Dpi;
            ClientSize = new Size(820, 480);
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

            Panel lateral = new Panel();
            lateral.SetBounds(0, 0, 180, 480);
            lateral.BackColor = Lateral;
            Controls.Add(lateral);
            Image logo = Logo();
            marca.SetBounds(20, 22, 44, 44);
            marca.BackgroundImage = logo;
            marca.BackgroundImageLayout = ImageLayout.Zoom;
            lateral.Controls.Add(marca);
            Rotulo(lateral, "YIN", logo == null ? 20 : 72, 22, 15F, FontStyle.Bold, Texto);
            Rotulo(lateral, "CLIENT", logo == null ? 22 : 74, 52, 8F, FontStyle.Regular, Apagado);
            string[] nomes = { "Início", "Novidades", "Configurações" };
            for (int i = 0; i < nomes.Length; i++)
            {
                int indice = i;
                Button aba = Botao(lateral, nomes[i], 0, 96 + i * 42, 180, 38, Lateral,
                    delegate { Mostrar(indice); });
                aba.TextAlign = ContentAlignment.MiddleLeft;
                aba.Padding = new Padding(16, 0, 0, 0);
                aba.Paint += delegate(object origem, PaintEventArgs evento)
                {
                    if (paginas.Count > indice && (bool)paginas[indice].Tag)
                    {
                        using (SolidBrush tinta = new SolidBrush(Destaque))
                        {
                            evento.Graphics.FillRectangle(tinta, 0, 0, 3, ((Button)origem).Height);
                        }
                    }
                };
                abas.Add(aba);
            }
            Rotulo(lateral, "Minecraft 1.8.9", 20, 446, 8.5F, FontStyle.Regular, Apagado);

            Panel inicio = Pagina();
            Rotulo(inicio, "Pronto para jogar?", 28, 24, 18F, FontStyle.Bold, Texto);
            Linha(nomeDaInstancia, inicio, 30, 68, 580, 22, Texto);
            Linha(versoes, inicio, 30, 92, 580, 22, Apagado);
            jogar = Botao(inicio, "JOGAR", 30, 126, 580, 62, Destaque, delegate { Principal(); });
            jogar.Font = new Font("Segoe UI", 15F, FontStyle.Bold);
            jogar.ForeColor = Color.FromArgb(12, 14, 22);
            Linha(aviso, inicio, 30, 198, 580, 44, Apagado);
            Panel cartao = new Panel();
            cartao.SetBounds(30, 252, 580, 200);
            cartao.BackColor = Superficie;
            inicio.Controls.Add(cartao);
            Linha(destaqueTitulo, cartao, 16, 12, 548, 24, Texto);
            destaqueTitulo.Font = new Font("Segoe UI", 11F, FontStyle.Bold);
            destaqueTitulo.BackColor = Superficie;
            Linha(destaqueTexto, cartao, 16, 42, 548, 146, Apagado);
            destaqueTexto.BackColor = Superficie;
            destaqueTexto.UseMnemonic = false;

            Panel mural = Pagina();
            Rotulo(mural, "Novidades", 28, 24, 18F, FontStyle.Bold, Texto);
            novidades.SetBounds(30, 72, 580, 380);
            novidades.Multiline = true;
            novidades.ReadOnly = true;
            novidades.ScrollBars = ScrollBars.Vertical;
            novidades.BorderStyle = BorderStyle.None;
            novidades.BackColor = Superficie;
            novidades.ForeColor = Texto;
            novidades.TabStop = false;
            mural.Controls.Add(novidades);

            Panel opcoes = Pagina();
            Rotulo(opcoes, "Configurações", 28, 24, 18F, FontStyle.Bold, Texto);
            Rotulo(opcoes, "Instância do PrismLauncher", 28, 74, 9.5F, FontStyle.Regular, Texto);
            Lista(instancias, opcoes, 30, 98, 440);
            instancias.SelectedIndexChanged += delegate { TrocarInstancia(); };
            criarOutra = Botao(opcoes, "Criar nova", 480, 96, 130, 29, Elevada, delegate { Criar(); });
            Rotulo(opcoes, "Memória RAM do jogo (para o 1.8.9, 2 a 4 GB bastam)", 28, 142, 9.5F,
                FontStyle.Regular, Texto);
            Lista(memoria, opcoes, 30, 166, 220);
            memoria.SelectedIndexChanged += delegate { TrocarMemoria(); };
            Rotulo(opcoes, "PrismLauncher", 28, 210, 9.5F, FontStyle.Regular, Texto);
            caminhoDoPrism.SetBounds(30, 234, 440, 25);
            caminhoDoPrism.ReadOnly = true;
            caminhoDoPrism.BorderStyle = BorderStyle.FixedSingle;
            caminhoDoPrism.BackColor = Superficie;
            caminhoDoPrism.ForeColor = Apagado;
            opcoes.Controls.Add(caminhoDoPrism);
            Botao(opcoes, "Procurar...", 480, 232, 130, 29, Elevada, delegate { Procurar(); });
            fechar.SetBounds(30, 280, 400, 24);
            fechar.Text = "Fechar o launcher quando o jogo abrir";
            fechar.Checked = ajustes.FecharAoJogar;
            fechar.CheckedChanged += delegate
            {
                ajustes.FecharAoJogar = fechar.Checked;
                Guardar();
            };
            opcoes.Controls.Add(fechar);
            Botao(opcoes, "Pasta de mods", 30, 328, 186, 32, Elevada, delegate { AbrirPasta("mods"); });
            Botao(opcoes, "Capturas de tela", 227, 328, 186, 32, Elevada, delegate { AbrirPasta("screenshots"); });
            Botao(opcoes, "Abrir o Prism", 424, 328, 186, 32, Elevada, delegate { AbrirPrism(); });
            Label conta = new Label();
            Linha(conta, opcoes, 30, 384, 580, 60, Apagado);
            conta.Text = "A conta e o download do jogo ficam por conta do PrismLauncher: entre nele com a sua conta "
                + "Microsoft. O Yin não pede nem guarda senhas.";

            busca.DoWork += Buscar;
            busca.RunWorkerCompleted += Encontrar;
            trabalho.DoWork += Preparar;
            trabalho.RunWorkerCompleted += Lancar;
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
                if (!trabalho.IsBusy && !despedida.Enabled)
                {
                    Recarregar();
                }
            };

            Mostrar(0);
            Recarregar();
            busca.RunWorkerAsync();
        }

        // ---- Montagem ----

        private static Image Logo()
        {
            Stream dados = Assembly.GetExecutingAssembly().GetManifestResourceStream("logo.png");
            return dados == null ? null : Image.FromStream(dados);
        }

        private static byte[] Icone()
        {
            using (Stream dados = Assembly.GetExecutingAssembly().GetManifestResourceStream("logo.png"))
            {
                if (dados == null)
                {
                    return null;
                }
                using (MemoryStream copia = new MemoryStream())
                {
                    dados.CopyTo(copia);
                    return copia.ToArray();
                }
            }
        }

        private Panel Pagina()
        {
            Panel pagina = new Panel();
            pagina.SetBounds(180, 0, 640, 480);
            pagina.Tag = false;
            Controls.Add(pagina);
            paginas.Add(pagina);
            return pagina;
        }

        private void Mostrar(int indice)
        {
            for (int i = 0; i < paginas.Count; i++)
            {
                paginas[i].Tag = i == indice;
                paginas[i].Visible = i == indice;
                abas[i].BackColor = i == indice ? Superficie : Lateral;
                abas[i].ForeColor = i == indice ? Texto : Apagado;
                abas[i].Invalidate();
            }
        }

        private static void Rotulo(Control pai, string texto, int x, int y, float tamanho, FontStyle estilo,
            Color cor)
        {
            Label rotulo = new Label();
            rotulo.AutoSize = true;
            rotulo.Location = new Point(x, y);
            rotulo.Font = new Font("Segoe UI", tamanho, estilo);
            rotulo.ForeColor = cor;
            rotulo.Text = texto;
            pai.Controls.Add(rotulo);
            rotulo.BringToFront();
        }

        private static void Linha(Label rotulo, Control pai, int x, int y, int largura, int altura, Color cor)
        {
            rotulo.SetBounds(x, y, largura, altura);
            rotulo.ForeColor = cor;
            rotulo.AutoEllipsis = true;
            pai.Controls.Add(rotulo);
        }

        private static Button Botao(Control pai, string texto, int x, int y, int largura, int altura, Color cor,
            EventHandler acao)
        {
            Button botao = new Button();
            botao.Text = texto;
            botao.SetBounds(x, y, largura, altura);
            botao.FlatStyle = FlatStyle.Flat;
            botao.FlatAppearance.BorderSize = 0;
            botao.BackColor = cor;
            botao.ForeColor = Texto;
            botao.Cursor = Cursors.Hand;
            botao.Click += acao;
            pai.Controls.Add(botao);
            return botao;
        }

        private static void Lista(ComboBox lista, Control pai, int x, int y, int largura)
        {
            lista.SetBounds(x, y, largura, 26);
            lista.DropDownStyle = ComboBoxStyle.DropDownList;
            lista.FlatStyle = FlatStyle.Flat;
            lista.BackColor = Superficie;
            lista.ForeColor = Texto;
            pai.Controls.Add(lista);
        }

        // ---- Estado ----

        private Instancia Escolhida()
        {
            return instancias.SelectedItem as Instancia;
        }

        /// <summary>Procura de novo o Prism e as instâncias.</summary>
        private void Recarregar()
        {
            prism = ambiente.AcharPrism(ajustes.Prism);
            dados = Nucleo.Dados(prism, ambiente.DadosDoPrism);
            List<Instancia> achadas = Prism.Instancias(dados);
            preenchendo = true;
            instancias.Items.Clear();
            instancias.Items.AddRange(achadas.ToArray());
            instancias.SelectedItem = Preferida(achadas);
            preenchendo = false;
            caminhoDoPrism.Text = prism ?? "Não encontrado";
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
            nomeDaInstancia.Text = instancia == null ? "Nenhuma instância escolhida" : "Instância: " + instancia.Nome;
            versoes.Text = "Instalada: " + (instalada ?? "nenhuma") + "    Disponível: "
                + (publicacao != null ? publicacao.Versao : procurando ? "procurando..." : "sem conexão");
            memoria.Enabled = instancia != null;
            criarOutra.Enabled = prism != null && !trabalho.IsBusy;
            bool ocupado = trabalho.IsBusy || despedida.Enabled;
            jogar.Enabled = !ocupado;
            if (ocupado)
            {
                return;
            }
            if (prism == null)
            {
                jogar.Text = "BAIXAR O PRISMLAUNCHER";
                Dizer("Instale o PrismLauncher e volte aqui. Se já tiver, aponte o caminho em Configurações.", Atencao);
            }
            else if (instancia == null)
            {
                jogar.Text = "CRIAR INSTÂNCIA";
                Dizer("Vou criar uma instância 1.8.9 com Forge no Prism. Ou escolha uma sua em Configurações.",
                    Apagado);
            }
            else if (procurando)
            {
                jogar.Text = "PROCURANDO ATUALIZAÇÕES...";
                jogar.Enabled = false;
                Dizer("", Apagado);
            }
            else
            {
                bool baixar = publicacao != null
                    && (instalada == null || Nucleo.MaisNova(publicacao.Versao, instalada));
                jogar.Text = !baixar ? "JOGAR" : instalada == null ? "INSTALAR E JOGAR" : "ATUALIZAR E JOGAR";
                jogar.Enabled = publicacao != null || instalada != null;
                if (!File.Exists(Path.Combine(dados, "prismlauncher.cfg")))
                {
                    Dizer("Abra o Prism uma vez e entre com a sua conta antes de jogar.", Atencao);
                }
                else if (publicacao == null)
                {
                    Dizer(instalada == null ? "Sem conexão com o GitHub, e o client ainda não está instalado."
                        : "Sem conexão com o GitHub: dá para jogar com a versão instalada.", Atencao);
                }
                else
                {
                    Dizer(baixar ? "Há uma versão para baixar." : "Tudo em dia.", baixar ? Apagado : Bom);
                }
            }
        }

        private void Dizer(string texto, Color cor)
        {
            aviso.ForeColor = cor;
            aviso.Text = texto;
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

        private void TrocarInstancia()
        {
            if (preenchendo || Escolhida() == null)
            {
                return;
            }
            ajustes.Instancia = Escolhida().Id;
            Guardar();
            PreencherMemoria();
            Conferir();
        }

        [DllImport("kernel32.dll")]
        private static extern bool GetPhysicallyInstalledSystemMemory(out long quilobytes);

        private void PreencherMemoria()
        {
            long total;
            int limite = GetPhysicallyInstalledSystemMemory(out total) ? (int)(total / 1024) : 8192;
            int atual = 0;
            try
            {
                atual = Escolhida() == null ? 0 : Nucleo.Memoria(Escolhida().Pasta);
            }
            catch (IOException)
            {
            }
            preenchendo = true;
            memoria.Items.Clear();
            memoriasOferecidas.Clear();
            List<int> opcoes = new List<int>();
            foreach (int valor in Memorias)
            {
                if (valor < limite)
                {
                    opcoes.Add(valor);
                }
            }
            // Um valor escolhido à mão no Prism continua aparecendo.
            if (!opcoes.Contains(atual))
            {
                opcoes.Add(atual);
                opcoes.Sort();
            }
            foreach (int valor in opcoes)
            {
                memoriasOferecidas.Add(valor);
                memoria.Items.Add(valor == 0 ? "Padrão do Prism"
                    : valor % 1024 == 0 ? (valor / 1024) + " GB" : valor + " MB");
            }
            memoria.SelectedIndex = memoriasOferecidas.IndexOf(atual);
            preenchendo = false;
        }

        private void TrocarMemoria()
        {
            if (preenchendo || Escolhida() == null || memoria.SelectedIndex < 0)
            {
                return;
            }
            try
            {
                Nucleo.GravarMemoria(Escolhida().Pasta, memoriasOferecidas[memoria.SelectedIndex]);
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
                Abrir(new ProcessStartInfo(Nucleo.SiteDoPrism));
            }
            else if (Escolhida() == null)
            {
                Criar();
            }
            else if (!trabalho.IsBusy)
            {
                jogar.Text = "PREPARANDO...";
                Dizer("Conferindo o client...", Apagado);
                trabalho.RunWorkerAsync(new object[] { Escolhida(), publicacao });
                jogar.Enabled = false;
            }
        }

        private void Criar()
        {
            try
            {
                Instancia nova = Nucleo.CriarInstancia(dados, 2048, Icone());
                ajustes.Instancia = nova.Id;
                Guardar();
                Recarregar();
                Mostrar(0);
                if (PrismAberto())
                {
                    Dizer("Instância criada. Se ela não aparecer no Prism, feche-o antes de jogar.", Atencao);
                }
            }
            catch (Exception erro)
            {
                Dizer("Não consegui criar a instância: " + erro.Message, Ruim);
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
            if (notas == null || notas.Count == 0)
            {
                destaqueTitulo.Text = "Novidades";
                destaqueTexto.Text = novidades.Text = "Não consegui buscar as novidades agora.";
            }
            else
            {
                destaqueTitulo.Text = notas[0].Titulo;
                destaqueTexto.Text = notas[0].Texto;
                StringBuilder tudo = new StringBuilder();
                foreach (Novidade nota in notas)
                {
                    tudo.Append(nota.Titulo).Append("\n\n").Append(nota.Texto).Append("\n\n\n");
                }
                novidades.Text = tudo.ToString().TrimEnd().Replace("\n", "\r\n");
                novidades.Select(0, 0);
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
                    : evento.Error.Message, Ruim);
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
            jogar.Text = "ABRINDO...";
            Dizer("O PrismLauncher vai abrir o jogo.", Bom);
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
                Dizer("Não consegui abrir " + pedido.FileName + ": " + erro.Message, Ruim);
                return false;
            }
        }

        private void AbrirPrism()
        {
            Abrir(new ProcessStartInfo(prism ?? Nucleo.SiteDoPrism));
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
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new Tela(new Ambiente()));
        }
    }
}
