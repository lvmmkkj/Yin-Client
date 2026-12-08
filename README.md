# Yin Client

Client para **Minecraft Java Edition 1.8.9** (Forge), em português, com menu próprio, HUD editável, perfis e
cosméticos.

**Site:** [lvmmkkj.github.io/Yin-Client](https://lvmmkkj.github.io/Yin-Client/)

> **English:** Yin Client is a client mod for Minecraft: Java Edition 1.8.9 (Forge) with HUD elements, visual and
> performance options, settings profiles and cosmetics.

> **Contas:** quer jogar com a sua **conta original**? Abra o jogo por um launcher em que você já entrou com a
> conta Microsoft, como o Minecraft Launcher oficial ou o PrismLauncher: o client usa essa conta, com o seu
> nick e a sua skin, em qualquer servidor. O que ainda aguarda liberação é o login Microsoft **dentro** do
> client; até lá, o seletor de contas da tela inicial entra apenas com **nomes offline**.

![Tela inicial](docs/inicio.png)

| Menu de mods | Cosméticos |
| --- | --- |
| ![Menu de mods](docs/menu.png) | ![Cosméticos](docs/cosmeticos.png) |

![HUD no jogo](docs/hud.png)

## Recursos

- **Tela inicial animada** com acesso direto aos cosméticos, e botão em destaque no menu de pausa.
- **Seletor de contas** na tela inicial com nomes offline.
- **Troca de skin** para contas offline, ao lado do seletor: copie a de um nick original ou escolha um PNG seu,
  com braços largos ou finos.
- **Skins entre usuários do client** em servidores offline: mostrar a sua e ver as dos outros são opções
  separadas, desligadas de início. No chat: `/skinver`, `/skinocultar nick` e `/skindenunciar nick`.
- **`/yin`** no chat lista os comandos do client disponíveis para você.
- **Perfis prontos para jogar:** PvP, BedWars, Desempenho, Sobrevivência e Minimalista.
- **Menu de mods** com categorias, busca instantânea e opções por módulo.
- **HUD Editor**: arraste, redimensione, alinhe e personalize cada elemento.
- **Perfis** com salvamento automático, backup, exportação e importação.
- **Cosméticos**: capas, asas, acessórios e auras, com conjuntos prontos, sorteio, efeitos de cor, tamanho
  e movimento ajustáveis, nos estilos Realista ou Pixel, e opção de esconder a capa da Mojang.
- **Capa com imagem própria**: escolha uma imagem do computador pelo menu (veja as regras abaixo).
- **Mouse Strokes** em cinco modelos: Moderno, Clássico, Retrô, Setas e Minimalista.
- **Discord Rich Presence** personalizável e **Spotify Tracker**.
- **Capturas de tela** com copiar, abrir, excluir e gerar link.
- **Tab** com ícones ao lado do nick e ping em números.
- **Aparência**: temas, cores, transparência e cantos.

## Módulos

| Categoria | Módulos |
| --- | --- |
| Desempenho | FPS Boost, FPS Display, Entity Culling, Smart Animations, Particle Limiter, Render Distance Limiter |
| PvP | ToggleSneak / Sprint, Keystrokes, Mouse Strokes, CPS Counter, ArmorStatus, PotionStatus, Ping Display, Reach Display, Combo Counter, Hitboxes, Hurt Cam, Block Overlay, Crosshair, Bossbar, Scoreboard, Cooldowns, Tab Editor |
| Visuais | Fullbright, Zoom, FOV Changer, Time Changer, Weather Changer, Clear Water, Clear Glass, Minimal View Bobbing, Health Tags, Nick Display, Chat Background, Freelook |
| Utilidades | Coordinates, Biome Display, Direction HUD, Server Address, Session Timer, World Info, AutoGG, AutoText, Nick Hider, Flight Speed, Screenshot Uploader, Discord RPC, Spotify Integration |

## Instalação

### Com o launcher (PrismLauncher)

Baixe o [YinClient-Launcher.exe](https://github.com/lvmmkkj/Yin-Client/releases/latest/download/YinClient-Launcher.exe)
e abra. Escolha a versão do Minecraft; o botão principal instala o PrismLauncher (se faltar), cria a instância
dela (Forge na 1.8.9, Fabric com Fabric API nas novas), coloca o client e abre o jogo. Entre com a sua conta
Microsoft dentro do PrismLauncher.

### Com o instalador

1. Instale o **Forge 11.15.1.2318** para Minecraft 1.8.9.
2. Baixe o [YinClient-Instalador.exe](https://github.com/lvmmkkj/Yin-Client/releases/latest/download/YinClient-Instalador.exe),
   abra e clique em **Instalar**.
3. No Minecraft Launcher, escolha o perfil **Yin Client**. Em outros launchers, escolha o Forge 1.8.9.

No **PrismLauncher**, crie uma instância 1.8.9 com Forge e escolha **Instância do PrismLauncher** no instalador.

O instalador não é assinado, então o Windows pode mostrar o aviso do SmartScreen: **Mais informações →
Executar assim mesmo**. Para instalar à mão, coloque o `yinclient-<versão>.jar` da
[página de versões](https://github.com/lvmmkkj/Yin-Client/releases) na pasta `mods`.

O client **se atualiza sozinho**: baixa a versão nova ao abrir e faz a troca quando o jogo fecha. Dá para
desligar em **Aparência**.

## Versões novas do Minecraft

Há uma edição em Fabric, ainda no começo, para a **26.1**, **1.21.11**, **1.21.10**, **1.21.8**, **1.21.4**,
**1.21.1**, **1.20.4** e **1.20.1**, com módulos de desempenho próprios: veja
[moderno/](moderno/README.md).

## Como usar

| Ação | Atalho padrão |
| --- | --- |
| Abrir o menu de mods | `Shift` direito |
| ToggleSneak / Sprint | `V` |
| Fullbright | `G` |
| Zoom (com o módulo ligado) | `C` |
| Capturas de tela | `F4` |
| Freelook | `Alt` esquerdo |

- No **HUD Editor**, um clique mostra a barra rápida do elemento; o botão direito ou **Opções** abre o painel.
- A roda do mouse muda a escala; `Ctrl`, `Shift` ou `Alt` movem sem alinhamento; **Organizar**
  distribui os elementos ligados conforme o tamanho da tela.
- Alguns servidores restringem recursos como o Freelook: confira as regras de onde você joga.

## Regras das capas com imagem

Imagens vulgares, pornográficas, violentas, de ódio ou que exponham alguém são proibidas. Quem agir de má-fé
**perde para sempre o acesso a todos os cosméticos** e passa a aparecer com um ícone de **X** ao lado do nick.
Por enquanto a imagem da capa aparece só na sua tela.

As mesmas regras valem para as skins compartilhadas. A equipe pode removê-las e bloquear quem abusar. O nick
fica com quem o registrar primeiro, preso a uma chave guardada no computador; nicks de contas originais não
podem ser registrados.

## Privacidade

- Nas versões novas, o launcher baixa do [Modrinth](https://modrinth.com) os mods de desempenho Sodium,
  Lithium, FerriteCore e ImmediatelyFast, em versões fixadas e conferidas. Dá para desligar em
  **Configurações**.
- O launcher consulta o GitHub para saber das versões e das novidades. Se você pedir para instalar o
  PrismLauncher, ele baixa o instalador oficial do GitHub daquele projeto. Ele não lê nem guarda contas.
- Ao abrir, o client pergunta ao GitHub qual é a versão mais recente e, se houver uma nova, baixa o arquivo e
  confere a assinatura dele antes de usar.
- O client consulta um arquivo público deste repositório; nada sobre você é enviado nesse pedido além do
  necessário para acessar a página.
- Ao abrir, o client se conecta ao servidor do Yin Client (hospedado na Discloud), que recebe o seu endereço de
  internet como qualquer site. Ele informa quem da equipe está online.
- Com o **Tab Editor** ligado e **Mostrar meu ícone aos outros** ativado, o client também envia o seu nick e o
  confirma na Mojang, para o ícone aparecer a outros usuários. Desligue a opção para não aparecer.
- A imagem da sua capa é lida no seu computador e não é enviada a lugar nenhum.
- Ao copiar a skin de um nick, o nick digitado é consultado nos serviços públicos da Mojang. Os arquivos da
  sua pasta de skins não são enviados, a não ser que você ligue o compartilhamento.
- Com **Mostrar minha skin** ligado, o servidor do Yin Client recebe e guarda o seu nick e a imagem da skin em
  uso, e consulta o nick na Mojang. Desligar apaga a imagem; o nick continua registrado para você.
- Com **Ver skins dos outros** ligado, o client envia a esse servidor os nicks dos jogadores offline da partida,
  para saber quais têm skin.
- No seletor de contas, a senha é digitada só no site da Microsoft, e o acesso dura até o jogo fechar. Em disco
  ficam apenas os nomes offline.
- **Gerar link** de uma captura pede confirmação e envia a imagem ao [catbox.moe](https://catbox.moe): quem tiver o
  link consegue ver, e o envio não pode ser apagado.
- **Discord RPC** vem desligado; o endereço do servidor só aparece se você permitir.
- **Spotify Integration** lê apenas o título da janela do Spotify no Windows, sem login.

## Problemas comuns

| Sintoma | O que fazer |
| --- | --- |
| O jogo não abre | Use Java 8; Forge 1.8.9 não roda em Java mais novo |
| Teclado sem `Shift` direito | Abra o menu pelo botão de pausa e troque a tecla em **Aparência** |
| O Discord não mostra a atividade | Ligue o módulo e ative o compartilhamento de atividade no Discord |
| O Discord mostra um dado com `?` | É a detecção de jogos do próprio Discord: remova a entrada em **Configurações → Jogos registrados** |
| "O aplicativo ainda não foi liberado" no login Microsoft | A liberação do acesso ao Minecraft ainda está em análise |
| Servidor recusa a conta offline | O servidor exige conta original: volte para a conta do launcher em **Contas** |
| A minha capa não aparece na lista | Use **Escolher imagem...**; se for colocar direto na pasta, só PNG ou JPG de até 20 MB aparecem |
| Pouco FPS | Use o perfil pronto **Desempenho** |
| Um mapa baixado fecha o mundo ao abrir | Mapas de versões mais novas que a 1.8.9 não são compatíveis |
| Um módulo desligou sozinho | Ele falhou e foi desativado; o motivo está em `logs/latest.log` |

## Compilar

Com o JDK 17 no `JAVA_HOME` e o JDK 8 instalado:

```powershell
.\gradlew.bat build
```

O arquivo fica em `build/libs/`.

## Redes do desenvolvedor

[GitHub](https://github.com/lvmmkkj) · [Instagram](https://www.instagram.com/l.vmmkkj) ·
[TikTok](https://www.tiktok.com/@lucas.vmm) · [X](https://x.com/yngskkj)

---

Projeto independente, sem vínculo com a Mojang ou a Microsoft. Base de build adaptada de
[nea89o/Forge1.8.9Template](https://github.com/nea89o/Forge1.8.9Template).
