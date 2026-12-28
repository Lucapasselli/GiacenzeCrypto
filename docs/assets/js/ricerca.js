/* Quello che hanno in comune le pagine con la ricerca (changelog.js e manuali.js): come si cerca una parola, il pezzo
   di testo da mostrare, le parole colorate, l'altezza della testata. */
const Ricerca = (() => {
  "use strict";
  function crea(nome, classe, testo) {
    const e = document.createElement(nome);
    if (classe) e.className = classe;
    if (testo != null) e.textContent = testo;
    return e;
  }
  /** Come si cerca: minuscolo e senza accenti, lungo quanto il testo vero, così le posizioni coincidono. */
  function piatto(t) {
    return t.replace(/[^\x00-\x7f]/g, (c) => ("’‘".includes(c) ? "'" : "–—‑".includes(c) ? "-" : c === "\u00a0" ? " "
      : c.normalize("NFD")[0])).toLowerCase();
  }
  const DI_PASSAGGIO = new Set("a al alla ai da dal dalla del della dei delle di e ed gli i il in la le lo nel nella o per su un una con che".split(" "));

  /** Le parole da cercare, che devono esserci tutte. Fra virgolette restano insieme, e «costo di carico» cerca costo e carico. Vuoto sotto i due caratteri. */
  function parole(scritto) {
    const t = piatto(scritto).trim();
    if (t.length < 2) return [];
    const l = [...t.matchAll(/"([^"]+)"|[^\s"]+/g)].map((x) => (x[1] || x[0]).trim()).filter(Boolean);
    const vere = l.filter((p) => !DI_PASSAGGIO.has(p));
    return vere.length ? vere : l;
  }
  /** Le posizioni di una parola, solo a inizio parola: «conto» non è in «giroconto». Due lettere sono una parola intera, «rw» non è in «rwa». */
  function posti(t, parola, quanti = Infinity) {
    const l = [];
    for (let i = t.indexOf(parola); i >= 0 && l.length < quanti; i = t.indexOf(parola, i + parola.length)) {
      if (i > 0 && /[a-z0-9]/.test(t[i - 1])) continue;
      if (parola.length < 3 && /[a-z0-9]/.test(t[i + parola.length] || "")) continue;
      l.push(i);
    }
    return l;
  }
  const contiene = (t, parola) => posti(t, parola, 1).length > 0;

  /** Il pezzo di testo intorno a un posto, tagliato fra una parola e l'altra. */
  function estratto(testo, posto, lunga) {
    let da = Math.max(0, posto - 70), a = Math.min(testo.length, posto + 150);
    if (da > 0) da = Math.min(posto, testo.indexOf(" ", da) + 1);
    if (a < testo.length) a = Math.max(posto + lunga, testo.lastIndexOf(" ", a));
    return (da > 0 ? "… " : "") + testo.slice(da, a) + (a < testo.length ? " …" : "");
  }
  /** Colora le parole dentro gli elementi, senza toccare la pagina. Un browser che non lo sa fare cerca lo stesso. */
  function evidenzia(elementi, cercate) {
    if (!window.CSS || !CSS.highlights) return;
    CSS.highlights.delete("trovato");
    if (!cercate.length) return;
    const segno = new Highlight();
    for (const el of elementi) {
      const nodi = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
      while (nodi.nextNode()) {
        const n = nodi.currentNode;
        if (n.parentElement.closest(".fuori, [hidden]")) continue;
        const t = piatto(n.data);
        for (const p of cercate) {
          for (const i of posti(t, p)) {
            const pezzo = new Range();
            pezzo.setStart(n, i);
            pezzo.setEnd(n, i + p.length);
            segno.add(pezzo);
          }
        }
      }
    }
    CSS.highlights.set("trovato", segno);
  }
  const quante = (n, una, tante) => `${n.toLocaleString("it-IT")} ${n === 1 ? una : tante}`;

  /** La testata del sito su un telefono va su più righe: la barra dei filtri sta sotto, e un titolo aperto sotto tutte e due. */
  function misura(prosa, barra) {
    const testata = document.querySelector("header.intestazione");
    const fai = () => {
      const alta = testata ? testata.offsetHeight : 0;
      prosa.style.setProperty("--testata", `${alta}px`);
      prosa.style.setProperty("--coperto", `${alta + (getComputedStyle(barra).position === "sticky" ? barra.offsetHeight : 0) + 12}px`);
    };
    window.addEventListener("resize", fai);
    fai();
    return fai;
  }
  /** I filtri stanno nell'indirizzo, così si può mandare a qualcuno quello che si vede. */
  function scriviIndirizzo(filtri, ancora) {
    const p = new URLSearchParams(Object.entries(filtri).filter(([, v]) => v));
    const nuovo = location.pathname + (p.size ? `?${p}` : "") + (ancora ? `#${ancora}` : "");
    if (nuovo !== location.pathname + location.search + location.hash) history.replaceState(null, "", nuovo);
  }
  return { crea, piatto, parole, posti, contiene, estratto, evidenzia, quante, misura, scriviIndirizzo };
})();
