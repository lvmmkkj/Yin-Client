package com.yinclient.moderno.ui;

import java.util.HashMap;
import java.util.Map;

/** Uma frase curta sobre cada módulo, mostrada no layout em lista. */
final class ModuleInfo {

    private static final Map<String, String> TEXTS = new HashMap<>();

    static {
        TEXTS.put("FPS Display", "Mostra os quadros por segundo na tela.");
        TEXTS.put("FPS Boost", "Ajusta opções do jogo para ganhar FPS.");
        TEXTS.put("Smart Animations", "Pausa animações fora da vista.");
        TEXTS.put("Entity Culling", "Não desenha entidades escondidas atrás de paredes.");
        TEXTS.put("Particle Limiter", "Limita a quantidade de partículas.");
        TEXTS.put("Item Physics", "Itens caídos ficam deitados no chão.");
        TEXTS.put("Chunk Animator", "Pedaços novos sobem em vez de piscar na tela.");
        TEXTS.put("Glint Colorizer", "Muda a cor do brilho dos itens encantados.");
        TEXTS.put("Motion Blur", "Deixa um rastro leve no movimento.");
        TEXTS.put("CPS Limiter", "Ignora cliques acima do limite.");
        TEXTS.put("Old Animations", "Balanço da mão do 1.7 ao bloquear, comer ou mirar.");
        TEXTS.put("Render Distance Limiter", "Reduz a distância de renderização.");
        TEXTS.put("Keystrokes", "Mostra as teclas de movimento apertadas.");
        TEXTS.put("CPS Counter", "Mostra os cliques por segundo.");
        TEXTS.put("ToggleSneak / Sprint", "Corre e agacha sem segurar as teclas.");
        TEXTS.put("Ping Display", "Mostra o ping até o servidor.");
        TEXTS.put("ArmorStatus", "Mostra a durabilidade da armadura.");
        TEXTS.put("PotionStatus", "Mostra o tempo restante das poções.");
        TEXTS.put("Combo Counter", "Conta os golpes seguidos.");
        TEXTS.put("Reach Display", "Mostra a distância do último golpe.");
        TEXTS.put("Cooldowns", "Mostra o tempo de recarga dos itens.");
        TEXTS.put("Mouse Strokes", "Mostra os cliques do mouse.");
        TEXTS.put("Crosshair", "Troca a mira do centro da tela.");
        TEXTS.put("Health Tags", "Vida e absorção sobre a cabeça ou ao bater.");
        TEXTS.put("Hitboxes", "Mostra as caixas de colisão das entidades.");
        TEXTS.put("Block Overlay", "Destaca o bloco que você mira.");
        TEXTS.put("Hurt Cam", "Tinge a tela ao receber dano.");
        TEXTS.put("Scoreboard", "Mostra a lateral de placar do servidor.");
        TEXTS.put("Bossbar", "Mostra a barra de chefes.");
        TEXTS.put("Zoom", "Aproxima a visão ao segurar uma tecla.");
        TEXTS.put("Fullbright", "Deixa o mundo sempre claro.");
        TEXTS.put("Freelook", "Gira a câmera sem girar o personagem.");
        TEXTS.put("FOV Changer", "Muda o campo de visão.");
        TEXTS.put("Time Changer", "Muda a hora do dia só para você.");
        TEXTS.put("Weather Changer", "Muda o clima só para você.");
        TEXTS.put("Chat Background", "Dá fundo ao chat.");
        TEXTS.put("Clear Glass", "Deixa o vidro mais transparente.");
        TEXTS.put("Global Chat", "Chat do Yin e do Discord; abra pela aba ou tecla Y.");
        for (int i = 1; i <= 6; i++) {
            TEXTS.put("Chat Separado " + i, "Janela de chat à parte: Yin Chat ou mensagens filtradas.");
        }
        TEXTS.put("Tab Editor", "Mostra ícones de equipe na lista do Tab.");
        TEXTS.put("Skins", "Troca a sua skin.");
        TEXTS.put("Coordinates", "Mostra as suas coordenadas.");
        TEXTS.put("Direction HUD", "Mostra para qual lado você está virado.");
        TEXTS.put("Server Address", "Mostra o endereço do servidor.");
        TEXTS.put("Biome Display", "Mostra o bioma atual.");
        TEXTS.put("World Info", "Mostra informações do mundo.");
        TEXTS.put("Flight Speed", "Muda a velocidade de voo.");
        TEXTS.put("Nick Display", "Mostra o seu nick com cor.");
        TEXTS.put("Minimal View Bobbing", "Reduz o balanço da câmera ao andar.");
        TEXTS.put("Clear Water", "Tira a névoa da água.");
        TEXTS.put("AutoFriend", "Aceita pedidos de amizade no Hypixel.");
        TEXTS.put("Auto Respawn", "Renasce sozinho ao morrer.");
        TEXTS.put("Minimap", "Mapa dos arredores, com o norte para cima.");
        TEXTS.put("Pack Display", "Mostra o pacote de texturas em uso.");
        TEXTS.put("AutoTip", "Manda /tip all no Hypixel de tempos em tempos.");
        TEXTS.put("AutoWho", "Manda /who no começo da partida.");
        TEXTS.put("QuickPlay", "Entra em outra partida com uma tecla.");
        TEXTS.put("Waypoints", "Marca lugares e mostra a distância até eles.");
        TEXTS.put("Session Timer", "Mostra quanto tempo você está jogando.");
        TEXTS.put("AutoGG", "Envia uma mensagem ao fim da partida.");
        TEXTS.put("AutoText", "Envia mensagens prontas com uma tecla.");
        TEXTS.put("Nick Hider", "Esconde o seu nick na tela.");
        TEXTS.put("Discord RPC", "Mostra o que você está jogando no Discord.");
        TEXTS.put("Spotify Integration", "Mostra a música que está tocando.");
        TEXTS.put("Screenshot Uploader", "Envia as capturas de tela para um link.");
    }

    private ModuleInfo() {
    }

    /** Descrição do módulo, ou vazio quando ainda não foi escrita. */
    static String of(String name) {
        String text = TEXTS.get(name);
        return text == null ? "" : text;
    }
}
