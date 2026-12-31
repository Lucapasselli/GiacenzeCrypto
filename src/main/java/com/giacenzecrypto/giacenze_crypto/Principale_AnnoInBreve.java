package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * «L'anno in breve» (31/12/2026): che cosa è successo in un anno d'imposta, in parole semplici, per chi non conosce i righi. Da dove viene il guadagno, quanto valevano
 * le cripto wallet per wallet, perché le due cose non vanno insieme, che cosa manca. È la prima parte del {@link Principale_RiepilogoCompilazione} e una finestra
 * ({@link GUI_AnnoInBreve}): i testi stanno solo qui. Senza Swing.
 *
 * <p><b>Nessuna regola propria.</b> Le righe che contano sono quelle di {@link Principale_Dashboard#Contributo}, l'imposta è quella di
 * {@link Principale_MieDichiarazioni}, soglia e perdite sono di {@link Principale_Riporti}, il patrimonio è la fotografia di {@link Principale_Dashboard#CalcolaValore}.</p>
 *
 * <p>Il valore del 1° gennaio <b>non</b> è il «valore iniziale» del W/RW, che comprende i wallet aperti durante l'anno e con gli altri metodi di calcolo è una media.
 * I totali del guadagno sono quelli della dichiarazione archiviata: se i movimenti sono cambiati dopo, si mostrano i suoi e non quelli di adesso.</p>
 */
public final class Principale_AnnoInBreve {

    private Principale_AnnoInBreve() {
    }

    static final String TITOLO = "L'anno in breve";

    /** Sotto questa differenza (euro) due valori si dicono uguali: i righi del quadro sono arrotondati uno per uno. */
    private static final BigDecimal UGUALI = new BigDecimal("0.50");
    /** Quanto può differire la somma dei movimenti dai totali archiviati, che hanno i centesimi. */
    private static final BigDecimal TOLLERANZA = new BigDecimal("0.05");
    /** Quante monete senza prezzo si scrivono per nome. */
    private static final int NOMI_MASSIMI = 6;

    // ------------------------------------------------------------------------------------------------ la pagina
    /** Un numero in evidenza: che cos'è, quanto, e una o due frasi sotto. */
    record Numero(String nome, String valore, String sotto) {
    }

    /** Una riga di tabella: il nome, la spiegazione in piccolo ({@code ""} se non serve) e le altre colonne. */
    record Riga(String nome, String sotto, String... valori) {
    }

    /**
     * Una sezione: una tabella (facoltativa) e sotto un testo (facoltativo, una frase per riga).
     *
     * @param colonne  i titoli della tabella, vuoto se non c'è
     * @param importi  le colonne dopo la prima sono importi, da allineare a destra
     * @param conTotale l'ultima riga è il totale
     */
    record Sezione(String titolo, String[] colonne, List<Riga> righe, boolean importi, boolean conTotale, String testo) {
        Sezione(String titolo, String testo) {
            this(titolo, new String[0], List.of(), false, false, testo);
        }
    }

    record Pagina(int anno, String sotto, List<Numero> numeri, List<Sezione> sezioni) {
    }

    // ------------------------------------------------------------------------------------------------ da dove viene il guadagno
    /** Le tipologie dei movimenti raccolte in poche voci. L'ordine è quello della tabella. */
    enum Categoria {
        VENDITE("Vendite e scambi"),
        SPESE("Spese pagate con cripto"),
        REWARD("Reward, cashback, staking e interessi"),
        COMMISSIONI("Commissioni pagate in cripto"),
        ALTRO("Altri movimenti");

        final String nome;

        Categoria(String nome) {
            this.nome = nome;
        }

        /** @param tipologia il tipo del movimento, com'è nella colonna 5 e nei righi archiviati del T/RT */
        static Categoria Di(String tipologia) {
            String t = tipologia == null ? "" : tipologia.trim().toUpperCase();
            if (MovimentiCrypto.IsCampo5Commissione(t)) return COMMISSIONI;
            if (t.contains("REWARD") || t.contains("CASHBACK") || t.equals("EARN") || t.contains("AIRDROP") || t.contains("INTERESS") || t.contains("REDDITO DA CAPITALE")) return REWARD;
            if (t.equals(MovimentiCrypto.CAMPO5_SPESA_CON_CARTA) || t.startsWith("CASHOUT") || t.startsWith("CASH OUT")) return SPESE;
            if (t.startsWith("SCAMBIO") || t.startsWith("VENDITA") || t.startsWith("ACQUISTO")) return VENDITE;
            return ALTRO;
        }
    }

    /**
     * Il guadagno dell'anno per categoria.
     *
     * @param voci         {@code {corrispettivi, costi, guadagno}}, solo le categorie che hanno qualcosa
     * @param totale       i tre totali della dichiarazione archiviata
     * @param soloGuadagno i movimenti di adesso non danno più quei totali: di ogni categoria si sa solo il guadagno archiviato
     */
    record Guadagno(Map<Categoria, BigDecimal[]> voci, BigDecimal[] totale, boolean soloGuadagno) {
    }

    /**
     * Da dove viene il guadagno del T/RT archiviato dell'anno.
     *
     * @return {@code null} se l'anno non ha un T/RT archiviato con i suoi totali
     */
    static Guadagno DaDove(int anno, List<Dichiarazioni.Dichiarazione> elenco, Collection<String[]> movimenti) {
        Dichiarazioni.Dichiarazione rt = Principale_Versamenti.Scegli(elenco, Dichiarazioni.Famiglia.RT, anno);
        BigDecimal[] ck = Principale_Riporti.CorrispettiviECostiArchiviati(elenco, anno);
        BigDecimal netto = Principale_Riporti.NettoArchiviato(elenco, anno);
        if (rt == null || ck == null || netto == null) return null;
        BigDecimal[] totale = {ck[0], ck[1], netto};
        Map<Categoria, BigDecimal[]> voci = new EnumMap<>(Categoria.class);
        String inizio = anno + "-";
        for (String[] v : movimenti) {
            if (v == null || v.length <= 33 || v[1] == null || !v[1].startsWith(inizio)) continue;
            BigDecimal vendita = Principale_Dashboard.Contributo(Principale_Dashboard.Voce.CORRISPETTIVI, v);
            if (vendita == null) continue;
            BigDecimal[] x = voci.computeIfAbsent(Categoria.Di(v[5]), k -> Zero());
            x[0] = x[0].add(vendita);
            x[1] = x[1].add(OZero(Principale_Dashboard.Contributo(Principale_Dashboard.Voce.COSTI, v)));
            x[2] = x[2].add(OZero(Principale_Dashboard.Contributo(Principale_Dashboard.Voce.NETTO, v)));
        }
        boolean uguali = true;
        for (int i = 0; i < 3; i++) {
            BigDecimal somma = BigDecimal.ZERO;
            for (BigDecimal[] x : voci.values()) somma = somma.add(x[i]);
            if (somma.subtract(totale[i]).abs().compareTo(TOLLERANZA) > 0) uguali = false;
        }
        if (!uguali) {
            voci.clear();
            for (Map<String, String> r : rt.Righi) {
                BigDecimal p = Principale_Versamenti.Numero(r.get("Plusvalenza"));
                if (p == null) continue;
                BigDecimal[] x = voci.computeIfAbsent(Categoria.Di(r.get("Tipologia")), k -> Zero());
                x[2] = x[2].add(p);
            }
        }
        voci.values().removeIf(x -> Vuoto(x[0]) && Vuoto(x[1]) && Vuoto(x[2]));
        return new Guadagno(voci, totale, !uguali);
    }

    /** Gli euro entrati e usciti nell'anno, gli stessi delle schede della Dashboard, con i movimenti non classificati che ne restano fuori. */
    static Principale_Dashboard.Capitale Liquidita(int anno, Collection<String[]> movimenti) {
        String inizio = anno + "-";
        List<String[]> suoi = movimenti.stream().filter(v -> v != null && v.length > 1 && v[1] != null && v[1].startsWith(inizio)).toList();
        Principale_Dashboard.RigaAnno r = Principale_Dashboard.Calcola(suoi, Map.of()).anno(anno);
        return r != null ? r.capitale() : new Principale_Dashboard.Capitale(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO);
    }

    // ------------------------------------------------------------------------------------------------ la composizione
    /**
     * Legge tutto quello che serve e compone la pagina. Il valore delle cripto si calcola su tutto il registro, solo con i prezzi già nel programma: va chiamata <b>fuori
     * dall'EDT</b>.
     */
    static Pagina Prepara(int anno, Principale_MieDichiarazioni.Dati d, Principale_RiepilogoCompilazione.Modello modello) {
        Principale_Dashboard.ValoreAnno valore = null;
        try {
            valore = Principale_Dashboard.CalcolaValore(anno, d.oggi(), false);
        } catch (RuntimeException e) {
            //senza il valore la pagina c'è lo stesso, e dice che manca
            LoggerGC.ScriviErrore(e);
        }
        return Componi(anno, d, modello, new ArrayList<>(Principale.MappaCryptoWallet.values()), valore, DatabaseH2.Pers_GruppoAlias_LeggiTabella());
    }

    /**
     * @param modello il modello scelto, {@code null} se non lo è ancora
     * @param valore  il valore delle cripto a inizio e fine anno, {@code null} se non si è potuto calcolare
     * @param alias   i nomi dati ai gruppi wallet
     */
    static Pagina Componi(int anno, Principale_MieDichiarazioni.Dati d, Principale_RiepilogoCompilazione.Modello modello, Collection<String[]> movimenti,
            Principale_Dashboard.ValoreAnno valore, Map<String, String[]> alias) {
        Principale_MieDichiarazioni.Riquadro r = null;
        for (Principale_MieDichiarazioni.Riquadro x : Principale_MieDichiarazioni.Esamina(d)) if (x.anno() == anno) r = x;
        Guadagno g = DaDove(anno, d.elenco(), movimenti);
        Principale_Dashboard.Capitale euro = Liquidita(anno, movimenti);
        Dichiarazioni.Dichiarazione rt = Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RT, anno);
        Dichiarazioni.Dichiarazione rw = Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RW, anno);

        List<Sezione> s = new ArrayList<>();
        if (g != null) {
            s.add(SezioneGuadagno(g, rt.Opzioni.get(Principale_RT_Opzioni.SCAMBI)));
            Sezione imposta = SezioneImposta(anno, d, g, r);
            if (imposta != null) s.add(imposta);
            if (g.totale()[2].signum() < 0) s.add(SezionePerdita(anno, g));
        }
        BigDecimal derivati = Principale_Riporti.DerivatiArchiviati(d.elenco(), anno);
        if (!Vuoto(derivati)) {
            s.add(new Sezione("I contratti derivati", "Il risultato dell'anno sui derivati è di " + Euro(derivati) + " euro."
                    + "\nÈ un reddito diverso dal guadagno sulle cripto: non è sommato qui sopra e nel modulo ha righi suoi."));
        }
        s.add(SezioneValore(valore, rw, alias));
        s.add(SezioneLiquidita(euro));
        if (g != null && valore != null && valore.fine() != null) {
            Sezione perche = SezionePerche(g.totale()[2], valore.fine().subtract(valore.inizio()), euro.nettoAnno());
            if (perche != null) s.add(perche);
        }
        s.add(SezioneManca(r, rt, rw));
        s.add(SezioneParole(g, rw != null));
        return new Pagina(anno, "Il " + anno + " delle tue cripto-attività in parole semplici.", Numeri(anno, d, g, valore, r, modello), s);
    }

    private static List<Numero> Numeri(int anno, Principale_MieDichiarazioni.Dati d, Guadagno g, Principale_Dashboard.ValoreAnno valore, Principale_MieDichiarazioni.Riquadro r,
            Principale_RiepilogoCompilazione.Modello modello) {
        List<Numero> n = new ArrayList<>();
        if (g == null) n.add(new Numero("Guadagno dell'anno", "n.d.", "Il T/RT dell'anno è ancora da preparare."));
        else n.add(new Numero(g.totale()[2].signum() < 0 ? "Perdita dell'anno" : "Guadagno dell'anno", Euro(g.totale()[2].abs()) + " €",
                    "Quello che hai venduto, scambiato, speso o ricevuto, tolto quanto ti era costato."));
        if (valore == null || valore.fine() == null) n.add(new Numero("Valore al 31 dicembre", "n.d.", "Non si è potuto calcolare."));
        else n.add(new Numero("Valore al 31 dicembre", Euro(valore.fine()) + " €", "Era " + Euro(valore.inizio()) + " € il 1° gennaio."));

        BigDecimal cripto = null, derivati = null, bollo = null;
        if (r != null) for (Principale_MieDichiarazioni.Riga x : r.risultato()) {
            if ("1715".equals(x.codice())) cripto = x.importo();
            if ("1100".equals(x.codice())) derivati = x.importo();
            if (x.voce() == SpiegazioniRighi.Voce.RW8_COL1) bollo = x.importo();
        }
        if (cripto == null && derivati == null && bollo == null) {
            n.add(new Numero("Imposte dell'anno", "n.d.", "I quadri dell'anno sono ancora da preparare."));
            return n;
        }
        List<String> parti = new ArrayList<>();
        if (!Vuoto(cripto)) parti.add(Euro(cripto) + " € sul guadagno");
        if (!Vuoto(derivati)) parti.add(Euro(derivati) + " € sui derivati");
        if (!Vuoto(bollo)) parti.add(Euro(bollo) + " € di bollo");
        //L'imposta sui derivati il programma la calcola solo per alcuni anni (Principale_RedditiFinanziari): negli altri il totale è più basso, e si dice
        boolean mancaDerivati = derivati == null && OZero(Principale_Riporti.DerivatiArchiviati(d.elenco(), anno)).signum() > 0;
        String sotto = !parti.isEmpty() ? Elenco(parti) + "." : cripto == null || bollo == null || mancaDerivati ? "" : "Non risulta niente da versare.";
        if (cripto == null) sotto += " Manca quella sul guadagno.";
        else if (Vuoto(cripto) && g != null && !Vuoto(g.totale()[2])) {
            sotto += g.totale()[2].signum() < 0 ? " Sulla perdita non c'è imposta." : CopertaDalCredito(anno, d) ? " L'imposta sul guadagno è coperta dal credito dell'anno prima."
                    : " Sul guadagno non c'è imposta.";
        }
        if (mancaDerivati) sotto += " Manca quella sui derivati, che per il " + anno + " il programma non calcola.";
        if (bollo == null) sotto += " Manca il bollo.";
        if (AncoraDaCompletare(r)) sotto += " Possono cambiare con i dati che mancano.";
        else if (modello == Principale_RiepilogoCompilazione.Modello.M730) sotto += " Con il 730 le calcola chi ti assiste.";
        n.add(new Numero("Imposte dell'anno", Euro(OZero(cripto).add(OZero(derivati)).add(OZero(bollo))) + " €", sotto.strip()));
        return n;
    }

    /** @return {@code true} se un'imposta sul guadagno c'è, ma l'ha già pagata un credito degli anni prima: è diverso da non averne */
    private static boolean CopertaDalCredito(int anno, Principale_MieDichiarazioni.Dati d) {
        Principale_Riporti.Righi x = Principale_MieDichiarazioni.RighiCripto(anno, d);
        return x != null && !Vuoto(x.rt89()) && !Vuoto(x.rt45());
    }

    /** @return {@code true} se manca qualcosa da cui dipendono gli importi: l'imposta da confermare no, è quella già calcolata */
    private static boolean AncoraDaCompletare(Principale_MieDichiarazioni.Riquadro r) {
        return r.attesa() != null || !r.usoProposto().isEmpty() || r.domande().stream().anyMatch(q -> !Principale_MieDichiarazioni.SecondoTempo(q.tipo()));
    }

    // ------------------------------------------------------------------------------------------------ le sezioni
    private static Sezione SezioneGuadagno(Guadagno g, String scambi) {
        boolean perdita = g.totale()[2].signum() < 0;
        String colonna = perdita ? "Guadagno o perdita" : "Guadagno";
        List<Riga> righe = new ArrayList<>();
        for (Map.Entry<Categoria, BigDecimal[]> e : g.voci().entrySet()) {
            BigDecimal[] x = e.getValue();
            String sotto = switch (e.getKey()) {
                case VENDITE -> Principale_RT_Opzioni.NON_RILEVANTI.equals(scambi) ? "Hai venduto per euro, oppure scambiato con una moneta elettronica (come USDC) o con un NFT."
                    : Principale_RT_Opzioni.RILEVANTI.equals(scambi) ? "Hai venduto per euro, oppure scambiato una cripto con un'altra."
                    : "Hai venduto per euro, oppure fatto uno scambio che conta come una vendita.";
                case SPESE -> "Pagare con una cripto è come venderla: conta la differenza con quanto ti era costata.";
                case REWARD -> "Le ricevi senza pagarle, quindi contano al valore del giorno in cui arrivano.";
                case COMMISSIONI -> "Anche una commissione è una cripto che esce: conta la differenza con quanto ti era costata.";
                case ALTRO -> "Per esempio prelievi, prestiti chiusi o rimborsi di una piattaforma fallita.";
            };
            righe.add(g.soloGuadagno() ? new Riga(e.getKey().nome, sotto, Euro(x[2])) : new Riga(e.getKey().nome, sotto, Euro(x[0]), Euro(x[1]), Euro(x[2])));
        }
        BigDecimal[] t = g.totale();
        righe.add(g.soloGuadagno() ? new Riga("Totale", "", Euro(t[2])) : new Riga("Totale", "", Euro(t[0]), Euro(t[1]), Euro(t[2])));
        List<String> testo = new ArrayList<>();
        if (Principale_RT_Opzioni.NON_RILEVANTI.equals(scambi) && g.voci().containsKey(Categoria.VENDITE)) {
            testo.add("Gli scambi fra due cripto dello stesso tipo, per esempio BTC con ETH, non sono in tabella: con le opzioni scelte contano solo quando vendi.");
        }
        if (g.soloGuadagno()) testo.add("I movimenti sono cambiati dopo il calcolo: questi sono i valori della dichiarazione, senza il dettaglio di corrispettivi e costi.");
        return new Sezione(perdita ? "Da dove viene la perdita" : "Da dove viene il guadagno",
                g.soloGuadagno() ? new String[] {"Che cosa hai fatto", colonna} : new String[] {"Che cosa hai fatto", "Quanto valeva", "Ti era costato", colonna},
                righe, true, true, String.join("\n", testo));
    }

    /** Dal guadagno all'imposta: solo se in mezzo c'è qualcosa (la soglia dei 2.000 euro, una perdita o un credito degli anni prima). */
    private static Sezione SezioneImposta(int anno, Principale_MieDichiarazioni.Dati d, Guadagno g, Principale_MieDichiarazioni.Riquadro r) {
        Principale_Riporti.Righi x = Principale_MieDichiarazioni.RighiCripto(anno, d);
        BigDecimal netto = Principale_Riporti.NettoArrotondato(g.totale()[0], g.totale()[1]);
        if (x == null || x.rt90() == null || netto.signum() <= 0) return null;
        boolean soglia = Principale_Riporti.AnnoConSoglia(anno), perdite = x.rt43().signum() > 0, credito = x.rt45().signum() > 0;
        if (!soglia && !perdite && !credito) return null;
        List<Riga> righe = new ArrayList<>();
        righe.add(new Riga("Guadagno dell'anno", "", Euro(netto)));
        if (soglia) righe.add(new Riga("Primi 2.000 euro", "Nel 2023 e nel 2024 non pagano imposta.", Euro(x.rt57().subtract(netto))));
        if (perdite) righe.add(new Riga("Perdite degli anni prima", "Si tolgono dal guadagno prima di calcolare l'imposta.", Euro(x.rt43().negate())));
        righe.add(new Riga("Parte su cui si paga", "", Euro(x.rt88())));
        righe.add(new Riga("Imposta del 26%", "", Euro(x.rt89())));
        if (credito) righe.add(new Riga("Credito dell'anno prima", "Imposta che avevi pagato in più.", Euro(x.rt45().negate())));
        righe.add(new Riga("Imposta da versare", "", Euro(x.rt90())));
        return new Sezione("Dal guadagno all'imposta", new String[] {"Passaggio", "Euro"}, righe, true, true,
                "Sul modulo questi importi sono in euro interi." + (r != null && AncoraDaCompletare(r) ? "\nPossono cambiare con i dati che mancano, elencati più sotto." : ""));
    }

    private static Sezione SezionePerdita(int anno, Guadagno g) {
        BigDecimal netto = Principale_Riporti.NettoArrotondato(g.totale()[0], g.totale()[1]);
        BigDecimal riporta = Principale_Riporti.Riportabile(Principale_Riporti.Gruppo.CRIPTO, anno, netto);
        String testo = "Su una perdita non si paga l'imposta del 26%.";
        if (riporta.signum() > 0) {
            testo += "\nSe è indicata nella dichiarazione, " + (Principale_Riporti.AnnoConSoglia(anno) ? "la parte oltre i 2.000 euro, cioè " + Euro(riporta) + " euro, si può" : "si può")
                    + " togliere dai guadagni sulle cripto degli anni dopo, fino al " + Principale_Riporti.UltimoAnno(anno) + ".";
        } else if (Principale_Riporti.AnnoConSoglia(anno)) {
            testo += "\nNel " + anno + " si porta negli anni dopo solo la parte oltre i 2.000 euro, quindi qui niente.";
        }
        return new Sezione("Che cosa succede alla perdita", testo);
    }

    /** @param rw il W/RW archiviato, {@code null} se manca: serve a spiegare perché i suoi totali possono essere diversi */
    private static Sezione SezioneValore(Principale_Dashboard.ValoreAnno valore, Dichiarazioni.Dichiarazione rw, Map<String, String[]> alias) {
        String titolo = "Dove sono le tue cripto e quanto valevano";
        if (valore == null || valore.fine() == null) return new Sezione(titolo, "Il valore delle cripto a inizio e fine anno non si è potuto calcolare.");
        List<Map.Entry<String, BigDecimal[]>> gruppi = new ArrayList<>();
        for (Map.Entry<String, Principale_Dashboard.Composizione> e : valore.perGruppo().entrySet()) {
            gruppi.add(Map.entry(e.getKey(), new BigDecimal[] {OZero(valore.inizioPerGruppo().get(e.getKey())), e.getValue().Totale()}));
        }
        gruppi.sort(Comparator.comparing((Map.Entry<String, BigDecimal[]> e) -> e.getValue()[1]).reversed()
                .thenComparing(Comparator.comparing((Map.Entry<String, BigDecimal[]> e) -> e.getValue()[0]).reversed()));
        List<Riga> righe = new ArrayList<>();
        List<Map.Entry<String, BigDecimal[]>> piccoli = new ArrayList<>();
        BigDecimal[] altri = {BigDecimal.ZERO, BigDecimal.ZERO};
        for (Map.Entry<String, BigDecimal[]> e : gruppi) {
            BigDecimal[] x = e.getValue();
            if (x[0].signum() == 0 && x[1].signum() == 0) continue;
            if (x[0].max(x[1]).compareTo(BigDecimal.ONE) < 0) {
                piccoli.add(e);
                altri[0] = altri[0].add(x[0]);
                altri[1] = altri[1].add(x[1]);
                continue;
            }
            righe.add(RigaValore(NomeGruppo(e.getKey(), alias), x[0], x[1]));
        }
        if (piccoli.size() == 1) righe.add(RigaValore(NomeGruppo(piccoli.get(0).getKey(), alias), altri[0], altri[1]));
        else if (!piccoli.isEmpty()) righe.add(RigaValore("Altri " + piccoli.size() + ", meno di 1 euro ciascuno", altri[0], altri[1]));
        righe.add(RigaValore("Totale", valore.inizio(), valore.fine()));

        List<String> testo = new ArrayList<>();
        testo.add("Una differenza può venire dai prezzi, da cripto spostate fra i tuoi wallet, da vendite o da nuovi acquisti.");
        if (valore.senzaPrezzo() > 0) testo.add(SenzaPrezzo(valore));
        if (valore.negative() > 0) testo.add(valore.negative() == 1 ? "Una moneta ha una giacenza negativa ed è contata zero." : valore.negative() + " monete hanno una giacenza negativa e sono contate zero.");
        String confronto = ConfrontoRw(valore, rw);
        if (!confronto.isEmpty()) testo.add(confronto);
        return new Sezione(titolo, new String[] {"Wallet o exchange", "1° gennaio", "31 dicembre", "Differenza"}, righe, true, true, String.join("\n", testo));
    }

    /** Quanti euro nuovi sono entrati nell'anno, quanti ne sono usciti e la differenza. */
    private static Sezione SezioneLiquidita(Principale_Dashboard.Capitale c) {
        String titolo = "Quanti euro hai messo e quanti ne hai tolti";
        int fuori = c.prelieviNonClassificati() + c.depositiNonClassificati();
        String resta = fuori == 0 ? "" : (fuori == 1 ? "\nResta fuori un movimento senza classificazione, per " : "\nRestano fuori " + fuori + " movimenti senza classificazione, per ")
                + Euro(c.valorePrelieviNonClassificati().add(c.valoreDepositiNonClassificati())) + " euro: possono essere acquisti o spese.";
        if (Vuoto(c.investito()) && Vuoto(c.cashout())) return new Sezione(titolo, "Nell'anno non sono entrati né usciti euro." + resta);
        //fra i due importi che si leggono, come per i wallet
        BigDecimal differenza = Due(c.investito()).subtract(Due(c.cashout()));
        List<Riga> righe = List.of(
                new Riga("Nuova liquidità investita", "Gli euro versati e le cripto comprate direttamente con carta o contanti.", Euro(c.investito())),
                new Riga("Cashout e spese", "Gli euro ritirati, le cripto usate per pagare e le spese con carta.", Euro(c.cashout())),
                new Riga("Differenza", differenza.signum() > 0 ? "Hai messo più di quanto hai tolto." : differenza.signum() < 0 ? "Hai tolto più di quanto hai messo." : "Hai messo quanto hai tolto.", Euro(differenza)));
        return new Sezione(titolo, new String[] {"Nell'anno", "Euro"}, righe, true, true,
                "Gli scambi fra cripto, i passaggi fra i tuoi wallet e le commissioni non ci sono." + resta + "\nÈ un dato informativo, nella dichiarazione non si scrive.");
    }

    private static Riga RigaValore(String nome, BigDecimal inizio, BigDecimal fine) {
        //la differenza è fra i due importi che si leggono, o la riga sembrerebbe sbagliata di un centesimo
        return new Riga(nome, "", Euro(inizio), Euro(fine), Euro(Due(fine).subtract(Due(inizio))));
    }

    private static String SenzaPrezzo(Principale_Dashboard.ValoreAnno valore) {
        List<String> nomi = valore.composizione() == null ? List.of() : valore.composizione().senzaPrezzo();
        String quali = nomi.isEmpty() ? "\nManca a inizio anno, a fine anno ci sono tutti." : "\nA fine anno " + (nomi.size() == 1 ? "è " : "sono ") + (nomi.size() <= NOMI_MASSIMI ? Elenco(nomi)
                : String.join(", ", nomi.subList(0, NOMI_MASSIMI)) + " e altre " + (nomi.size() - NOMI_MASSIMI)) + ".";
        return (valore.senzaPrezzo() == 1 ? "Di una moneta manca il prezzo, e il suo valore non è compreso." : "Di " + valore.senzaPrezzo() + " monete manca il prezzo, e il loro valore non è compreso.") + quali;
    }

    /** Perché i totali del W/RW non sono questi, {@code ""} se coincidono o se il quadro manca. */
    private static String ConfrontoRw(Principale_Dashboard.ValoreAnno valore, Dichiarazioni.Dichiarazione rw) {
        if (rw == null) return "";
        BigDecimal inizio = Principale_Versamenti.Numero(rw.Totali.get(Principale_Dichiarazioni.TOT_RW_INIZIALE)), fine = Principale_Versamenti.Numero(rw.Totali.get(Principale_Dichiarazioni.TOT_RW_FINALE));
        if (inizio == null || fine == null) return "";
        boolean stessoInizio = inizio.subtract(valore.inizio()).abs().compareTo(UGUALI) <= 0, stessaFine = fine.subtract(valore.fine()).abs().compareTo(UGUALI) <= 0;
        if (stessoInizio && stessaFine) return "";
        if (Dichiarazioni.METODO_RW_SOLO_VALORI_INIZIO_FINE.equals(rw.Opzioni.get(Principale_Dichiarazioni.OPZIONE_METODO_RW)) && stessaFine && inizio.compareTo(valore.inizio()) > 0) {
            return "Nel quadro W/RW il valore iniziale è " + Euro(inizio) + " euro: comprende anche i wallet aperti durante l'anno, contati dal giorno in cui li hai aperti.";
        }
        return "Nel quadro W/RW i totali sono " + Euro(inizio) + " euro all'inizio e " + Euro(fine)
                + " alla fine.\nSono diversi da questi per il metodo di calcolo scelto, per i periodi di detenzione o perché i movimenti sono cambiati dopo.";
    }

    /**
     * Guadagno e valore che vanno in direzioni opposte: è la domanda che si fa chi non conosce le regole.
     *
     * @param messi gli euro investiti meno quelli usciti nell'anno
     */
    private static Sezione SezionePerche(BigDecimal netto, BigDecimal differenza, BigDecimal messi) {
        if (netto.abs().compareTo(BigDecimal.ONE) < 0 || differenza.abs().compareTo(BigDecimal.ONE) < 0 || netto.signum() == differenza.signum()) return null;
        boolean guadagno = netto.signum() > 0;
        String testo = "Il valore totale è " + (guadagno ? "sceso" : "salito") + " di " + Euro(differenza.abs()) + " euro, ma c'è " + (guadagno ? "un guadagno" : "una perdita") + " di " + Euro(netto.abs()) + " euro."
                + "\nNon è un errore."
                + "\nIl guadagno si conta quando vendi, scambi, spendi o ricevi una reward, e confronta il valore di quel giorno con quanto avevi pagato, anche anni prima."
                + "\n" + (guadagno ? "Il calo" : "L'aumento") + " di prezzo delle cripto che hai ancora non si conta finché non le vendi.";
        if (guadagno && messi.negate().compareTo(BigDecimal.ONE) >= 0) testo += "\nIl valore scende anche quando ritiri o spendi degli euro.";
        if (!guadagno && messi.compareTo(BigDecimal.ONE) >= 0) testo += "\nIl valore sale anche quando versi altri euro.";
        return new Sezione(guadagno ? "Perché c'è un guadagno se il valore è sceso" : "Perché c'è una perdita se il valore è salito", testo);
    }

    private static Sezione SezioneManca(Principale_MieDichiarazioni.Riquadro r, Dichiarazioni.Dichiarazione rt, Dichiarazioni.Dichiarazione rw) {
        List<Riga> righe = new ArrayList<>();
        boolean risposte = false;
        if (r != null) {
            for (Principale_MieDichiarazioni.Mancanza m : r.mancanze()) righe.add(new Riga((m.famiglia() == Dichiarazioni.Famiglia.RT ? "Il T/RT del " : "Il W/RW del ") + r.anno(), InRiga(m.testo())));
            if (r.attesa() != null) righe.add(new Riga("La dichiarazione del " + r.attesa(), "Va completata prima: i crediti e le perdite di quell'anno cambiano questa."));
            for (Principale_RiportiGuida.Domanda q : r.domande()) {
                righe.add(new Riga(q.titolo(), SpiegazioniRighi.PrimaFrase(q.testo())));
                risposte = true;
            }
            if (!r.usoProposto().isEmpty()) righe.add(new Riga("Le perdite degli anni prima da usare", "Resta da registrare quanta parte se ne usa in questa dichiarazione."));
        }
        if (rt != null && !rt.Errori.isBlank()) righe.add(new Riga("Errori nel T/RT", InRiga(rt.Errori)));
        if (rw != null && !rw.Errori.isBlank()) righe.add(new Riga("Errori nel W/RW", InRiga(rw.Errori)));
        boolean presentata = rt != null && rw != null && rt.Definitiva && rw.Definitiva;
        if (righe.isEmpty()) {
            return new Sezione(presentata ? "A che punto è" : "Che cosa manca prima di presentarla", presentata ? "Il T/RT e il W/RW sono già segnati come presentati, e non manca niente."
                    : "Le risposte ci sono tutte e nei due quadri non ci sono errori da correggere.");
        }
        return new Sezione(presentata ? "Che cosa manca" : "Che cosa manca prima di presentarla", new String[] {"Da completare"}, righe, false, false,
                risposte ? "Le risposte si danno nella scheda Le mie dichiarazioni, con il pulsante Rispondi." : "");
    }

    private static Sezione SezioneParole(Guadagno g, boolean conRw) {
        List<Riga> p = new ArrayList<>();
        p.add(new Riga("Guadagno", "", "Nel modulo si chiama plusvalenza: quanto valeva una cripto quando l'hai venduta, meno quanto ti era costata.\nSe è negativo si chiama minusvalenza."));
        p.add(new Riga("Ti era costato", "", "Il prezzo pagato per le cripto uscite.\nSi contano per prime quelle comprate per ultime (metodo LIFO)."));
        if (g != null && g.voci().containsKey(Categoria.VENDITE)) p.add(new Riga("Moneta elettronica", "", "Una cripto che vale quanto una moneta ufficiale, per esempio USDC per il dollaro o EURC per l'euro."));
        if (g != null && g.voci().containsKey(Categoria.REWARD)) p.add(new Riga("Reward", "", "Cripto ricevute senza comprarle: premi, interessi, cashback, staking."));
        if (conRw) p.add(new Riga("Bollo", "", "L'imposta sul valore delle cripto, il 2 per mille all'anno.\nSi paga anche se non hai venduto niente.\nDove l'ha già trattenuto l'exchange non si paga di nuovo."));
        return new Sezione("Le parole usate qui", new String[] {"Parola", "Che cosa vuol dire"}, p, false, false, "");
    }

    // ------------------------------------------------------------------------------------------------ piccole cose
    /** Il nome che l'utente dà al gruppo, senza il numero: {@code "Wallet 05 ( Crypto.com App )"} è {@code "Crypto.com App"}. Senza un nome resta {@code "Wallet 05"}. */
    static String NomeGruppo(String gruppo, Map<String, String[]> alias) {
        String[] a = alias == null ? null : alias.get(gruppo);
        return a == null || a.length < 2 || a[1] == null || a[1].isBlank() ? gruppo : a[1].trim();
    }

    private static String InRiga(String t) {
        String x = t.replace('\n', ' ').replaceAll("\\s+", " ").trim();
        return x.isEmpty() ? x : Character.toUpperCase(x.charAt(0)) + x.substring(1);
    }

    /** «a, b e c». */
    private static String Elenco(List<String> l) {
        return l.size() < 2 ? String.join("", l) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
    }

    private static BigDecimal[] Zero() {
        return new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
    }

    private static BigDecimal OZero(BigDecimal b) {
        return b == null ? BigDecimal.ZERO : b;
    }

    /** @return {@code true} se manca o al centesimo vale zero */
    private static boolean Vuoto(BigDecimal b) {
        return b == null || Due(b).signum() == 0;
    }

    private static BigDecimal Due(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP);
    }

    static String Euro(BigDecimal b) {
        String t = FormatoNumeri.Formatta(Due(b).toPlainString(), FormatoNumeri.Tipo.EURO);
        return t == null ? Due(b).toPlainString() : t;
    }
}
