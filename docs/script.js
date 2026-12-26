(() => {
  const REPO = "lvmmkkj/Yin-Client";

  // ---------- Catálogo de módulos ----------
  const MODULOS = {
    "Desempenho": [
      ["FPS Boost", "Ajustes gráficos e menos desenho de objetos distantes."],
      ["FPS Display", "Mostra os quadros por segundo."],
      ["Entity Culling", "Não desenha mobs e baús escondidos atrás de paredes."],
      ["Smart Animations", "Atualiza menos a água, a lava e o fogo."],
      ["Particle Limiter", "Limita as partículas na tela."],
      ["Render Distance Limiter", "Limita os pedaços e se adapta quando o FPS cai."],
      ["Chunk Animator", "Pedaços novos sobem em vez de piscar na tela."],
    ],
    "PvP": [
      ["ToggleSneak / Sprint", "Corre e agacha sem segurar as teclas."],
      ["Keystrokes", "Mostra as teclas e os botões pressionados."],
      ["Mouse Strokes", "Mostra o movimento e os botões do mouse."],
      ["CPS Counter", "Mostra os cliques por segundo."],
      ["ArmorStatus", "Mostra a armadura, o item na mão e a durabilidade."],
      ["PotionStatus", "Mostra os efeitos de poção e o tempo restante."],
      ["Ping Display", "Mostra a latência até o servidor."],
      ["Reach Display", "Mostra a distância do último golpe."],
      ["Combo Counter", "Conta golpes seguidos sem levar dano."],
      ["Hitboxes", "Desenha as caixas de colisão das entidades."],
      ["Hurt Cam", "Reduz o tremor da câmera ao levar dano."],
      ["Block Overlay", "Personaliza o contorno do bloco mirado."],
      ["Crosshair", "Mira própria, com formato e cor."],
      ["Bossbar", "Move, renomeia ou oculta a barra de chefe."],
      ["Scoreboard", "Move, ajusta ou oculta o placar lateral."],
      ["Cooldowns", "Conta a recarga da pérola do Ender."],
      ["Auto Respawn", "Renasce sozinho ao morrer."],
      ["Item Physics", "Itens caídos ficam deitados no chão."],
      ["Tab Editor", "Ícone de quem usa o Yin Client e ping em números no Tab."],
    ],
    "Visuais": [
      ["Fullbright", "Ilumina áreas escuras."],
      ["Zoom", "Aproxima a visão enquanto a tecla estiver pressionada."],
      ["FOV Changer", "Define o campo de visão e quais efeitos podem mudá-lo."],
      ["Time Changer", "Fixa o horário do dia na sua tela."],
      ["Weather Changer", "Troca o clima na sua tela."],
      ["Clear Water", "Enxergue melhor debaixo d'água."],
      ["Clear Glass", "Deixa o vidro limpo, só com a moldura."],
      ["Minimal View Bobbing", "Balança só a mão, não a câmera."],
      ["Health Tags", "Vida e absorção sobre a cabeça ou ao bater."],
      ["Nick Display", "Mostra o seu nick sobre o personagem, em terceira pessoa."],
      ["Chat Background", "Cor, transparência ou nenhum fundo no chat."],
      ["Freelook", "Olha ao redor sem virar o jogador."],
      ["Old Animations", "Balanço da mão do 1.7 ao bloquear, comer ou mirar."],
      ["Glint Colorizer", "Muda a cor do brilho dos itens encantados."],
      ["Motion Blur", "Deixa um rastro leve no movimento."],
      ["Pack Display", "Mostra o pacote de texturas em uso."],
      ["Cosmetics", "Capas, asas, acessórios e auras no seu personagem."],
    ],
    "Utilidades": [
      ["Coordinates", "Mostra a posição e a direção do jogador."],
      ["Biome Display", "Mostra o bioma em que você está."],
      ["Direction HUD", "Bússola com a direção para onde você olha."],
      ["Server Address", "Mostra o endereço do servidor conectado."],
      ["Session Timer", "Mostra há quanto tempo o jogo está aberto."],
      ["World Info", "Dia, horário e dados do mundo."],
      ["Waypoints", "Marca lugares e mostra a distância até eles."],
      ["Minimap", "Mapa dos arredores, com o norte para cima."],
      ["AutoGG", "Manda gg no fim da partida."],
      ["AutoText", "Envia mensagens e comandos prontos por atalho."],
      ["AutoTip", "Manda /tip all no Hypixel de tempos em tempos."],
      ["AutoWho", "Manda /who no começo da partida."],
      ["AutoFriend", "Aceita pedidos de amizade no Hypixel."],
      ["QuickPlay", "Entra em outra partida com uma tecla."],
      ["CPS Limiter", "Ignora cliques acima do limite."],
      ["Nick Hider", "Mascara o seu nick e, se quiser, o dos outros."],
      ["Flight Speed", "Ajusta a velocidade do voo no criativo e no espectador."],
      ["Screenshot Uploader", "Copiar, abrir e gerar link das suas capturas."],
      ["Discord RPC", "Mostra no Discord o que você está fazendo."],
      ["Spotify Integration", "Mostra a música tocando no Spotify."],
      ["Global Chat", "Chat do Yin em qualquer servidor, ligado ao Discord. Abre pela aba ou pela tecla Y."],
    ],
  };

  const total = Object.values(MODULOS).reduce((n, l) => n + l.length, 0);
  document.getElementById("stat-modulos").textContent = total;
  document.querySelectorAll("[data-total-modulos]").forEach((el) => (el.textContent = total));

  const tabs = document.getElementById("tabs");
  const lista = document.getElementById("lista-modulos");
  const busca = document.getElementById("busca");
  const vazio = document.getElementById("vazio");
  let categoria = "Todos";

  const categorias = [["Todos", total], ...Object.entries(MODULOS).map(([c, l]) => [c, l.length])];
  for (const [nome, qtd] of categorias) {
    const b = document.createElement("button");
    b.className = "tab" + (nome === categoria ? " active" : "");
    b.setAttribute("role", "tab");
    b.innerHTML = `${nome} <span>${qtd}</span>`;
    b.addEventListener("click", () => {
      categoria = nome;
      tabs.querySelectorAll(".tab").forEach((t) => t.classList.toggle("active", t === b));
      render();
    });
    tabs.appendChild(b);
  }

  const norm = (s) => s.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();

  function render() {
    const q = norm(busca.value.trim());
    lista.innerHTML = "";
    let n = 0;
    for (const [cat, mods] of Object.entries(MODULOS)) {
      if (categoria !== "Todos" && cat !== categoria) continue;
      for (const [nome, desc] of mods) {
        if (q && !norm(nome + " " + desc).includes(q)) continue;
        const row = document.createElement("div");
        row.className = "module";
        row.innerHTML = `<div><strong></strong><p></p></div><span class="tag"></span>`;
        row.querySelector("strong").textContent = nome;
        row.querySelector("p").textContent = desc;
        row.querySelector(".tag").textContent = cat;
        lista.appendChild(row);
        n++;
      }
    }
    vazio.hidden = n > 0;
  }
  busca.addEventListener("input", render);
  render();

  // ---------- Menu mobile ----------
  const toggle = document.querySelector(".menu-toggle");
  const menu = document.getElementById("menu");
  toggle.addEventListener("click", () => {
    const open = menu.classList.toggle("open");
    toggle.setAttribute("aria-expanded", open);
  });
  menu.querySelectorAll("a").forEach((a) => a.addEventListener("click", () => menu.classList.remove("open")));

  // ---------- Lightbox ----------
  const lb = document.getElementById("lightbox");
  const lbImg = lb.querySelector("img");
  document.querySelectorAll(".shot img, .hero-shot img").forEach((img) => {
    img.addEventListener("click", () => {
      lbImg.src = img.src;
      lbImg.alt = img.alt;
      lb.hidden = false;
    });
  });
  const fechar = () => (lb.hidden = true);
  lb.addEventListener("click", (e) => { if (e.target !== lbImg) fechar(); });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") fechar(); });

  // ---------- Animação ao rolar ----------
  const io = new IntersectionObserver((entries) => {
    for (const e of entries) if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); }
  }, { threshold: 0.12 });
  document.querySelectorAll(".card, .section-head, .shot").forEach((el) => { el.classList.add("reveal"); io.observe(el); });

  // ---------- Versões (GitHub) ----------
  const esc = (s) => s.replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
  // ---------- Contador: jogadores online e downloads ----------
  const mostrar = (id, valor) => {
    const item = document.getElementById(id);
    item.querySelector("b").textContent = valor.toLocaleString("pt-BR");
    item.hidden = false;
    document.getElementById("contador").hidden = false;
  };
  fetch("https://yinclient.discloud.dev/status")
    .then((r) => (r.ok ? r.json() : Promise.reject(r.status)))
    .then((s) => { if (typeof s.online === "number" && s.online > 0) mostrar("contador-online", s.online); })
    .catch(() => {});
  fetch(`https://api.github.com/repos/${REPO}/releases?per_page=100`)
    .then((r) => (r.ok ? r.json() : Promise.reject(r.status)))
    .then((todas) => {
      const total = todas.reduce((soma, r) => soma + (r.assets || [])
        .filter((a) => /\.(exe|jar)$/i.test(a.name))
        .reduce((s, a) => s + a.download_count, 0), 0);
      if (total > 0) mostrar("contador-downloads", total);
    })
    .catch(() => {});

  const timeline = document.getElementById("timeline");
  // O GitHub devolve as notas já formatadas e sem código perigoso (tabelas, listas, "details").
  fetch(`https://api.github.com/repos/${REPO}/releases?per_page=8`, { headers: { Accept: "application/vnd.github.html+json" } })
    .then((r) => (r.ok ? r.json() : Promise.reject(r.status)))
    .then((releases) => {
      releases = releases.filter((r) => !r.draft && !r.prerelease);
      if (!releases.length) throw new Error("vazio");
      timeline.innerHTML = "";
      releases.forEach((r, i) => {
        const data = new Date(r.published_at).toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" });
        const item = document.createElement("article");
        item.className = "release card" + (i === 0 ? " latest" : "");
        item.innerHTML =
          `<header><span class="ver">${esc(r.tag_name)}</span>${i === 0 ? '<span class="badge">Nova!</span>' : ""}<time>${data}</time></header>` +
          `<div class="notes">${r.body_html || ""}</div>`;
        timeline.appendChild(item);
      });
      const v = releases[0].tag_name.replace(/^v/, "");
      document.getElementById("versao-atual").textContent = "Versão " + v;
    })
    .catch(() => {
      timeline.innerHTML = `<p class="loading">Ops, não consegui carregar agora. <a href="https://github.com/${REPO}/releases">Dá uma olhada direto no GitHub</a>.</p>`;
    });
})();
