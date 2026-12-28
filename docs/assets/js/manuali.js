/* L'elenco dei manuali: categorie e ricerca nel testo di tutti.

   Le categorie sono i titoli "## Nome {#ancora}" di documentazione/index.md, e sotto c'è una riga per manuale:
   "- **[Titolo](nome.html)** ([PDF](nome.pdf)): descrizione" (DocumentiAiutoTest controlla che ci siano tutti, una volta sola).
   Per cercare nei testi si leggono le pagine dei manuali stesse, la prima volta che serve: niente indice da tenere
   aggiornato, e ogni paragrafo trovato porta alla sua ancora. Senza JavaScript resta l'elenco. */
(() => {
  "use strict";
  const { crea, piatto, parole, posti, contiene, estratto, evidenzia, quante, misura, scriviIndirizzo } = Ricerca;
  const prosa = document.querySelector(".contenitore-prosa");
  const titoli = prosa ? [...prosa.querySelectorAll("h2[id]")] : [];
  if (!titoli.length) return;
  /** Quanti paragrafi di un manuale si vedono subito. */
  const SUBITO = 3;
  /** Le novità delle versioni hanno la loro ricerca, qui si cercano solo per titolo. */
  const SENZA_TESTO = "changelog.html";

  // ------------------------------------------------------------------------------------------ l'elenco

  const manuali = [];
  const categorie = titoli.map((h2) => {
    const c = { id: h2.id, nome: h2.textContent.trim(), h2, ul: h2.nextElementSibling };
    c.ul.classList.add("manuali");
    for (const li of c.ul.children) {
      const [a, pdf] = li.querySelectorAll("a");
      const descrizione = crea("p", "descrizione");
      const prima = pdf || li.querySelector("strong");
      while (prima.nextSibling) descrizione.append(prima.nextSibling);
      const inizio = descrizione.firstChild;
      if (inizio) inizio.data = inizio.data.replace(/^\)?\s*:\s*/, "").replace(/^\p{Ll}/u, (x) => x.toUpperCase());
      const m = { li, categoria: c, url: a.getAttribute("href"), titolo: a.textContent, pdf: pdf ? pdf.getAttribute("href") : "", paragrafi: [] };
      m.titoloPiatto = piatto(m.titolo);
      m.descrizionePiatta = piatto(descrizione.textContent.replace(/\s+/g, " "));
      li.replaceChildren(testata(m), descrizione);
      manuali.push(m);
    }
    return c;
  });
  /** Titolo del manuale e collegamento al PDF, sulla stessa riga. */
  function testata(m) {
    const p = crea("p", "testata");
    const a = crea("a", "titolo", m.titolo);
    a.href = m.url;
    p.append(a);
    if (m.pdf) {
      const pdf = crea("a", "pdf", "PDF");
      pdf.href = m.pdf;
      pdf.setAttribute("aria-label", `${m.titolo}, PDF`);
      p.append(pdf);
    }
    return p;
  }

  // ------------------------------------------------------------------------------------------ i comandi

  const barra = crea("div", "filtri");
  barra.setAttribute("role", "search");
  barra.innerHTML = `
    <input type="search" class="campo-ricerca" placeholder="Cerca in tutti i manuali" aria-label="Cerca in tutti i manuali" autocomplete="off" spellcheck="false">
    <div class="riga-filtri categorie" role="group" aria-label="Categoria"></div>
    <p class="stato" role="status"></p>`;
  const campo = barra.querySelector(".campo-ricerca"), stato = barra.querySelector(".stato"), pulsanti = barra.querySelector(".categorie");
  const scelte = [{ id: "", nome: "Tutti" }, ...categorie].map((c) => {
    const b = crea("button", "", c.nome);
    b.type = "button";
    b.append(crea("span", "quanti"));
    b.addEventListener("click", () => { scelta = c.id; disegna(); });
    pulsanti.append(b);
    return { id: c.id, b, quanti: b.lastChild };
  });
  titoli[0].before(barra);
  const risultati = crea("div", "risultati");
  barra.after(risultati);
  let scelta = "";

  // ------------------------------------------------------------------------------------------ il testo dei manuali

  let lettura = null, daLeggere = 0, nonLetti = 0;
  function leggiManuali() {
    if (lettura) return;
    const l = manuali.filter((m) => m.url !== SENZA_TESTO);
    daLeggere = l.length;
    lettura = Promise.all(l.map(async (m) => {
      try {
        const r = await fetch(m.url);
        if (!r.ok) throw new Error(r.status);
        m.paragrafi = dividi(await r.text());
      } catch (e) {
        nonLetti++;
      }
      daLeggere--;
      ridisegna();
    }));
  }
  /** I paragrafi di un manuale: da un titolo con la sua ancora al titolo dopo. */
  function dividi(html) {
    const corpo = new DOMParser().parseFromString(html, "text/html").querySelector(".contenitore-prosa");
    const l = [];
    let ora = { titolo: "", ancora: "", testo: "" };
    for (const n of corpo.children) {
      if (/^H[1-6]$/.test(n.tagName)) {
        ora = { titolo: n.tagName === "H1" ? "" : n.textContent.trim(), ancora: n.tagName === "H1" ? "" : n.id, testo: "" };
        l.push(ora);
        continue;
      }
      const collegamenti = [...n.querySelectorAll("a")];
      if (n.tagName === "UL" && collegamenti.length > 2 && collegamenti.every((a) => (a.getAttribute("href") || "").startsWith("#"))) continue;   //l'indice del manuale
      if (n.classList.contains("tutti-i-manuali")) continue;
      //Fra una cella e l'altra, e fra due voci, serve uno spazio o le parole si attaccano
      for (const x of n.querySelectorAll("td, th, li, p, br, pre, dt, dd")) x.after(" ");
      ora.testo += " " + n.textContent;
    }
    for (const p of l) {
      p.testo = p.testo.replace(/\s+/g, " ").trim();
      p.titoloPiatto = piatto(p.titolo);
      p.testoPiatto = piatto(p.testo);
    }
    return l.filter((p) => p.testo || p.titolo);
  }

  // ------------------------------------------------------------------------------------------ la ricerca

  /** Il manuale con i paragrafi che hanno tutte le parole (quelle del titolo del manuale valgono per tutti), o null. */
  function cercaIn(m, cercate) {
    let peso = 0, fuoriDalTitolo = [];
    for (const p of cercate) if (contiene(m.titoloPiatto, p)) peso += 20; else fuoriDalTitolo.push(p);
    const inTestata = fuoriDalTitolo.every((p) => contiene(m.descrizionePiatta, p));
    const trovati = [];
    for (const par of m.paragrafi) {
      let punti = 0;
      for (const p of cercate) {
        const nelTitolo = contiene(par.titoloPiatto, p), volte = posti(par.testoPiatto, p, 5).length;
        if (!nelTitolo && !volte) {
          if (fuoriDalTitolo.includes(p)) { punti = -1; break; }
          continue;
        }
        punti += (nelTitolo ? 6 : 0) + volte;
      }
      if (punti > 0) trovati.push({ par, punti });
    }
    if (!inTestata && !trovati.length) return null;
    trovati.sort((a, b) => b.punti - a.punti);
    return { m, trovati, peso: peso + (inTestata ? 4 : 0) + (trovati.length ? trovati[0].punti : 0) + Math.min(trovati.length, 10) / 2 };
  }

  function mostraRisultato(r, cercate) {
    const el = crea("div", "manuale");
    el.append(testata(r.m), crea("p", "descrizione", r.m.categoria.nome));
    const lista = crea("ul", "paragrafi");
    r.trovati.forEach(({ par }, i) => {
      const li = crea("li", i < SUBITO ? "" : "fuori");
      const a = crea("a", "", par.titolo || "Introduzione");
      a.href = r.m.url + (par.ancora ? `#${par.ancora}` : "");
      li.append(a);
      const p = cercate.find((x) => contiene(par.testoPiatto, x));
      if (p) li.append(crea("p", "estratto", estratto(par.testo, posti(par.testoPiatto, p, 1)[0], p.length)));
      lista.append(li);
    });
    if (r.trovati.length) el.append(lista);
    if (r.trovati.length > SUBITO) {
      const altri = crea("button", "altri", quante(r.trovati.length - SUBITO, "altro paragrafo", "altri paragrafi"));
      altri.type = "button";
      altri.addEventListener("click", () => {
        aperti.add(r.m);
        for (const li of lista.children) li.classList.remove("fuori");
        altri.remove();
        evidenzia([risultati], cercate);
      });
      if (aperti.has(r.m)) for (const li of lista.children) li.classList.remove("fuori"); else el.append(altri);
    }
    return el;
  }

  // ------------------------------------------------------------------------------------------ che cosa si vede

  const aperti = new Set();
  function disegna() {
    const cercate = parole(campo.value);
    if (cercate.length) leggiManuali();
    const trovati = cercate.length ? manuali.map((m) => cercaIn(m, cercate)).filter(Boolean) : null;
    const quantiIn = (id) => (trovati ? trovati.map((r) => r.m) : manuali).filter((m) => !id || m.categoria.id === id).length;
    for (const s of scelte) {
      s.b.setAttribute("aria-pressed", s.id === scelta);
      s.quanti.textContent = quantiIn(s.id);
      s.b.classList.toggle("niente", !quantiIn(s.id));
    }
    for (const c of categorie) {
      const vista = !trovati && (!scelta || c.id === scelta);
      c.h2.classList.toggle("fuori", !vista);
      c.ul.classList.toggle("fuori", !vista);
    }
    risultati.replaceChildren();
    if (trovati) {
      const l = trovati.filter((r) => !scelta || r.m.categoria.id === scelta).sort((a, b) => b.peso - a.peso);
      risultati.append(...l.map((r) => mostraRisultato(r, cercate)));
      if (!l.length && !daLeggere) risultati.append(crea("p", "nessuna", scelta && trovati.length ? "Niente in questa categoria." : "Nessun manuale ne parla."));
      const novita = crea("p", "novita");
      const a = crea("a", "", `Cerca «${campo.value.trim()}» nelle novità delle versioni`);
      a.href = `${SENZA_TESTO}?cerca=${encodeURIComponent(campo.value.trim())}`;
      novita.append(a);
      risultati.append(novita);
      stato.textContent = daLeggere ? `Leggo i manuali, ne mancano ${daLeggere}`
        : quante(l.length, "manuale", "manuali") + (nonLetti ? `. Di ${quante(nonLetti, "manuale", "manuali")} non ho potuto leggere il testo, ricarica la pagina per riprovare` : "");
    } else {
      stato.textContent = "";
    }
    stato.classList.toggle("fuori", !stato.textContent);
    evidenzia([risultati], cercate);
    scriviIndirizzo({ cerca: campo.value.trim(), categoria: scelta }, "");
  }
  let attesa = 0;
  const ridisegna = () => { clearTimeout(attesa); attesa = setTimeout(disegna, daLeggere ? 150 : 0); };

  campo.addEventListener("focus", leggiManuali);
  campo.addEventListener("input", () => { aperti.clear(); clearTimeout(attesa); attesa = setTimeout(disegna, 150); });

  const p = new URLSearchParams(location.search);
  const ancora = categorie.find((c) => c.id === location.hash.slice(1));
  campo.value = p.get("cerca") || "";
  scelta = categorie.some((c) => c.id === p.get("categoria")) ? p.get("categoria") : ancora ? ancora.id : "";
  misura(prosa, barra);
  disegna();
})();
