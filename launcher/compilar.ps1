# Gera launcher/saida/YinClient-Launcher.exe com o compilador C# que já vem no Windows.
$here = $PSScriptRoot
$root = Split-Path $here
$csc = Join-Path $env:WINDIR "Microsoft.NET\Framework64\v4.0.30319\csc.exe"
New-Item -ItemType Directory -Force (Join-Path $here "saida") | Out-Null
& $csc /nologo /target:winexe /codepage:65001 /optimize+ `
    "/out:$(Join-Path $here 'saida\YinClient-Launcher.exe')" `
    "/win32icon:$(Join-Path $root 'instalador\icone.ico')" `
    /reference:System.dll /reference:System.Core.dll /reference:System.Drawing.dll `
    /reference:System.Windows.Forms.dll /reference:System.Web.Extensions.dll `
    (Join-Path $root "instalador\Instalacao.cs") (Join-Path $root "instalador\Prism.cs") `
    (Join-Path $here "Nucleo.cs") (Join-Path $here "Edicao.cs") (Join-Path $here "Extras.cs") (Join-Path $here "Desenho.cs") `
    (Join-Path $here "Tela.cs") (Join-Path $here "Pintura.cs")
exit $LASTEXITCODE
