# Yin Client

Client para **Minecraft Java Edition 1.8.9** (Forge), em português, com menu próprio, HUD editável, perfis e
cosméticos.

> **English:** Yin Client is a client mod for Minecraft: Java Edition 1.8.9 (Forge) with HUD elements, visual and
> performance options, settings profiles and cosmetics.

![Tela inicial](docs/inicio.png)

| Menu de mods | Cosméticos |
| --- | --- |
| ![Menu de mods](docs/menu.png) | ![Cosméticos](docs/cosmeticos.png) |

![HUD no jogo](docs/hud.png)

## Recursos

- **Tela inicial animada** e botão **Yin Client** no menu de pausa.
- **Menu de mods** com categorias, busca instantânea e opções por módulo.
- **HUD Editor**: arraste, redimensione, alinhe e personalize cada elemento.
- **Perfis** com salvamento automático, backup, exportação e importação.
- **Cosméticos**: capas, asas, acessórios e auras, com prévia em tamanho grande.
- **Discord Rich Presence** personalizável e **Spotify Tracker**.
- **Capturas de tela** com copiar, abrir, excluir e gerar link.
- **Tab** com o ícone de quem usa o client e ping em números.
- **Aparência**: temas, cores, transparência e cantos.
- **Etiquetas da equipe** verificadas pelo próprio client.

## Módulos

| Categoria | Módulos |
| --- | --- |
| Desempenho | FPS Boost, Particle Limiter, Render Distance Limiter |
| PvP | ToggleSneak / Sprint, Keystrokes, Mouse Strokes, CPS Counter, ArmorStatus, PotionStatus, Ping Display, Reach Display, Combo Counter, Hitboxes, Hurt Cam, Block Overlay, Crosshair, Bossbar, Scoreboard, Cooldowns, Tab Editor |
| Visuais | Fullbright, Zoom, FOV Changer, Time Changer, Weather Changer, Clear Water, Clear Glass, Minimal View Bobbing, Health Tags, Nick Display, Chat Background, Freelook |
| Utilidades | Coordinates, Biome Display, Direction HUD, Server Address, Session Timer, World Info, AutoGG, AutoText, Nick Hider, Flight Speed, Screenshot Uploader, Discord RPC, Spotify Integration |

## Instalação

1. Instale o **Forge 11.15.1.2318** para Minecraft 1.8.9 (Java 8).
2. Coloque o arquivo `yinclient-<versão>.jar` na pasta `mods`.
3. Abra o jogo.

## Como usar

| Ação | Atalho padrão |
| --- | --- |
| Abrir o menu de mods | `Shift` direito |
| ToggleSneak / Sprint | `V` |
| Fullbright | `G` |
| Zoom (com o módulo ligado) | `C` |
| Capturas de tela | `F4` |
| Freelook | `Alt` esquerdo |

- No **HUD Editor**, a roda do mouse muda a escala; `Ctrl`, `Shift` ou `Alt` movem sem alinhamento; **Organizar**
  devolve os elementos às posições de fábrica.
- Alguns servidores restringem recursos como o Freelook: confira as regras de onde você joga.

## Privacidade

- **Gerar link** de uma captura pede confirmação e envia a imagem ao [catbox.moe](https://catbox.moe): quem tiver o
  link consegue ver, e o envio não pode ser apagado.
- **Discord RPC** vem desligado; o endereço do servidor só aparece se você permitir.
- **Spotify Integration** lê apenas o título da janela do Spotify no Windows, sem login.
- O **ícone no Tab** para outros usuários depende do servidor do client; quando configurado, seu nick é enviado a
  ele e confirmado na Mojang. A opção pode ser desligada no Tab Editor.

## Problemas comuns

| Sintoma | O que fazer |
| --- | --- |
| O jogo não abre | Use Java 8; Forge 1.8.9 não roda em Java mais novo |
| Teclado sem `Shift` direito | Abra o menu pelo botão de pausa e troque a tecla em **Aparência** |
| O Discord não mostra a atividade | Ligue o módulo e ative o compartilhamento de atividade no Discord |
| Um mapa baixado fecha o mundo ao abrir | Mapas de versões mais novas que a 1.8.9 não são compatíveis |
| Um módulo desligou sozinho | Ele falhou e foi desativado; o motivo está em `logs/latest.log` |

## Compilar

Com o JDK 17 no `JAVA_HOME` e o JDK 8 instalado:

```powershell
.\gradlew.bat build
```

O arquivo fica em `build/libs/`.

---

Projeto independente, sem vínculo com a Mojang ou a Microsoft. Base de build adaptada de
[nea89o/Forge1.8.9Template](https://github.com/nea89o/Forge1.8.9Template).
