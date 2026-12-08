using System.Drawing;
using System.Drawing.Drawing2D;

namespace YinInstalador
{
    /// <summary>Ícones desenhados na hora, para o instalador continuar sendo um arquivo só.</summary>
    internal static class Icones
    {
        public static Bitmap Simbolo(int lado, Color cor)
        {
            Bitmap imagem = new Bitmap(lado, lado);
            using (Graphics g = Graphics.FromImage(imagem))
            using (GraphicsPath forma = new GraphicsPath())
            using (Brush tinta = new SolidBrush(cor))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.ScaleTransform(lado / 256F, lado / 256F);
                forma.AddArc(8, 8, 240, 240, -90, 180);
                forma.AddArc(68, 128, 120, 120, 90, -180);
                forma.AddArc(68, 8, 120, 120, 90, 180);
                forma.CloseFigure();
                forma.AddEllipse(108.8F, 48.8F, 38.4F, 38.4F);
                g.FillPath(tinta, forma);
            }
            return imagem;
        }

        public static Bitmap Perfil(Color cor)
        {
            return Desenhar(cor, delegate(Graphics g, Pen traco)
            {
                g.DrawEllipse(traco, 5, 1, 6, 6);
                g.DrawArc(traco, 2, 9, 12, 11, 180, 180);
            });
        }

        public static Bitmap Pasta(Color cor)
        {
            return Desenhar(cor, delegate(Graphics g, Pen traco)
            {
                g.DrawPolygon(traco, new Point[]
                {
                    new Point(1, 3), new Point(6, 3), new Point(8, 5), new Point(15, 5),
                    new Point(15, 13), new Point(1, 13)
                });
            });
        }

        public static Bitmap Cubo(Color cor)
        {
            return Desenhar(cor, delegate(Graphics g, Pen traco)
            {
                g.DrawPolygon(traco, new Point[]
                {
                    new Point(8, 1), new Point(14, 4), new Point(14, 12), new Point(8, 15),
                    new Point(2, 12), new Point(2, 4)
                });
                g.DrawLines(traco, new Point[] { new Point(2, 4), new Point(8, 7), new Point(14, 4) });
                g.DrawLine(traco, 8, 7, 8, 15);
            });
        }

        public static Bitmap Baixar(Color cor)
        {
            return Desenhar(cor, delegate(Graphics g, Pen traco)
            {
                g.DrawLine(traco, 8, 2, 8, 10);
                g.DrawLines(traco, new Point[] { new Point(4, 7), new Point(8, 11), new Point(12, 7) });
                g.DrawLine(traco, 3, 14, 13, 14);
            });
        }

        private delegate void Tracado(Graphics g, Pen traco);

        private static Bitmap Desenhar(Color cor, Tracado tracado)
        {
            Bitmap imagem = new Bitmap(18, 16);
            using (Graphics g = Graphics.FromImage(imagem))
            using (Pen traco = new Pen(cor, 1.6F))
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                traco.LineJoin = LineJoin.Round;
                tracado(g, traco);
            }
            return imagem;
        }
    }
}
