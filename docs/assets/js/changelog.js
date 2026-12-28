/* La pagina «Novità delle versioni»: ricerca, filtri e versioni che si aprono.

   Le note restano nel Markdown (documentazione/changelog.md, lo stesso file che il programma mostra dopo un
   aggiornamento) e qui si leggono dalla pagina già fatta. Servono solo tre cose, che NovitaVersioneTest controlla:
   "## Versione x.y.z {#versione-xyz}", sotto "*Pubblicata il ...*", e i gruppi "**Nuove implementazioni**" e
   "**Correzione di bug**". Senza JavaScript resta la pagina intera, com'è scritta. */
(() => {
  "use strict";
  const { crea, piatto, parole, posti, contiene, estratto, evidenzia, quante, misura, scriviIndirizzo } = Ricerca;
  const prosa = document.querySelector(".contenitore-prosa");
  if (!prosa) return;
  const titoli = [...prosa.querySelectorAll('h2[id^="versione-"]')];
  const TIPI = { "Nuove implementazioni": "novita", "Correzione di bug": "bug" };
  //Chiuso, ma il «trova nella pagina» del browser ci entra lo stesso e lo apre (beforematch)
  const CHIUSO = "until-found";

  // ------------------------------------------------------------------------------------------ dalla pagina ai dati

  /** Una voce col titolo in grassetto diventa un titolo che apre il suo testo, le altre restano intere. */
  function voce(el, tipo) {
    const v = { el, tipo, titolo: "", testo: "", bottone: null, corpo: null, estratto: null, girata: false };
    const dove = el.firstElementChild && el.firstElementChild.tagName === "P" ? el.firstElementChild : el;
    const primo = [...dove.childNodes].find((n) => n.nodeType !== 3 || n.data.trim());
    const dopo = primo && primo.nextSibling ? primo.nextSibling.textContent : "";
    if (el.tagName === "LI" && primo && primo.nodeName === "STRONG" && (/^\s*[:.]/.test(dopo) || /\.\s*$/.test(primo.textContent))) {
      const corpo = crea("div", "testo-voce");
      const riga = crea("p");
      while (primo.nextSibling) riga.append(primo.nextSibling);
      const inizio = riga.firstChild;
      if (inizio && inizio.nodeType === 3) {
        inizio.data = inizio.data.replace(/^\s*[:.]?\s*/, "").replace(/^\p{Ll}/u, (c) => c.toUpperCase());
      }
      if (riga.textContent.trim()) corpo.append(riga);
      if (dove !== el) dove.remove(); else primo.remove();
      corpo.append(...el.childNodes);
      const titolo = crea("span", "titolo");
      titolo.append(...primo.childNodes);
      if (titolo.lastChild && titolo.lastChild.nodeType === 3) titolo.lastChild.data = titolo.lastChild.data.replace(/\.\s*$/, "");
      if (corpo.textContent.trim()) {
        v.bottone = crea("button", "titolo-voce");
        v.bottone.type = "button";
        v.bottone.append(titolo);
        v.corpo = corpo;
        v.estratto = crea("p", "estratto");
        el.replaceChildren(v.bottone, v.estratto, corpo);
        v.bottone.addEventListener("click", () => { v.girata = !v.girata; disegna(); });
      } else {
        el.replaceChildren(titolo);
      }
      v.titolo = titolo.textContent;
      v.testo = corpo.textContent.replace(/\s+/g, " ").trim();
    } else {
      v.testo = el.textContent.replace(/\s+/g, " ").trim();
    }
    el.classList.add("voce");
    v.titoloPiatto = piatto(v.titolo);
    v.testoPiatto = piatto(v.testo);
    return v;
  }

  function versione(h2) {
    const v = { h2, id: h2.id, numero: (h2.textContent.match(/[\d.]+/) || [""])[0], anno: "", voci: [], gruppi: [],
      aperta: false, inRicerca: true };
    const nodi = [];
    for (let n = h2.nextElementSibling; n && n.tagName !== "H2"; n = n.nextElementSibling) {
      if (n.tagName === "P" && n.querySelector('a[href="./"]')) break;   //«Torna all'indice», in fondo alla pagina
      nodi.push(n);
    }
    let data = "";
    if (nodi.length && /^Pubblicata /.test(nodi[0].textContent)) {
      data = nodi.shift();
      data.remove();
      data = data.textContent.replace(/^Pubblicata (il )?/, "").replace(/^l[’']/, "");
      v.anno = (data.match(/\d{4}$/) || [""])[0];
    }
    v.corpo = crea("div", "corpo");
    v.corpo.id = `voci-${v.id}`;
    let gruppo = null;
    for (const n of nodi) {
      const nome = n.tagName === "P" && n.children.length === 1 && n.firstElementChild.tagName === "STRONG" ? n.textContent.trim() : "";
      if (nome in TIPI) {
        gruppo = { el: crea("h3", "gruppo", nome), tipo: TIPI[nome], voci: [] };
        v.gruppi.push(gruppo);
        v.corpo.append(gruppo.el);
        n.remove();
        continue;
      }
      v.corpo.append(n);
      if (n.tagName === "UL") {
        for (const li of [...n.children]) {
          const x = voce(li, gruppo ? gruppo.tipo : "");
          v.voci.push(x);
          if (gruppo) gruppo.voci.push(x);
        }
      } else {
        gruppo = null;   //una nota dopo i gruppi non è né una novità né una correzione
        v.voci.push(voce(n, ""));
      }
    }
    v.bottone = crea("button", "riga-versione");
    v.bottone.type = "button";
    v.bottone.setAttribute("aria-controls", v.corpo.id);
    v.conta = crea("span", "conta");
    v.bottone.append(crea("span", "numero", `Versione ${v.numero}`), crea("span", data ? "data" : "data in-lavorazione", data || "in lavorazione"), v.conta);
    v.sezione = crea("section", "versione");
    h2.before(v.sezione);
    h2.replaceChildren(v.bottone);
    v.sezione.append(h2, v.corpo);
    v.bottone.addEventListener("click", () => {
      if (cerca()) v.inRicerca = !v.inRicerca; else v.aperta = !v.aperta;
      ancora = eAperta(v) ? v.id : "";
      disegna();
    });
    return v;
  }

  if (!titoli.length) { prosa.classList.add("pronta"); return; }
  const versioni = titoli.map(versione);
  const anni = [...new Set(versioni.map((v) => v.anno).filter(Boolean))];
  const divisori = anni.map((anno) => {
    const el = crea("p", "anno", anno);
    versioni.find((v) => v.anno === anno).sezione.before(el);
    return { anno, el };
  });

  // ------------------------------------------------------------------------------------------ i comandi

  const barra = crea("div", "filtri");
  barra.setAttribute("role", "search");
  barra.innerHTML = `
    <input type="search" class="campo-ricerca" placeholder="Cerca, per esempio Binance o 1.0.64" aria-label="Cerca nelle novità" autocomplete="off" spellcheck="false">
    <div class="riga-filtri">
      <div class="tipi" role="group" aria-label="Che cosa mostrare">
        <button type="button" data-tipo="">Tutto</button><button type="button" data-tipo="novita">Novità</button><button type="button" data-tipo="bug">Correzioni</button>
      </div>
      <select class="scelta-anno" aria-label="Anno di pubblicazione"><option value="">Tutti gli anni</option></select>
      <select class="scelta-dopo" aria-label="Solo le versioni uscite dopo la tua" title="Scegli la versione che hai, per vedere solo quello che è uscito dopo"><option value="">Dalla prima versione</option></select>
      <span class="stato" role="status"></span>
    </div>`;
  const comandi = crea("div", "comandi");
  comandi.innerHTML = `
    <button type="button" class="togli">Togli i filtri</button>
    <button type="button" class="testi"></button>
    <button type="button" class="tutte"></button>`;
  const $ = (s) => barra.querySelector(s) || comandi.querySelector(s);
  const campo = $(".campo-ricerca"), sceltaAnno = $(".scelta-anno"), sceltaDopo = $(".scelta-dopo");
  const tipi = [...barra.querySelectorAll("[data-tipo]")];
  for (const a of anni) sceltaAnno.append(new Option(a, a));
  for (const v of versioni) if (v.anno) sceltaDopo.append(new Option(`Uscite dopo la ${v.numero}`, v.numero));
  versioni[0].sezione.before(barra);
  const vuoto = crea("p", "nessuna", "Nessuna voce con questi filtri.");
  barra.after(comandi, vuoto);

  let tipo = "", ancora = "", testi = false;

  /** Quello che si cerca, o null: le parole, oppure un numero di versione. */
  function cerca() {
    const cercate = parole(campo.value);
    if (!cercate.length) return null;
    const m = piatto(campo.value).trim().match(/^(?:v(?:ersione)?\.?\s*)?(\d+(?:\.\d+)+\.?)$/);
    return m ? { numero: m[1], parole: [m[1]] } : { numero: "", parole: cercate };
  }
  const eAperta = (v) => (cerca() ? v.inRicerca : v.aperta);

  // ------------------------------------------------------------------------------------------ che cosa si vede

  function disegna() {
    const r = cerca(), anno = sceltaAnno.value;
    const dopo = sceltaDopo.value ? versioni.findIndex((v) => v.numero === sceltaDopo.value) : versioni.length;
    let nVoci = 0, nVersioni = 0, nAperte = 0;
    versioni.forEach((v, i) => {
      const dentro = (!anno || v.anno === anno) && i < dopo;
      v.eLei = !!(r && r.numero && v.numero.startsWith(r.numero));
      let novita = 0, bug = 0, viste = 0;
      for (const x of v.voci) {
        x.vista = dentro && (!tipo || x.tipo === tipo)
          && (!r || v.eLei || r.parole.every((p) => contiene(x.titoloPiatto, p) || contiene(x.testoPiatto, p)));
        x.el.classList.toggle("fuori", !x.vista);
        if (!x.vista) continue;
        viste++;
        if (x.tipo === "novita") novita++; else if (x.tipo === "bug") bug++;
      }
      v.vista = viste > 0;
      v.sezione.classList.toggle("fuori", !v.vista);
      if (!v.vista) return;
      nVoci += viste;
      nVersioni++;
      for (const g of v.gruppi) g.el.classList.toggle("fuori", !g.voci.some((x) => x.vista));
      v.conta.textContent = [novita && quante(novita, "novità", "novità"), bug && quante(bug, "correzione", "correzioni")].filter(Boolean).join(", ");
      const aperta = eAperta(v);
      if (aperta) nAperte++;
      v.bottone.setAttribute("aria-expanded", aperta);
      if (aperta) v.corpo.removeAttribute("hidden"); else v.corpo.setAttribute("hidden", CHIUSO);
      for (const x of v.voci) if (x.vista && x.bottone) disegnaVoce(x, r && !v.eLei ? r : null);
    });
    for (const d of divisori) d.el.classList.toggle("fuori", !versioni.some((v) => v.vista && v.anno === d.anno));
    vuoto.classList.toggle("fuori", nVoci > 0);
    $(".stato").textContent = `${quante(nVoci, "voce", "voci")} in ${quante(nVersioni, "versione", "versioni")}`;
    $(".togli").classList.toggle("fuori", !(campo.value || tipo || anno || sceltaDopo.value));
    $(".tutte").textContent = nAperte === nVersioni ? "Chiudi le versioni" : "Apri le versioni";
    $(".tutte").classList.toggle("fuori", !nVoci);
    $(".testi").textContent = testi ? "Solo i titoli" : "Mostra i testi";
    $(".testi").classList.toggle("fuori", !nAperte);
    for (const b of tipi) b.setAttribute("aria-pressed", b.dataset.tipo === tipo);
    evidenzia(r ? versioni.filter((v) => v.vista && eAperta(v)).flatMap((v) => v.voci.filter((x) => x.vista).map((x) => x.el)) : [], r ? r.parole : []);
    scriviIndirizzo({ cerca: campo.value.trim(), tipo, anno, dopo: sceltaDopo.value }, ancora);
  }

  function disegnaVoce(x, r) {
    const aperta = testi !== x.girata;
    x.bottone.setAttribute("aria-expanded", aperta);
    if (aperta) x.corpo.removeAttribute("hidden"); else x.corpo.setAttribute("hidden", CHIUSO);
    //La parola trovata nel testo e non nel titolo si vede in un pezzo di testo sotto il titolo
    const fuoriDalTitolo = r && !aperta ? r.parole.find((p) => !contiene(x.titoloPiatto, p)) : null;
    x.estratto.classList.toggle("fuori", !fuoriDalTitolo);
    if (!fuoriDalTitolo) return;
    x.estratto.textContent = estratto(x.testo, posti(x.testoPiatto, fuoriDalTitolo, 1)[0], fuoriDalTitolo.length);
  }

  // ------------------------------------------------------------------------------------------ l'indirizzo della pagina

  function leggiIndirizzo() {
    const p = new URLSearchParams(location.search);
    campo.value = p.get("cerca") || "";
    tipo = Object.values(TIPI).includes(p.get("tipo")) ? p.get("tipo") : "";
    sceltaAnno.value = anni.includes(p.get("anno")) ? p.get("anno") : "";
    sceltaDopo.value = versioni.some((v) => v.anno && v.numero === p.get("dopo")) ? p.get("dopo") : "";
  }
  /** Un collegamento a una versione (#versione-1064) la apre, anche se i filtri la nascondevano. */
  function vaiAllaVersione(id) {
    const v = versioni.find((x) => x.id === id);
    if (!v) return false;
    ancora = id;
    disegna();
    if (!v.vista) togliFiltri();
    v.aperta = v.inRicerca = true;
    disegna();
    rimisura();
    v.h2.scrollIntoView({ behavior: "instant", block: "start" });
    return true;
  }
  function togliFiltri() {
    campo.value = sceltaAnno.value = sceltaDopo.value = tipo = "";
  }

  // ------------------------------------------------------------------------------------------ i gesti

  let attesa = 0;
  function nuovaRicerca() {
    clearTimeout(attesa);
    for (const v of versioni) {
      v.inRicerca = true;
      for (const x of v.voci) x.girata = false;
    }
    disegna();
  }
  campo.addEventListener("input", () => { clearTimeout(attesa); attesa = setTimeout(nuovaRicerca, 150); });
  campo.addEventListener("keydown", (e) => { if (e.key === "Enter") nuovaRicerca(); });
  for (const b of tipi) b.addEventListener("click", () => { tipo = b.dataset.tipo; disegna(); });
  sceltaAnno.addEventListener("change", disegna);
  sceltaDopo.addEventListener("change", disegna);
  $(".togli").addEventListener("click", () => { togliFiltri(); nuovaRicerca(); campo.focus(); });
  $(".testi").addEventListener("click", () => {
    testi = !testi;
    for (const v of versioni) for (const x of v.voci) x.girata = false;
    disegna();
  });
  $(".tutte").addEventListener("click", () => {
    const apri = versioni.some((v) => v.vista && !eAperta(v));
    for (const v of versioni) if (v.vista) { if (cerca()) v.inRicerca = apri; else v.aperta = apri; }
    ancora = "";
    disegna();
  });
  prosa.addEventListener("beforematch", (e) => {
    for (const v of versioni) {
      if (!v.corpo.contains(e.target)) continue;
      v.aperta = v.inRicerca = true;
      for (const x of v.voci) if (x.corpo && x.corpo === e.target) x.girata = !testi;
    }
    disegna();
  });
  prosa.addEventListener("click", (e) => {
    const a = e.target.closest('a[href^="#versione-"]');
    if (a && vaiAllaVersione(a.getAttribute("href").slice(1))) e.preventDefault();
  });
  window.addEventListener("hashchange", () => vaiAllaVersione(location.hash.slice(1)));

  leggiIndirizzo();
  prosa.classList.add("pronta");
  const rimisura = misura(prosa, barra);
  if (!vaiAllaVersione(location.hash.slice(1))) disegna();
})();
