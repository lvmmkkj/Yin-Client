# Gera instalador/saida/YinClient-Instalador.exe com o compilador C# que já vem no Windows.
$here = $PSScriptRoot
$csc = Join-Path $env:WINDIR "Microsoft.NET\Framework64\v4.0.30319\csc.exe"
New-Item -ItemType Directory -Force (Join-Path $here "saida") | Out-Null
& $csc /nologo /target:winexe /codepage:65001 /optimize+ `
    "/out:$(Join-Path $here 'saida\YinClient-Instalador.exe')" `
    "/win32icon:$(Join-Path $here 'icone.ico')" `
    /reference:System.dll /reference:System.Core.dll /reference:System.Drawing.dll `
    /reference:System.Windows.Forms.dll /reference:System.Web.Extensions.dll `
    (Join-Path $here "Instalacao.cs") (Join-Path $here "Prism.cs") (Join-Path $here "Janela.cs") (Join-Path $here "Icones.cs")
exit $LASTEXITCODE
