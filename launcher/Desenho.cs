using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Drawing.Text;
using System.IO;
using System.Windows.Forms;

namespace YinLauncher
{
    /// <summary>Cores e formas do launcher, na mesma identidade das telas do client.</summary>
    public static class Desenho
    {
        public static readonly Color Noite = Color.FromArgb(9, 11, 18);
        public static readonly Color Base = Color.FromArgb(22, 24, 42);
        public static readonly Color Lateral = Color.FromArgb(14, 17, 26);
        public static readonly Color Superficie = Color.FromArgb(214, 24, 28, 40);
        public static readonly Color Controle = Color.FromArgb(39, 45, 61);
        public static readonly Color ControleAceso = Color.FromArgb(54, 62, 84);
        public static readonly Color Borda = Color.FromArgb(46, 53, 72);
        public static readonly Color Destaque = Color.FromArgb(108, 140, 255);
        public static readonly Color Violeta = Color.FromArgb(155, 108, 255);
        public static readonly Color Texto = Color.FromArgb(236, 238, 244);
        public static readonly Color Apagado = Color.FromArgb(141, 148, 168);
        public static readonly Color Bom = Color.FromArgb(126, 214, 150);
        public static readonly Color Atencao = Color.FromArgb(242, 179, 92);
        public static readonly Color Ruim = Color.FromArgb(229, 99, 107);

        private static readonly Dictionary<string, Font> fontes = new Dictionary<string, Font>();

        /// <param name="tamanho">Em pontos da tela do launcher, antes da escala do Windows.</param>
        public static Font Fonte(float tamanho, bool forte)
        {
            string chave = tamanho + (forte ? "f" : "n");
            Font fonte;
            if (!fontes.TryGetValue(chave, out fonte))
            {
                fonte = new Font(forte ? "Segoe UI Semibold" : "Segoe UI", tamanho, GraphicsUnit.Pixel);
                fontes[chave] = fonte;
            }
            return fonte;
        }

        public static void Preparar(Graphics g, float escala)
        {
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.PixelOffsetMode = PixelOffsetMode.HighQuality;
            g.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;
            g.ScaleTransform(escala, escala);
        }

        public static GraphicsPath Arredondado(RectangleF r, float raio)
        {
            GraphicsPath caminho = new GraphicsPath();
            float d = raio * 2;
            caminho.AddArc(r.X, r.Y, d, d, 180, 90);
            caminho.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            caminho.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            caminho.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            caminho.CloseFigure();
            return caminho;
        }

        public static void Caixa(Graphics g, RectangleF r, float raio, Color cor)
        {
            using (GraphicsPath caminho = Arredondado(r, raio))
            using (SolidBrush tinta = new SolidBrush(cor))
            {
                g.FillPath(tinta, caminho);
            }
        }

        public static void Contorno(Graphics g, RectangleF r, float raio, Color cor)
        {
            using (GraphicsPath caminho = Arredondado(r, raio))
            using (Pen traco = new Pen(cor, 1))
            {
                g.DrawPath(traco, caminho);
            }
        }

        /// <summary>Um cartão: superfície discreta com borda fina.</summary>
        public static void Cartao(Graphics g, RectangleF r)
        {
            Caixa(g, r, 12, Superficie);
            Contorno(g, r, 12, Color.FromArgb(150, Borda));
        }

        public static void Brilho(Graphics g, float x, float y, float raio, Color cor, int forca)
        {
            using (GraphicsPath circulo = new GraphicsPath())
            {
                circulo.AddEllipse(x - raio, y - raio, raio * 2, raio * 2);
                using (PathGradientBrush tinta = new PathGradientBrush(circulo))
                {
                    tinta.CenterColor = Color.FromArgb(forca, cor);
                    tinta.SurroundColors = new[] { Color.FromArgb(0, cor) };
                    g.FillPath(tinta, circulo);
                }
            }
        }

        public static void Escrever(Graphics g, string texto, float tamanho, bool forte, Color cor, float x, float y)
        {
            using (SolidBrush tinta = new SolidBrush(cor))
            {
                g.DrawString(texto, Fonte(tamanho, forte), tinta, x, y, StringFormat.GenericTypographic);
            }
        }

        /// <summary>Escreve dentro de um retângulo, quebrando linhas e cortando só se não couber.</summary>
        public static void Bloco(Graphics g, string texto, float tamanho, bool forte, Color cor, RectangleF r,
            StringAlignment horizontal, StringAlignment vertical)
        {
            using (SolidBrush tinta = new SolidBrush(cor))
            using (StringFormat formato = new StringFormat())
            {
                formato.Alignment = horizontal;
                formato.LineAlignment = vertical;
                formato.Trimming = StringTrimming.EllipsisWord;
                formato.FormatFlags = StringFormatFlags.LineLimit;
                g.DrawString(texto, Fonte(tamanho, forte), tinta, r, formato);
            }
        }

        public static float Largura(Graphics g, string texto, float tamanho, bool forte)
        {
            return g.MeasureString(texto, Fonte(tamanho, forte), PointF.Empty, StringFormat.GenericTypographic).Width;
        }

        public static float Altura(Graphics g, string texto, float tamanho, float largura)
        {
            return g.MeasureString(texto, Fonte(tamanho, false), (int)largura).Height;
        }

        /// <summary>O símbolo do client: a metade colorida sobre o disco escuro.</summary>
        public static void Simbolo(Graphics g, float x, float y, float raio, Color clara, Color escura)
        {
            using (SolidBrush fundo = new SolidBrush(escura))
            {
                g.FillEllipse(fundo, x - raio, y - raio, raio * 2, raio * 2);
            }
            using (GraphicsPath forma = new GraphicsPath(FillMode.Winding))
            using (SolidBrush tinta = new SolidBrush(clara))
            {
                // O contorno em S: meia volta de fora, depois as duas meias voltas pequenas.
                forma.AddArc(x - raio, y - raio, raio * 2, raio * 2, 90, 180);
                forma.AddArc(x - raio / 2, y - raio, raio, raio, 270, 180);
                forma.AddArc(x - raio / 2, y, raio, raio, 270, -180);
                forma.CloseFigure();
                g.FillPath(tinta, forma);
                float ponto = raio * 0.17F;
                g.FillEllipse(tinta, x - ponto, y + raio / 2 - ponto, ponto * 2, ponto * 2);
                using (SolidBrush furo = new SolidBrush(escura))
                {
                    g.FillEllipse(furo, x - ponto, y - raio / 2 - ponto, ponto * 2, ponto * 2);
                }
            }
        }

        /// <summary>O ícone gravado na instância nova do Prism.</summary>
        public static byte[] Icone()
        {
            using (Bitmap imagem = new Bitmap(128, 128, PixelFormat.Format32bppArgb))
            {
                using (Graphics g = Graphics.FromImage(imagem))
                {
                    Preparar(g, 1);
                    Simbolo(g, 64, 64, 60, Destaque, Color.FromArgb(21, 24, 39));
                }
                using (MemoryStream saida = new MemoryStream())
                {
                    imagem.Save(saida, ImageFormat.Png);
                    return saida.ToArray();
                }
            }
        }
    }

    /// <summary>O menu de escolha da instância, escuro como o resto.</summary>
    public sealed class CoresDoMenu : ProfessionalColorTable
    {
        public override Color ToolStripDropDownBackground
        {
            get { return Desenho.Controle; }
        }

        public override Color ImageMarginGradientBegin
        {
            get { return Desenho.Controle; }
        }

        public override Color ImageMarginGradientMiddle
        {
            get { return Desenho.Controle; }
        }

        public override Color ImageMarginGradientEnd
        {
            get { return Desenho.Controle; }
        }

        public override Color MenuItemSelected
        {
            get { return Desenho.ControleAceso; }
        }

        public override Color MenuItemBorder
        {
            get { return Desenho.Destaque; }
        }

        public override Color MenuBorder
        {
            get { return Desenho.Borda; }
        }
    }
}
