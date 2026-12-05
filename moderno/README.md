# Yin Client para versões novas

Edição em **Fabric** para as versões recentes do Minecraft, separada do client 1.8.9.

| Minecraft | Java | Pasta |
| --- | --- | --- |
| 26.3 | 25 | `mc-26.3` |
| 1.21.11 | 21 | `mc-1.21.11` |
| 1.21.10 | 21 | `mc-1.21.10` |
| 1.21.8 | 21 | `mc-1.21.8` |
| 1.21.4 | 21 | `mc-1.21.4` (mesmos arquivos da 1.21.1) |
| 1.21.1 | 21 | `mc-1.21.1` |
| 1.20.4 | 17 | `mc-1.20.4` |
| 1.20.1 | 17 | `mc-1.20.1` |

## Recursos

- Menu de mods no `Shift` direito, dentro de um mundo ou servidor.
- Editor de HUD: arraste os elementos e use a roda do mouse para mudar o tamanho.
- FPS, Keystrokes, CPS, Toggle Sprint, Ping, Coordenadas, Bússola, Endereço do servidor e Tempo de sessão.
- Perfil salvo sozinho em `config/yinclient/perfil.json`.

Os módulos vêm desligados: ligue os que quiser no menu.

Esta edição ainda está no começo: cosméticos, skins, equipe e os demais módulos do client 1.8.9 não estão nela.

## Instalar

O **launcher do Yin** faz tudo: escolha a versão, crie a instância e jogue. Os arquivos destas versões entram
nas publicações junto com os do client 1.8.9.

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

- `comum/` tem os módulos, o menu, o editor de HUD e o perfil, sem depender de uma versão do jogo.
- Cada pasta `mc-<versão>` só faz a ligação com o jogo.
