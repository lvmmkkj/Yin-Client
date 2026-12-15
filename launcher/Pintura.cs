using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;
using YinInstalador;

namespace YinLauncher
{
    /// <summary>
    /// O desenho da janela. Tudo é pintado em uma área de 960 x 580 e ampliado conforme a escala do Windows;
    /// o que é clicável registra a própria área enquanto é desenhado.
    /// </summary>
    public sealed partial class Tela
    {
        private const int Larga = 960;
        private const int Alta = 580;
        private const int Lado = 208;
        private const int Margem = 240;
        private const int Util = 688;

        private sealed class Alvo
        {
            public string Id;
            public RectangleF Area;
            public Action Acao;
        }

        private readonly List<Alvo> alvos = new List<Alvo>();
        private readonly Timer animacao = new Timer();
        private Bitmap fundo;
        private float escala = 1;
        private string sobre;
        private float rolagem;
        private float rolagemMaxima;

        private void PrepararPintura()
        {
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.UserPaint
                | ControlStyles.OptimizedDoubleBuffer, true);
            using (Graphics g = CreateGraphics())
            {
                escala = g.DpiX / 96F;
            }
            Rectangle area = Screen.PrimaryScreen.WorkingArea;
            escala = Math.Min(escala, Math.Min(area.Width / (float)Larga, area.Height / (float)Alta));
            ClientSize = new Size((int)(Larga * escala), (int)(Alta * escala));
            animacao.Interval = 40;
            animacao.Tick += delegate
            {
                // Parada quando não há quem veja.
                if (pagina == 0 && ActiveForm == this && WindowState != FormWindowState.Minimized)
                {
                    Invalidate();
                }
            };
            animacao.Start();
        }

        protected override void OnPaint(PaintEventArgs evento)
        {
            Graphics g = evento.Graphics;
            if (fundo == null)
            {
                fundo = PintarFundo();
            }
            g.DrawImageUnscaled(fundo, 0, 0);
            Desenho.Preparar(g, escala);
            alvos.Clear();
            PintarMenu(g);
            if (pagina == 0)
            {
                PintarInicio(g);
            }
            else if (pagina == 1)
            {
                PintarNovidades(g);
            }
            else
            {
                PintarOpcoes(g);
            }
            PintarBotoesDaJanela(g);
        }

        /// <summary>A parte que não muda, pintada uma vez só.</summary>
        private Bitmap PintarFundo()
        {
            Bitmap imagem = new Bitmap(ClientSize.Width, ClientSize.Height);
            using (Graphics g = Graphics.FromImage(imagem))
            {
                Desenho.Preparar(g, escala);
                using (LinearGradientBrush ceu = new LinearGradientBrush(new Rectangle(0, 0, Larga, Alta),
                    Desenho.Noite, Desenho.Base, 65F))
                {
                    g.FillRectangle(ceu, 0, 0, Larga, Alta);
                }
                Desenho.Brilho(g, 760, 190, 360, Desenho.Destaque, 70);
                Desenho.Brilho(g, 330, 560, 330, Desenho.Violeta, 48);
                Desenho.Brilho(g, 930, 600, 260, Color.FromArgb(76, 211, 240), 26);
                using (SolidBrush painel = new SolidBrush(Color.FromArgb(225, Desenho.Lateral)))
                {
                    g.FillRectangle(painel, 0, 0, Lado, Alta);
                }
                using (Pen fio = new Pen(Color.FromArgb(120, Desenho.Borda)))
                {
                    g.DrawLine(fio, Lado, 0, Lado, Alta);
                }
            }
            return imagem;
        }

        private bool Registrar(string id, RectangleF area, Action acao)
        {
            alvos.Add(new Alvo { Id = id, Area = area, Acao = acao });
            return sobre == id;
        }

        private void Botao(Graphics g, string id, string texto, RectangleF r, Action acao)
        {
            bool aceso = Registrar(id, r, acao);
            Desenho.Caixa(g, r, 9, aceso ? Desenho.ControleAceso : Desenho.Controle);
            Desenho.Bloco(g, texto, 14, true, Desenho.Texto, r, StringAlignment.Center, StringAlignment.Center);
        }

        private void PintarMenu(Graphics g)
        {
            Desenho.Simbolo(g, 38, 44, 17, Desenho.Destaque, Color.FromArgb(32, 37, 58));
            Desenho.Escrever(g, "YIN", 20, true, Desenho.Destaque, 66, 24);
            Desenho.Escrever(g, "CLIENT", 20, true, Desenho.Texto, 66 + Desenho.Largura(g, "YIN ", 20, true) + 6, 24);
            Desenho.Escrever(g, "LAUNCHER", 10, true, Desenho.Apagado, 67, 52);

            string[] nomes = { "Início", "Novidades", "Configurações" };
            for (int i = 0; i < nomes.Length; i++)
            {
                int indice = i;
                RectangleF r = new RectangleF(14, 104 + i * 48, Lado - 28, 40);
                bool aceso = Registrar("aba" + i, r, delegate { Mostrar(indice); });
                bool ativa = pagina == i;
                if (ativa || aceso)
                {
                    Desenho.Caixa(g, r, 9, ativa ? Color.FromArgb(48, Desenho.Destaque)
                        : Color.FromArgb(120, Desenho.Controle));
                }
                if (ativa)
                {
                    Desenho.Caixa(g, new RectangleF(r.X, r.Y + 10, 3.5F, 20), 1.7F, Desenho.Destaque);
                }
                Color cor = ativa ? Desenho.Texto : Desenho.Apagado;
                Sinal(g, i, r.X + 26, r.Y + 20, ativa ? Desenho.Destaque : Desenho.Apagado);
                Desenho.Escrever(g, nomes[i], 14.5F, ativa, cor, r.X + 48, r.Y + 11);
            }

            // Apoio ao desenvolvedor, discreto, logo acima da versão do jogo.
            RectangleF apoio = new RectangleF(14, Alta - 120, Lado - 28, 36);
            Color pix = Color.FromArgb(46, 212, 122);
            bool apoioAceso = Registrar("apoio", apoio, delegate { Abrir(new ProcessStartInfo(Nucleo.Apoio)); });
            Desenho.Caixa(g, apoio, 9, Color.FromArgb(apoioAceso ? 70 : 34, pix));
            Desenho.Bloco(g, "\u2665  Apoie o Yin via Pix", 12, true, apoioAceso ? Desenho.Texto : pix, apoio,
                StringAlignment.Center, StringAlignment.Center);

            RectangleF rodape = new RectangleF(14, Alta - 76, Lado - 28, 60);
            Desenho.Cartao(g, rodape);
            Desenho.Escrever(g, "Minecraft " + Versao.Jogo, 13, true, Desenho.Texto, rodape.X + 14, rodape.Y + 11);
            Desenho.Escrever(g, Versao.Carregador + ", pelo PrismLauncher", 11.5F, false, Desenho.Apagado, rodape.X + 14,
                rodape.Y + 33);
        }

        /// <summary>Os ícones do menu, desenhados com traços: casa, jornal e controles.</summary>
        private static void Sinal(Graphics g, int qual, float x, float y, Color cor)
        {
            using (Pen traco = new Pen(cor, 1.7F))
            {
                traco.LineJoin = LineJoin.Round;
                traco.StartCap = LineCap.Round;
                traco.EndCap = LineCap.Round;
                if (qual == 0)
                {
                    g.DrawLines(traco, new[] { new PointF(x - 8, y - 1), new PointF(x, y - 8), new PointF(x + 8, y - 1) });
                    g.DrawLines(traco, new[] { new PointF(x - 6, y - 2), new PointF(x - 6, y + 7),
                        new PointF(x + 6, y + 7), new PointF(x + 6, y - 2) });
                }
                else if (qual == 1)
                {
                    using (GraphicsPath folha = Desenho.Arredondado(new RectangleF(x - 7, y - 8, 14, 16), 2.5F))
                    {
                        g.DrawPath(traco, folha);
                    }
                    for (int i = -1; i <= 1; i++)
                    {
                        g.DrawLine(traco, x - 3, y + i * 4, x + 3, y + i * 4);
                    }
                }
                else
                {
                    for (int i = -1; i <= 1; i++)
                    {
                        g.DrawLine(traco, x - 8, y + i * 6, x + 8, y + i * 6);
                        float botao = x + (i == 0 ? 3 : -3);
                        using (SolidBrush tinta = new SolidBrush(cor))
                        {
                            g.FillEllipse(tinta, botao - 2.8F, y + i * 6 - 2.8F, 5.6F, 5.6F);
                        }
                    }
                }
            }
        }

        private void PintarBotoesDaJanela(Graphics g)
        {
            RectangleF minimizar = new RectangleF(Larga - 84, 8, 36, 28);
            RectangleF fecharJanela = new RectangleF(Larga - 44, 8, 36, 28);
            bool a = Registrar("minimizar", minimizar, delegate { WindowState = FormWindowState.Minimized; });
            bool b = Registrar("fechar", fecharJanela, delegate { Close(); });
            if (a)
            {
                Desenho.Caixa(g, minimizar, 7, Desenho.ControleAceso);
            }
            if (b)
            {
                Desenho.Caixa(g, fecharJanela, 7, Desenho.Ruim);
            }
            using (Pen traco = new Pen(Desenho.Texto, 1.4F))
            {
                g.DrawLine(traco, minimizar.X + 13, 22, minimizar.X + 23, 22);
                g.DrawLine(traco, fecharJanela.X + 13, 17, fecharJanela.X + 23, 27);
                g.DrawLine(traco, fecharJanela.X + 23, 17, fecharJanela.X + 13, 27);
            }
        }

        // ---- Início ----

        private void PintarInicio(Graphics g)
        {
            double tempo = Environment.TickCount / 1000.0;
            Estrelas(g, tempo);
            Emblema(g, 770, 212, tempo);

            Desenho.Escrever(g, "Pronto para jogar?", 16, false, Desenho.Apagado, Margem + 3, 38);
            Desenho.Escrever(g, "YIN", 54, true, Desenho.Destaque, Margem, 56);
            Desenho.Escrever(g, "CLIENT", 54, true, Desenho.Texto,
                Margem + Desenho.Largura(g, "YIN", 54, true) + 16, 56);

            PintarVersoes(g, new RectangleF(Margem, 134, 330, 66));
            float x = Etiqueta(g, Margem, 208, instanciaNome, Desenho.Destaque);
            Etiqueta(g, x + 8, 208, versaoTexto, Desenho.Violeta);

            PintarJogar(g, new RectangleF(Margem, 248, 330, 64));

            if (avisoTexto.Length > 0)
            {
                using (SolidBrush ponto = new SolidBrush(avisoCor))
                {
                    g.FillEllipse(ponto, Margem + 2, 330, 8, 8);
                }
                Desenho.Bloco(g, avisoTexto, 13, false, avisoCor, new RectangleF(Margem + 14, 324, 340, 56),
                    StringAlignment.Near, StringAlignment.Near);
            }

            RectangleF cartao = new RectangleF(Margem, 388, Util, 168);
            Desenho.Cartao(g, cartao);
            Desenho.Escrever(g, "ÚLTIMA NOVIDADE", 11, true, Desenho.Destaque, cartao.X + 20, cartao.Y + 16);
            RectangleF todas = new RectangleF(cartao.Right - 108, cartao.Y + 10, 94, 26);
            bool aceso = Registrar("todas", todas, delegate { Mostrar(1); });
            Desenho.Bloco(g, "Ver todas  ›", 12.5F, true, aceso ? Desenho.Texto : Desenho.Apagado, todas,
                StringAlignment.Far, StringAlignment.Center);
            bool tem = notas != null && notas.Count > 0;
            Desenho.Escrever(g, tem ? notas[0].Titulo : "Novidades", 17, true, Desenho.Texto, cartao.X + 20,
                cartao.Y + 38);
            Desenho.Bloco(g, tem ? notas[0].Texto : procurando ? "Procurando..." : SemNovidades, 12.5F, false,
                Desenho.Apagado, new RectangleF(cartao.X + 17, cartao.Y + 70, Util - 34, 86), StringAlignment.Near,
                StringAlignment.Near);
        }

        /// <summary>Sempre duas linhas, para a grade caber no espaço dela com qualquer número de versões.</summary>
        private static readonly int VersoesPorLinha = (Edicao.Todas.Length + 1) / 2;

        /// <summary>A escolha da versão do jogo, em uma grade.</summary>
        private void PintarVersoes(Graphics g, RectangleF r)
        {
            Desenho.Caixa(g, r, 9, Desenho.Controle);
            float passo = r.Width / VersoesPorLinha;
            float linha = r.Height / ((Edicao.Todas.Length + VersoesPorLinha - 1) / VersoesPorLinha);
            for (int i = 0; i < Edicao.Todas.Length; i++)
            {
                string jogo = Edicao.Todas[i].Jogo;
                RectangleF parte = new RectangleF(r.X + i % VersoesPorLinha * passo, r.Y + i / VersoesPorLinha * linha,
                    passo, linha);
                bool em = !Ocupado() && Registrar("versao" + jogo, parte, delegate { EscolherVersao(jogo); });
                bool ativa = jogo == Versao.Jogo;
                RectangleF dentro = parte;
                dentro.Inflate(-3, -3);
                if (ativa)
                {
                    Desenho.Caixa(g, dentro, 7, Desenho.Destaque);
                }
                else if (em)
                {
                    Desenho.Caixa(g, dentro, 7, Desenho.ControleAceso);
                }
                Desenho.Bloco(g, jogo, VersoesPorLinha > 5 ? 11.5F : 13, ativa, Desenho.Texto, parte,
                    StringAlignment.Center, StringAlignment.Center);
            }
        }

        /// <returns>Onde a etiqueta termina.</returns>
        private static float Etiqueta(Graphics g, float x, float y, string texto, Color cor)
        {
            float largura = Math.Min(300, Desenho.Largura(g, texto, 12.5F, false) + 40);
            RectangleF r = new RectangleF(x, y, largura, 28);
            Desenho.Caixa(g, r, 13.5F, Desenho.Superficie);
            using (SolidBrush ponto = new SolidBrush(cor))
            {
                g.FillEllipse(ponto, x + 12, y + 11, 6, 6);
            }
            Desenho.Bloco(g, texto, 12.5F, false, Desenho.Texto, new RectangleF(x + 22, y, largura - 22, 28),
                StringAlignment.Near, StringAlignment.Center);
            return x + largura;
        }

        private void PintarJogar(Graphics g, RectangleF r)
        {
            bool aceso = botaoAtivo && Registrar("jogar", r, delegate { Principal(); });
            if (botaoAtivo)
            {
                for (int i = 6; i > 0; i--)
                {
                    RectangleF halo = r;
                    halo.Inflate(i * 1.6F, i * 1.6F);
                    halo.Offset(0, 3);
                    Desenho.Caixa(g, halo, 15 + i, Color.FromArgb(aceso ? 15 : 9, Desenho.Destaque));
                }
                using (GraphicsPath forma = Desenho.Arredondado(r, 14))
                using (LinearGradientBrush tinta = new LinearGradientBrush(
                    new RectangleF(r.X - 1, r.Y - 1, r.Width + 2, r.Height + 2),
                    aceso ? Color.FromArgb(135, 163, 255) : Desenho.Destaque,
                    aceso ? Color.FromArgb(177, 139, 255) : Desenho.Violeta, 12F))
                {
                    g.FillPath(tinta, forma);
                }
            }
            else
            {
                Desenho.Caixa(g, r, 14, Desenho.Controle);
            }
            Color cor = botaoAtivo ? Color.White : Desenho.Apagado;
            float tamanho = botaoTexto.Length > 18 ? 15 : botaoTexto.Length > 8 ? 18 : 24;
            float largura = Desenho.Largura(g, botaoTexto, tamanho, true);
            bool seta = botaoTexto.EndsWith("JOGAR", StringComparison.Ordinal);
            float inicio = r.X + (r.Width - largura - (seta ? 30 : 0)) / 2;
            if (seta)
            {
                float meio = r.Y + r.Height / 2;
                using (SolidBrush tinta = new SolidBrush(cor))
                {
                    g.FillPolygon(tinta, new[] { new PointF(inicio, meio - 10), new PointF(inicio + 17, meio),
                        new PointF(inicio, meio + 10) });
                }
                inicio += 30;
            }
            Desenho.Bloco(g, botaoTexto, tamanho, true, cor, new RectangleF(inicio - 8, r.Y, largura + 24, r.Height),
                StringAlignment.Near, StringAlignment.Center);
        }

        /// <summary>O símbolo grande com os anéis da tela inicial do jogo.</summary>
        private static void Emblema(Graphics g, float x, float y, double tempo)
        {
            using (Pen fraco = new Pen(Color.FromArgb(28, Desenho.Texto)))
            using (Pen medio = new Pen(Color.FromArgb(48, Desenho.Texto)))
            using (Pen arco = new Pen(Color.FromArgb(190, Desenho.Destaque), 2.2F))
            {
                g.DrawEllipse(fraco, x - 152, y - 152, 304, 304);
                g.DrawEllipse(medio, x - 126, y - 126, 252, 252);
                g.DrawArc(arco, x - 126, y - 126, 252, 252, (float)(tempo * 24 % 360), 64);
                g.DrawArc(arco, x - 152, y - 152, 304, 304, (float)(360 - tempo * 15 % 360), 38);
            }
            using (SolidBrush aro = new SolidBrush(Color.FromArgb(21, 24, 39)))
            {
                g.FillEllipse(aro, x - 100, y - 100, 200, 200);
            }
            Desenho.Simbolo(g, x, y, 94, Desenho.Destaque, Color.FromArgb(22, 26, 43));
        }

        /// <summary>Pontos à deriva, ligados quando próximos, como no fundo do jogo.</summary>
        private static void Estrelas(Graphics g, double tempo)
        {
            const int total = 34;
            PointF[] pontos = new PointF[total];
            for (int i = 0; i < total; i++)
            {
                double semente = i * 73.13;
                double x = (semente * 5.7 + tempo * (3 + i % 5)) % (Larga - Lado);
                double y = (semente * 3.1) % 370 + Math.Sin(tempo * 0.35 + i) * 7 + 8;
                pontos[i] = new PointF(Lado + (float)x, (float)y);
            }
            for (int i = 0; i < total; i++)
            {
                for (int j = i + 1; j < total; j++)
                {
                    double dx = pontos[i].X - pontos[j].X;
                    double dy = pontos[i].Y - pontos[j].Y;
                    double distancia = Math.Sqrt(dx * dx + dy * dy);
                    if (distancia < 90)
                    {
                        using (Pen fio = new Pen(Color.FromArgb((int)(34 * (1 - distancia / 90)), 190, 200, 255)))
                        {
                            g.DrawLine(fio, pontos[i], pontos[j]);
                        }
                    }
                }
                using (SolidBrush tinta = new SolidBrush(Color.FromArgb(50 + i % 4 * 28, 207, 216, 255)))
                {
                    float lado = 1.6F + i % 3;
                    g.FillEllipse(tinta, pontos[i].X, pontos[i].Y, lado, lado);
                }
            }
        }

        // ---- Novidades ----

        private void PintarNovidades(Graphics g)
        {
            Desenho.Escrever(g, "Novidades", 28, true, Desenho.Texto, Margem, 38);
            Desenho.Escrever(g, "O que mudou nas últimas versões", 13, false, Desenho.Apagado, Margem + 2, 78);
            RectangleF janela = new RectangleF(Margem, 110, Util, Alta - 126);
            if (notas == null || notas.Count == 0)
            {
                Desenho.Escrever(g, procurando ? "Procurando..." : SemNovidades, 13.5F, false, Desenho.Apagado,
                    Margem + 2, 120);
                rolagemMaxima = 0;
                return;
            }
            GraphicsState antes = g.Save();
            g.SetClip(janela);
            float y = janela.Y - rolagem;
            foreach (Novidade nota in notas)
            {
                float corpo = Desenho.Altura(g, nota.Texto, 13, Util - 52);
                RectangleF cartao = new RectangleF(Margem, y, Util - 12, corpo + 62);
                if (cartao.Bottom > janela.Y && cartao.Y < janela.Bottom)
                {
                    Desenho.Cartao(g, cartao);
                    Desenho.Escrever(g, nota.Titulo, 17, true, Desenho.Destaque, cartao.X + 20, cartao.Y + 16);
                    Desenho.Bloco(g, nota.Texto, 13, false, Desenho.Texto,
                        new RectangleF(cartao.X + 17, cartao.Y + 48, Util - 52, corpo + 8), StringAlignment.Near,
                        StringAlignment.Near);
                }
                y += cartao.Height + 12;
            }
            g.Restore(antes);
            float total = y + rolagem - janela.Y - 12;
            rolagemMaxima = Math.Max(0, total - janela.Height);
            if (rolagemMaxima > 0)
            {
                float barra = Math.Max(30, janela.Height * janela.Height / total);
                float topo = janela.Y + (janela.Height - barra) * rolagem / rolagemMaxima;
                Desenho.Caixa(g, new RectangleF(Margem + Util - 4, topo, 4, barra), 2, Desenho.ControleAceso);
            }
        }

        // ---- Configurações ----

        private void PintarOpcoes(Graphics g)
        {
            Desenho.Escrever(g, "Configurações", 28, true, Desenho.Texto, Margem, 38);
            Desenho.Escrever(g, "Valem para a versão " + Versao.Jogo, 13, false, Desenho.Apagado, Margem + 2, 78);

            RectangleF a = Secao(g, 110, 84, "Instância do PrismLauncher");
            RectangleF lista = new RectangleF(a.X + 18, a.Y + 36, Util - 190, 34);
            bool aceso = Registrar("instancia", lista, delegate { EscolherNaLista(lista); });
            Desenho.Caixa(g, lista, 9, aceso ? Desenho.ControleAceso : Desenho.Controle);
            Instancia instancia = Escolhida();
            Desenho.Bloco(g, instancia == null ? "Nenhuma escolhida" : instancia.Nome, 13.5F, false, Desenho.Texto,
                new RectangleF(lista.X + 10, lista.Y, lista.Width - 44, lista.Height), StringAlignment.Near,
                StringAlignment.Center);
            using (Pen seta = new Pen(Desenho.Apagado, 1.6F))
            {
                g.DrawLines(seta, new[] { new PointF(lista.Right - 24, lista.Y + 15),
                    new PointF(lista.Right - 19, lista.Y + 20), new PointF(lista.Right - 14, lista.Y + 15) });
            }
            if (prism != null)
            {
                Botao(g, "criar", "Criar nova", new RectangleF(a.Right - 148, a.Y + 36, 130, 34), delegate { Criar(); });
            }

            RectangleF b = Secao(g, 206, 84, "Memória RAM do jogo");
            Desenho.Bloco(g, Versao.Fabric ? "Nas versões novas, 4 GB é um bom começo" : "Para o 1.8.9, 2 a 4 GB bastam", 12, false, Desenho.Apagado,
                new RectangleF(b.X + 300, b.Y + 10, b.Width - 318, 20), StringAlignment.Far, StringAlignment.Center);
            if (instancia == null)
            {
                Desenho.Escrever(g, "Escolha ou crie uma instância primeiro.", 13, false, Desenho.Apagado, b.X + 18,
                    b.Y + 44);
            }
            else
            {
                float passo = (Util - 36F) / memorias.Count;
                Desenho.Caixa(g, new RectangleF(b.X + 18, b.Y + 36, Util - 36, 34), 9, Desenho.Controle);
                for (int i = 0; i < memorias.Count; i++)
                {
                    int valor = memorias[i];
                    RectangleF parte = new RectangleF(b.X + 18 + i * passo, b.Y + 36, passo, 34);
                    bool em = Registrar("ram" + valor, parte, delegate { EscolherMemoria(valor); });
                    RectangleF dentro = parte;
                    dentro.Inflate(-3, -3);
                    if (valor == memoriaAtual)
                    {
                        Desenho.Caixa(g, dentro, 7, Desenho.Destaque);
                    }
                    else if (em)
                    {
                        Desenho.Caixa(g, dentro, 7, Desenho.ControleAceso);
                    }
                    Desenho.Bloco(g, NomeDaMemoria(valor), 13, valor == memoriaAtual, Desenho.Texto, parte,
                        StringAlignment.Center, StringAlignment.Center);
                }
            }

            RectangleF c = Secao(g, 302, 84, "PrismLauncher");
            Desenho.Bloco(g, prism ?? "Não encontrado", 12.5F, false, prism == null ? Desenho.Atencao : Desenho.Apagado,
                new RectangleF(c.X + 15, c.Y + 34, Util - 322, 38), StringAlignment.Near, StringAlignment.Center);
            Botao(g, "abrirprism", prism == null ? "Instalar" : "Abrir", new RectangleF(c.Right - 288, c.Y + 36, 130, 34),
                delegate { AbrirPrism(); });
            Botao(g, "procurar", "Procurar...", new RectangleF(c.Right - 148, c.Y + 36, 130, 34),
                delegate { Procurar(); });

            // Nas versões em Fabric há uma escolha a mais, e tudo se aperta um pouco.
            bool fabric = Versao.Fabric;
            Interruptor(g, "alternar", new RectangleF(Margem, fabric ? 394 : 398, Util, fabric ? 44 : 52),
                "Fechar o launcher quando o jogo abrir", ajustes.FecharAoJogar, delegate { AlternarFechar(); });
            if (fabric)
            {
                Interruptor(g, "desempenho", new RectangleF(Margem, 444, Util, 44),
                    "Mods de desempenho", ajustes.Desempenho,
                    delegate { AlternarDesempenho(); });
            }
            float botoes = fabric ? 498 : 464;

            float terco = (Util - 24) / 3F;
            Botao(g, "mods", "Pasta de mods", new RectangleF(Margem, botoes, terco, 38),
                delegate { AbrirPasta("mods"); });
            Botao(g, "capturas", "Capturas de tela", new RectangleF(Margem + terco + 12, botoes, terco, 38),
                delegate { AbrirPasta("screenshots"); });
            Botao(g, "recarregar", "Procurar de novo", new RectangleF(Margem + (terco + 12) * 2, botoes, terco, 38),
                delegate { Recarregar(); });
            Desenho.Bloco(g, "A conta e o download do jogo ficam com o PrismLauncher. O Yin não pede nem guarda senhas.",
                12, false, Desenho.Apagado, new RectangleF(Margem, botoes + (fabric ? 42 : 56), Util, 36), StringAlignment.Center,
                StringAlignment.Center);
        }

        private void Interruptor(Graphics g, string nome, RectangleF r, string texto, bool ligado, Action acao)
        {
            Registrar(nome, r, delegate { acao(); });
            Desenho.Cartao(g, r);
            Desenho.Bloco(g, texto, 13.5F, false, Desenho.Texto, new RectangleF(r.X + 15, r.Y, r.Width - 90, r.Height),
                StringAlignment.Near, StringAlignment.Center);
            RectangleF chave = new RectangleF(r.Right - 62, r.Y + (r.Height - 22) / 2, 44, 22);
            Desenho.Caixa(g, chave, 10.5F, ligado ? Desenho.Destaque : Desenho.ControleAceso);
            using (SolidBrush bola = new SolidBrush(Color.White))
            {
                g.FillEllipse(bola, ligado ? chave.Right - 19 : chave.X + 3, chave.Y + 3, 16, 16);
            }
        }

        private static RectangleF Secao(Graphics g, float y, float altura, string titulo)
        {
            RectangleF r = new RectangleF(Margem, y, Util, altura);
            Desenho.Cartao(g, r);
            Desenho.Escrever(g, titulo, 13.5F, true, Desenho.Texto, r.X + 18, r.Y + 11);
            return r;
        }

        private static string NomeDaMemoria(int valor)
        {
            return valor == 0 ? "Padrão" : valor % 1024 == 0 ? (valor / 1024) + " GB" : valor + " MB";
        }

        private void EscolherNaLista(RectangleF onde)
        {
            if (instancias.Count == 0)
            {
                return;
            }
            ContextMenuStrip lista = new ContextMenuStrip();
            lista.Renderer = new ToolStripProfessionalRenderer(new CoresDoMenu());
            lista.ShowImageMargin = false;
            lista.Font = new Font("Segoe UI", 9.5F);
            foreach (Instancia opcao in instancias)
            {
                Instancia esta = opcao;
                ToolStripItem item = lista.Items.Add(opcao.Nome);
                item.ForeColor = Desenho.Texto;
                item.Click += delegate { EscolherInstancia(esta); };
            }
            lista.Show(this, new Point((int)(onde.X * escala), (int)((onde.Bottom + 2) * escala)));
        }

        // ---- Mouse ----

        private Alvo Sob(Point ponto)
        {
            PointF aqui = new PointF(ponto.X / escala, ponto.Y / escala);
            // O último registrado está por cima.
            for (int i = alvos.Count - 1; i >= 0; i--)
            {
                if (alvos[i].Area.Contains(aqui))
                {
                    return alvos[i];
                }
            }
            return null;
        }

        protected override void OnMouseMove(MouseEventArgs evento)
        {
            base.OnMouseMove(evento);
            Alvo alvo = Sob(evento.Location);
            string agora = alvo == null ? null : alvo.Id;
            if (agora != sobre)
            {
                sobre = agora;
                Cursor = alvo == null ? Cursors.Default : Cursors.Hand;
                Invalidate();
            }
        }

        protected override void OnMouseLeave(EventArgs evento)
        {
            base.OnMouseLeave(evento);
            sobre = null;
            Invalidate();
        }

        protected override void OnMouseDown(MouseEventArgs evento)
        {
            base.OnMouseDown(evento);
            // Sem a barra do Windows, o topo da janela é por onde se arrasta.
            if (evento.Button == MouseButtons.Left && Sob(evento.Location) == null && evento.Y < 90 * escala)
            {
                ReleaseCapture();
                SendMessage(Handle, 0xA1, (IntPtr)2, IntPtr.Zero);
            }
        }

        protected override void OnMouseUp(MouseEventArgs evento)
        {
            base.OnMouseUp(evento);
            Alvo alvo = Sob(evento.Location);
            if (evento.Button == MouseButtons.Left && alvo != null)
            {
                alvo.Acao();
                if (!IsDisposed)
                {
                    Invalidate();
                }
            }
        }

        protected override void OnMouseWheel(MouseEventArgs evento)
        {
            base.OnMouseWheel(evento);
            if (pagina == 1)
            {
                rolagem = Math.Max(0, Math.Min(rolagemMaxima, rolagem - evento.Delta / 120F * 48));
                Invalidate();
            }
        }

        protected override void OnKeyDown(KeyEventArgs evento)
        {
            base.OnKeyDown(evento);
            if (evento.KeyCode == Keys.Enter && pagina == 0 && botaoAtivo)
            {
                Principal();
            }
        }
    }
}
