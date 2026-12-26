# Yin Client para versões novas

Edição em **Fabric** para as versões recentes do Minecraft, separada do client 1.8.9.

| Minecraft | Java | Pasta |
| --- | --- | --- |
| 26.4 | 25 | `mc-26.4` |
| 26.1 | 25 | `mc-26.1` |
| 1.21.11 | 21 | `mc-1.21.11` |
| 1.21.10 | 21 | `mc-1.21.10` |
| 1.21.9 | 21 | `mc-1.21.9` (mesmos arquivos da 1.21.10) |
| 1.21.8 | 21 | `mc-1.21.8` |
| 1.21.7 | 21 | `mc-1.21.7` (mesmos arquivos da 1.21.8) |
| 1.21.6 | 21 | `mc-1.21.6` (mesmos arquivos da 1.21.8) |
| 1.21.4 | 21 | `mc-1.21.4` (mesmos arquivos da 1.21.1) |
| 1.21.1 | 21 | `mc-1.21.1` |
| 1.21 | 21 | `mc-1.21` (mesmos arquivos da 1.21.1) |
| 1.20.4 | 17 | `mc-1.20.4` |
| 1.20.1 | 17 | `mc-1.20.1` |

## Recursos

- Menu de mods no `Shift` direito, dentro de um mundo ou servidor, no estilo do client 1.8.9: abas por categoria no alto, busca, filtro "Ativos", cartões em duas colunas com chave de ligar e as opções ao lado, mais Cosméticos, Perfis e Aparência.
- Editor de HUD: arraste os elementos (alinham sozinhos; com `Shift`, `Ctrl` ou `Alt` o movimento é livre), puxe a
  alça do canto ou use a roda do mouse para mudar o tamanho, ajuste com as setas (`Shift` + setas anda 10 px) e
  escolha vários de uma vez com `Ctrl` + clique ou arrastando uma caixa no vazio.
- Desempenho: **FPS Boost** (ajustes gráficos desfeitos ao desligar, sem mexer no que você salvou nas opções),
  **Entity Culling**, **Particle Limiter**, **Render Distance Limiter** e **Chunk Animator** (pedaços novos sobem em vez de piscar).
- PvP: Keystrokes, CPS, **ToggleSneak / Sprint** (corre e agacha sem segurar as teclas; `V` pausa), Ping,
  **ArmorStatus**, **PotionStatus** (com os ícones dos efeitos), **Combo Counter**, **Health Tags** (corações ao lado
  do nome sobre a cabeça e aviso de vida ao bater),
  **Reach Display** e **Crosshair** (cinco formatos, com cor, tamanho e contorno; também esconde o indicador de
  ataque do jogo), **Hitboxes** (escondidas pelo que estiver na frente), **Block Overlay**, **Hurt Cam**,
  **Scoreboard** e **Bossbar** (movem, redimensionam ou ocultam o placar e as barras de chefe).
- Visuais: **Zoom** (segure `C`; a roda do mouse ajusta), **Fullbright** e **Freelook** (segure `Alt` esquerdo).
  As teclas do Zoom e do Freelook podem ser trocadas no menu. Alguns servidores proíbem o Freelook.
  **FOV Changer**, **Time Changer** e **Weather Changer** mudam o campo de visão, o horário e o clima só na
  sua tela. A espessura das linhas de Hitboxes e Block Overlay só pode ser ajustada na 1.21.11, na 26.1 e na 26.4.
- FPS, Coordenadas, Bússola, Bioma, Informações do mundo (dia, horário, dificuldade), Velocidade do voo, Endereço do servidor e Tempo de sessão.
- Nick Display (seu nome em terceira pessoa), Minimal View Bobbing (a câmera não balança, a mão sim) e Clear Water (sem a textura azul debaixo d'água; a névoa continua a do jogo).
- Cooldowns (recarga da pérola do Ender), Mouse Strokes (modelos Moderno, Clássico, Retrô, Setas e Minimalista, rastro, botões, CPS e velocidade do giro), Smart Animations (água, lava e fogo atualizam menos), Chat Background (cor, transparência ou nenhum fundo nas linhas do chat) e Clear Glass (vidro só com a moldura; recarrega as texturas ao ligar e desligar).
- Utilidades: **AutoGG** (manda `gg` quando o servidor anuncia o fim da partida), **AutoText** (cinco mensagens
  ou comandos por atalho), **Nick Hider** (troca o seu nick e, se quiser, o dos outros no que aparece na tela),
  **Discord RPC**, **Spotify Integration** (Windows) e **Screenshot Uploader** (prévia, botões no chat e a tela
  de capturas no `F4`; copiar a imagem não funciona no macOS). Um link só é gerado depois de você confirmar:
  a imagem vai para o catbox.moe e quem tiver o link consegue vê-la.
- **Minimap**, **Waypoints** (`/wp add Nome`), **Pack Display**, **Auto Respawn**, **Item Physics**, **Glint Colorizer**, **Motion Blur**,
  **Old Animations** (menos na 26.4), **CPS Limiter**, **AutoTip**, **AutoWho**, **AutoFriend** e **QuickPlay**.
- Textos e teclas são trocados no próprio menu: clique na opção e digite (`Ctrl+V` cola) ou aperte a tecla.
- **Tela inicial do Yin** (ligada por padrão, em **Aparência**): paisagem de fundo, marca no centro, Singleplayer, Multiplayer, Yin Mods, Opções,
  Idioma, Sair e links das redes. Desligue a opção para voltar à tela inicial do Minecraft.
- **Tab Editor** (ligado por padrão; o cargo e o texto da equipe também aparecem escritos antes do nome sobre a cabeça): ícone ao lado do nick na lista do Tab (e, se quiser, o ping em números) com o cargo da equipe, o X de quem perdeu o
  acesso aos cosméticos e o selo de quem usa o Yin Client (cor e exibição ajustáveis).
- **Skins** para contas offline (módulo Skins): clique na conta na tela inicial, ou escolha uma tecla no módulo, e use um
  PNG da pasta `config/yinclient/skins`, copie a skin de um nick original ou troque o formato dos braços. Quem usa o
  Yin Client pode compartilhar a própria skin e ver a dos outros, se os dois lados quiserem. Contas originais nunca
  têm a skin trocada.
- **Cosmetics**: capas, asas, acessórios na cabeça e no rosto, itens no corpo e auras no seu personagem, com cores e
  efeitos. Abra a tela **Cosméticos** (link na tela inicial): o personagem gira na prévia (ou fica de frente ou de costas)
  e você troca item, estilo (Realista ou Pixel), cor, efeito de cor (fixa, pulsar ou duas cores) e tamanho de cada lugar, veste
  **Conjuntos prontos**, sorteia um visual ou tira tudo. Os cosméticos aparecem em você, na visão em terceira pessoa.
- **Perfis prontos** no menu: PvP, BedWars, Desempenho, Sobrevivência e Minimalista. O perfil **Padrão**
  continua guardado, e a criação de um perfil não mexe em AutoGG, AutoText, Discord, Spotify e Nick Hider.
- Tudo é salvo sozinho em `config/yinclient/`.

Os módulos vêm desligados (menos o Screenshot Uploader): ligue os que quiser no menu.

Diferenças em relação ao client 1.8.9: o Clear Water não mexe na névoa debaixo d'água, a capa com imagem própria fica menos nítida e o Old Animations falta na 26.4.

## Instalar

O **launcher do Yin** faz tudo: escolha a versão, crie a instância e jogue. Os arquivos destas versões entram
nas publicações junto com os do client 1.8.9.

O launcher também deixa essas versões mais leves; dá para desligar em **Configurações**.

Para instalar à mão:

1. Crie uma instância da versão desejada com **Fabric Loader**.
2. Coloque na pasta `mods` o **Fabric API** da mesma versão e o `yinclient-fabric-<versão do jogo>-<versão>.jar`.

## Compilar

Com o JDK 25 no `JAVA_HOME`:

```powershell
.\gradlew.bat build
```

Cada arquivo fica em `mc-<versão>/build/libs/`.

## Organização

- `comum/` tem os módulos, o menu, o editor de HUD e o perfil. Só `game/` e `mixin/` tocam no jogo, e apenas no
  que é igual em todas as versões; `java-1x/` serve às anteriores à 26, e as demais
  pastas `java-*` às versões que desenham, leem o placar ou tratam o texto e o chat do mesmo jeito.
- Cada pasta `mc-<versão>` só faz a ligação com o jogo.
