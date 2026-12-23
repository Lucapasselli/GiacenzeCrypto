package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * I PDF dei quadri W, RW, T e RT, da una {@linkplain FotografiaQuadri fotografia} dei valori calcolati e dai righi compilati con le risposte
 * (23/12/2026). Prima stavano in {@link Principale} e leggevano le tabelle e le caselle a video: qui non c'è niente di Swing, quindi gli
 * stessi PDF si possono riscrivere senza ricalcolare il quadro quando cambia solo una risposta. Nessun dialogo e nessuna scrittura oltre al
 * file chiesto.
 */
public final class Principale_StampaQuadri {

    private Principale_StampaQuadri() {
    }

    /**
     * Quello che le risposte aggiungono ai PDF di un quadro.
     *
     * @param rt     i righi del quadro T/RT, {@code null} per il W/RW o se il calcolo non è riuscito
     * @param rw8    il rigo W8/RW8, {@code null} per il T/RT o se il calcolo non è riuscito
     * @param rx     i righi del quadro RX, {@code null} se non si stampano
     * @param manca  quello che manca perché i righi siano tutti compilati: non vuoto, i PDF escono con la scritta INCOMPLETA
     * @param impronta il valore di {@link Dichiarazioni.Dichiarazione#ImprontaRighi}, vuoto se il calcolo non è riuscito
     */
    public record Righi(Principale_RighiStampa.Rt rt, Principale_RighiStampa.Rw8 rw8, Principale_RighiStampa.Rx rx, List<String> manca, String impronta) {

        /** @return gli stessi righi con in più, se {@code errori}, i movimenti da correggere fra le cose che mancano */
        public Righi ConErrori(boolean errori) {
            if (!errori) return this;
            List<String> m = new ArrayList<>(manca);
            m.add(Principale_Dichiarazioni.MANCA_ERRORI);
            return new Righi(rt, rw8, rx, m, impronta);
        }
    }

    /**
     * I righi che i PDF del quadro compilano con le risposte. Un errore nel calcolo non ferma la stampa: i righi restano vuoti e la copertina
     * lo dice.
     *
     * @param fam il quadro, T/RT o W/RW
     * @param d   i dati, con la dichiarazione che si stampa al posto di quella archiviata ({@link Principale_MieDichiarazioni#ConBozza})
     */
    public static Righi CalcolaRighi(Dichiarazioni.Famiglia fam, int anno, Principale_MieDichiarazioni.Dati d) {
        try {
            if (fam == Dichiarazioni.Famiglia.RT) {
                Principale_RighiStampa.Rt rt = Principale_RighiStampa.CalcolaRT(anno, d);
                Principale_RighiStampa.Rx rx = Principale_RighiStampa.CalcolaRx(anno, d, rt, null);
                List<String> manca = Principale_RighiStampa.MancaRT(anno, d);
                return new Righi(rt, null, rx, manca, Principale_RighiStampa.ImprontaRT(rt, manca, rx));
            }
            Principale_RighiStampa.Rw8 rw8 = Principale_RighiStampa.CalcolaRw8(anno, d);
            Principale_RighiStampa.Rx rx = Principale_RighiStampa.CalcolaRx(anno, d, null, rw8);
            List<String> manca = Principale_RighiStampa.MancaRW(anno, d, rw8);
            return new Righi(null, rw8, rx, manca, Principale_RighiStampa.ImprontaRW(rw8, manca, rx));
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            return new Righi(null, null, null, List.of(Principale_Dichiarazioni.MANCA_CALCOLO_RIGHI), "");
        }
    }

    private static String Adesso() {
        return new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(new java.util.Date());
    }

    private static String Immagine(String nome) {
        return VarStatiche.getPathImmagini() + nome;
    }

    /** All'euro, come vuole il modulo. */
    private static String Euro(String valore) {
        return new BigDecimal(valore).setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    /** Come {@link #Euro} con lo zero che diventa 1, perché il software dell'Agenzia non lo accetta. */
    private static String EuroMaiZero(String valore) {
        String e = Euro(valore);
        return e.equals("0") ? "1" : e;
    }

    /** I giorni sul modulo: 366 di un anno bisestile diventa 365, perché il software dell'Agenzia non accetta 366. */
    static String Giorni(String giorni) {
        return new BigDecimal(giorni).compareTo(new BigDecimal("365")) >= 0 ? "365" : Euro(giorni);
    }

    /** La pagina del quadro RX, se il modulo dell'anno c'è e ha qualcosa da scrivere. */
    private static void StampaRx(Stampe stampa, int anno, Principale_RighiStampa.Rx rx) {
        if (rx == null || rx.anno() != anno || !rx.Presente() || Principale_RighiStampa.ModuloRx(anno) == null) return;
        stampa.NuovaPagina();
        stampa.ContestoPagina("Quadro RX - anno " + anno, false);
        stampa.AggiungiRX(Immagine(Principale_RighiStampa.ModuloRx(anno)), rx, rx.note());
    }

    // ------------------------------------------------------------------------------------------------ W e RW
    /**
     * Scrive il PDF del quadro W o RW.
     *
     * @param percorso il file da scrivere
     * @param quadroW {@code true} per il quadro W (730), {@code false} per il quadro RW (Redditi PF)
     * @throws IOException se il PDF non risulta scritto o la stampa si interrompe
     */
    public static void ScriviRW(String percorso, FotografiaQuadri.Rw f, Righi righi, boolean quadroW) throws IOException {
        String quadro = quadroW ? "W" : "RW";
        try {
            int anno = f.anno();
            String nome = "Quadro " + quadro, sottotitolo = nome + " - anno d'imposta " + anno;
            Principale_RighiStampa.Rw8 rw8 = righi.rw8() != null && righi.rw8().anno() == anno ? righi.rw8() : null;
            Stampe stampa = new Stampe(percorso);
            if (!quadroW && rw8 != null) stampa.ImpostaRighiRW8(rw8);
            //Da attivare prima di ApriDocumento()
            stampa.AttivaVesteGrafica("QUADRO " + quadro, String.valueOf(anno));
            stampa.ImpostaMancanze(righi.manca());
            stampa.ApriDocumento();
            stampa.AggiungiCopertina(nome, "Cripto-attività", String.valueOf(anno), Adesso());
            if (!f.avvisoDerivati().isEmpty()) {
                stampa.NuovaPaginaTesto("Avviso derivati - anno " + anno, "Movimenti su derivati", sottotitolo);
                stampa.AggiungiHtml(f.avvisoDerivati());
            }
            stampa.NuovaPagina();
            stampa.ContestoPagina("QUADRO " + quadro + " - cripto-attività - anno " + anno + " - Foglio 1", !quadroW);

            //Quanti righi cripto sono usciti: i righi FIAT proseguono la numerazione
            int cripto = quadroW ? StampaModuliW(stampa, f) : StampaModuliRW(stampa, f);
            if (quadroW) {
                //Il rigo W8 con le colonne che le risposte compilano, sulla striscia del modello, e sotto le istruzioni. Il 2023 aveva solo la
                //colonna 7, che il programma non calcola: resta la pagina delle note
                boolean conRigoW8 = anno >= 2024 && rw8 != null && rw8.Colonna(1) != null;
                String titolo = conRigoW8 ? "Rigo W8" : "Note relative al rigo W8";
                stampa.NuovaPaginaTesto(titolo + " - anno " + anno, titolo, sottotitolo);
                if (conRigoW8) {
                    stampa.AggiungiRigoW8(Immagine("QuadroW8_2024.png"), rw8);
                    stampa.AggiungiHtml(Principale_RighiStampa.NoteHtml(Principale_RighiStampa.NoteW8(rw8)));
                }
                stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.W8, String.valueOf(anno)));
                stampa.NuovaPaginaTesto("Note di compilazione - anno " + anno, "Note di compilazione", sottotitolo);
                stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.W, String.valueOf(anno)));
            } else {
                stampa.NuovaPaginaTesto("Note relative al rigo RW8 - anno " + anno, "Note relative al rigo RW8", sottotitolo);
                stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.RW8, String.valueOf(anno)));
                if (rw8 != null) stampa.AggiungiHtml(Principale_RighiStampa.NoteHtml(rw8.note()));
                stampa.NuovaPaginaTesto("Note di compilazione - anno " + anno, "Note di compilazione", sottotitolo);
                stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.RW, String.valueOf(anno)));
                StampaRx(stampa, anno, righi.rx());
            }

            stampa.NuovaPaginaTesto("Opzioni di calcolo - anno " + anno, "Opzioni scelte per il calcolo", "Quadro W/RW - anno d'imposta " + anno);
            for (String testo : f.opzioni()) stampa.AggiungiHtml(testo);

            StampaFiat(stampa, f, cripto, quadroW);
            if (!f.derivati().isEmpty()) {
                stampa.NuovaPaginaTesto(nome + " - contratti derivati (codice 9) - anno " + anno, "Contratti derivati (codice 9)", sottotitolo);
                stampa.AggiungiHtml(f.derivati());
            }
            if (!stampa.ScriviPDF(false)) throw new IOException("il PDF del quadro " + quadro + " non risulta scritto");
        } catch (RuntimeException ex) {
            throw new IOException("errore nel PDF del quadro " + quadro + ": " + ex, ex);
        }
    }

    /** Il nome del gruppo wallet, fra parentesi nella tabella. */
    private static String Gruppo(FotografiaQuadri.RigoRw r) {
        return r.nome().split("\\(")[1].split("\\)")[0].trim();
    }

    /** Nel quadro W un valore sotto l'euro si arrotonda per eccesso: a zero il rigo sparirebbe. */
    private static String EuroW(String valore) {
        return new BigDecimal(valore).setScale(0, valore.contains("0.") ? RoundingMode.UP : RoundingMode.HALF_UP).toPlainString();
    }

    /** I moduli del quadro W con i righi cripto, cinque per foglio. */
    private static int StampaModuliW(Stampe stampa, FotografiaQuadri.Rw f) {
        int sulFoglio = 0, totale = 0, foglio = 1;
        stampa.DistanziatoreTestata();
        for (FotografiaQuadri.RigoRw r : f.righi()) {
            //FIAT e derivati hanno pagine loro
            if (!r.Cripto()) continue;
            String iniziale = EuroW(r.valoreIniziale()), finale = EuroW(r.valoreFinale());
            if (finale.equals("0") && !iniziale.equals("0")) finale = "1";
            if (iniziale.equals("0") && finale.equals("0")) continue;
            if (sulFoglio == 5) {
                stampa.NuovaPagina();
                foglio++;
                stampa.ContestoPagina("QUADRO W - cripto-attività - anno " + f.anno() + " - Foglio " + foglio, false);
                stampa.DistanziatoreTestata();
                sulFoglio = 0;
            }
            sulFoglio++;
            totale++;
            //Le date del periodo, altrimenti due righi dello stesso gruppo sarebbero uguali
            stampa.AggiungiEtichettaGruppo("W" + sulFoglio, Gruppo(r), r.periodo().isEmpty() ? "" : " - " + r.periodo(),
                    r.errori() ? "Attenzione! Ci sono degli errori da correggere!" : "");
            String giorni = Giorni(r.giorni());
            if (r.bolloPagato()) giorni = f.giorniVuotiConBollo() ? "" : "(" + giorni + ")*";
            stampa.AggiungiQuadroW(Immagine(sulFoglio == 1 ? "QuadroW_2023_Titolo.png" : "QuadroW_2023.png"), String.valueOf(sulFoglio), iniziale, finale, giorni);
        }
        return totale;
    }

    /** I cinque righi di un modulo RW, da riempire e stampare. */
    private static final class FoglioRw {
        final String[] iniziali = new String[5], finali = new String[5], giorni = new String[5], imposta = new String[5], nomi = new String[5],
                note = new String[5], codici = new String[5], stati = new String[5];
        //Il regime va passato esplicitamente: Stampe lo dedurrebbe dal codice bene («14» = solo monitoraggio), che non è più vero da quando
        //sulla liquidità si liquida l'IVAFE
        final boolean[] monitoraggio = new boolean[5];
        int usati = 0;

        private static String Modulo(int anno) {
            return Immagine(anno >= 2025 ? "QuadroRW_2025.pdf" : anno == 2024 ? "QuadroRW_2024.jpg" : "QuadroRW_2023.jpg");
        }

        void Cripto(Stampe stampa, int anno, int foglio, String impostaTotale) {
            if (anno >= 2025) stampa.AggiungiQuadroRW2025(Modulo(anno), String.valueOf(usati), iniziali, finali, giorni, imposta, nomi, note, foglio, impostaTotale);
            else stampa.AggiungiQuadroRW(Modulo(anno), String.valueOf(usati), iniziali, finali, giorni, imposta, nomi, note, foglio, impostaTotale);
        }

        void Fiat(Stampe stampa, int anno, int foglio, int ultimoRigo) {
            if (anno >= 2025) stampa.AggiungiQuadroRW2025(Modulo(anno), String.valueOf(ultimoRigo), iniziali, finali, giorni, imposta, nomi, note, foglio, "0", codici, stati, monitoraggio);
            else stampa.AggiungiQuadroRW(Modulo(anno), String.valueOf(ultimoRigo), iniziali, finali, giorni, imposta, nomi, note, foglio, "0", codici, stati, monitoraggio);
        }
    }

    /** I moduli del quadro RW con i righi cripto, cinque per foglio. */
    private static int StampaModuliRW(Stampe stampa, FotografiaQuadri.Rw f) {
        BigDecimal impostaTotale = BigDecimal.ZERO;
        //FIAT e derivati pagano l'IVAFE, mai l'imposta sulle cripto-attività
        for (FotografiaQuadri.RigoRw r : f.righi()) if (r.Cripto()) impostaTotale = impostaTotale.add(new BigDecimal(Euro(r.ic())));
        int totale = 0, foglio = 1;
        FoglioRw modulo = new FoglioRw();
        for (FotografiaQuadri.RigoRw r : f.righi()) {
            if (!r.Cripto()) continue;
            String iniziale = Euro(r.valoreIniziale()), finale = Euro(r.valoreFinale());
            if (iniziale.equals("0") && finale.equals("0")) continue;
            if (modulo.usati == 5) {
                modulo.Cripto(stampa, f.anno(), foglio, impostaTotale.toPlainString());
                modulo = new FoglioRw();
                foglio++;
                stampa.NuovaPagina();
                //Dopo NuovaPagina: ContestoPagina vale per la pagina che si apre, e NuovaPagina chiude quella appena disegnata
                stampa.ContestoPagina("QUADRO RW - cripto-attività - anno " + f.anno() + " - Foglio " + foglio, true);
                stampa.AggiungiTesto("\n", com.lowagie.text.Font.NORMAL, 10);
            }
            int i = modulo.usati++;
            totale++;
            modulo.iniziali[i] = iniziale;
            modulo.finali[i] = finale;
            String giorni = Giorni(r.giorni());
            modulo.giorni[i] = !r.bolloPagato() ? giorni : r.detenutoTuttoIlPeriodo() ? "" : "(" + giorni + ")*";
            modulo.imposta[i] = Euro(r.ic());
            //Le date del periodo, altrimenti due righi dello stesso gruppo sarebbero uguali
            modulo.nomi[i] = Gruppo(r) + (r.periodo().isEmpty() ? "" : " (" + r.periodo() + ")");
            modulo.note[i] = r.errori() ? "Errori da correggere!" : "";
        }
        //L'ultimo foglio, anche con un rigo solo
        if (modulo.usati > 0) modulo.Cripto(stampa, f.anno(), foglio, impostaTotale.toPlainString());
        return totale;
    }

    /**
     * La liquidità presso intermediari esteri: codice bene 14, o 1 per i conti correnti, in fogli suoi dopo i righi cripto, di cui prosegue la
     * numerazione. Niente se non ci sono righi FIAT con un valore.
     *
     * @param cripto quanti righi cripto sono usciti in questo quadro: i due quadri non arrotondano allo stesso modo, quindi non si ricalcola
     */
    private static void StampaFiat(Stampe stampa, FotografiaQuadri.Rw f, int cripto, boolean quadroW) {
        int anno = f.anno();
        List<FotografiaQuadri.RigoRw> righi = new ArrayList<>();
        for (FotografiaQuadri.RigoRw r : f.righi()) {
            if (!r.Fiat()) continue;
            boolean zero = Euro(r.valoreIniziale()).equals("0") && Euro(r.valoreFinale()).equals("0");
            //Un rigo con un'imposta non si scarta mai, o sarebbe a video e non nel modulo
            if (!zero || (r.fiat() != null && r.fiat().Ivafe().signum() > 0)) righi.add(r);
        }
        if (righi.isEmpty()) return;

        //L'IVAFE non è totalizzata in RW6 e va riportata a mano: la dicono le note, con i conti correnti a parte perché hanno regole loro
        BigDecimal ivafe = BigDecimal.ZERO, ivafeContiCorrenti = BigDecimal.ZERO;
        boolean conContiCorrenti = false, conIvafeLiquidita = false;
        //Righi di cui il dettaglio del calcolo non si è trovato: si stampano come codice 14 in solo monitoraggio, e la nota li elenca
        List<String> senzaDettaglio = new ArrayList<>();
        for (FotografiaQuadri.RigoRw r : righi) {
            if (r.fiat() == null) {
                senzaDettaglio.add(r.nome());
                continue;
            }
            ivafe = ivafe.add(r.fiat().Ivafe());
            if (ContoCorrente(r)) {
                conContiCorrenti = true;
                ivafeContiCorrenti = ivafeContiCorrenti.add(r.fiat().Ivafe());
            } else if (r.fiat().Ivafe().signum() > 0) {
                conIvafeLiquidita = true;
            }
        }

        stampa.NuovaPagina();
        //Un foglio nuovo dopo quelli cripto: mai il primo, che nel quadro RW porta il rigo RW8
        int foglio = (cripto == 0 ? 1 : (cripto + 4) / 5) + 1;
        if (quadroW) StampaFiatW(stampa, righi, anno, cripto, foglio);
        else StampaFiatRW(stampa, righi, anno, cripto, foglio);

        String a = String.valueOf(anno);
        stampa.NuovaPaginaTesto("Note di compilazione - liquidità (FIAT) - anno " + a, "Note di compilazione", "Liquidità (FIAT) - anno d'imposta " + a);
        stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.FIAT, a));
        if (!senzaDettaglio.isEmpty()) {
            stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.FIAT_LOOKUP_FALLITI, a, Map.of("righi", String.join(", ", senzaDettaglio))));
        }
        if (conContiCorrenti) {
            stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.FIAT_CONTI_CORRENTI, a, Map.of("totale", Totale(ivafeContiCorrenti))));
        }
        if (conIvafeLiquidita) {
            stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.FIAT_IVAFE_LIQUIDITA, a, Map.of("totale", Totale(ivafe))));
        }
    }

    private static String Totale(BigDecimal b) {
        return Funzioni.formattaBigDecimal(b.setScale(0, RoundingMode.HALF_UP), false);
    }

    private static boolean ContoCorrente(FotografiaQuadri.RigoRw r) {
        return r.fiat() != null && Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE.equals(r.fiat().codiceBene());
    }

    private static boolean IvafeDovuta(FotografiaQuadri.RigoRw r) {
        return r.fiat() != null && r.fiat().ivafeDovuta();
    }

    private static void StampaFiatW(Stampe stampa, List<FotografiaQuadri.RigoRw> righi, int anno, int cripto, int foglio) {
        String contesto = "Quadro W - liquidità (FIAT) - anno " + anno + " - Foglio ";
        stampa.ContestoPagina(contesto + foglio, false);
        stampa.DistanziatoreTestata();
        int rigo = cripto, sulFoglio = 0;
        for (FotografiaQuadri.RigoRw r : righi) {
            if (sulFoglio == 5) {
                stampa.NuovaPagina();
                foglio++;
                sulFoglio = 0;
                stampa.ContestoPagina(contesto + foglio, false);
                stampa.DistanziatoreTestata();
            }
            boolean contoCorrente = ContoCorrente(r), ivafe = IvafeDovuta(r);
            //Il quadro W del 730 qui non ha un campo per l'imposta: l'IVAFE è nell'etichetta, da riportare a mano
            String bene = contoCorrente
                    ? " - conto corrente estero" + (ivafe ? " (IVAFE " + r.fiat().ivafe() + " EUR, da riportare a mano)" : " (solo monitoraggio, sotto soglia)")
                    : " - liquidità" + (ivafe ? " (IVAFE " + r.fiat().ivafe() + " EUR, da riportare a mano"
                            + (StatiEsteri.isPrivilegiato(r.stato()) ? " ; Stato a fiscalita' privilegiata, aliquota 0,40 %" : "") + ")"
                            : " (solo monitoraggio)");
            rigo++;
            stampa.AggiungiEtichettaGruppo("W" + rigo, r.nome(), bene, r.stato().isBlank() ? "Stato estero non impostato" : "");
            stampa.AggiungiQuadroW(Immagine(rigo == cripto + 1 ? "QuadroW_2023_Titolo.png" : "QuadroW_2023.png"), String.valueOf(rigo),
                    EuroMaiZero(r.valoreIniziale()), EuroMaiZero(r.valoreFinale()), ivafe ? r.giorni() : "",
                    contoCorrente ? Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE : "14", r.stato(), !ivafe);
            sulFoglio++;
        }
    }

    private static void StampaFiatRW(Stampe stampa, List<FotografiaQuadri.RigoRw> righi, int anno, int cripto, int foglio) {
        String contesto = "Quadro RW - liquidità (FIAT) - anno " + anno + " - Foglio ";
        stampa.ContestoPagina(contesto + foglio, true);
        int rigo = cripto;
        FoglioRw modulo = new FoglioRw();
        for (FotografiaQuadri.RigoRw r : righi) {
            boolean contoCorrente = ContoCorrente(r), ivafe = IvafeDovuta(r);
            int i = modulo.usati++;
            rigo++;
            modulo.iniziali[i] = EuroMaiZero(r.valoreIniziale());
            modulo.finali[i] = EuroMaiZero(r.valoreFinale());
            modulo.giorni[i] = ivafe ? r.giorni() : "";
            modulo.imposta[i] = ivafe ? Euro(r.fiat().ivafe()) : "0";
            modulo.nomi[i] = (r.nome().contains("(") ? Gruppo(r) : r.nome()) + (contoCorrente ? " - conto corrente estero" : " - liquidità");
            modulo.note[i] = r.stato().isBlank() ? "Stato estero mancante"
                    : contoCorrente && !ivafe ? "conto corrente sotto soglia (solo monitoraggio)"
                    : !contoCorrente && ivafe && StatiEsteri.isPrivilegiato(r.stato()) ? "fiscalita' privilegiata : barrare col. 21" : "";
            modulo.codici[i] = contoCorrente ? Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE : "14";
            modulo.stati[i] = r.stato();
            modulo.monitoraggio[i] = !ivafe;
            if (modulo.usati == 5) {
                modulo.Fiat(stampa, anno, foglio, rigo);
                modulo = new FoglioRw();
                foglio++;
                stampa.NuovaPagina();
                stampa.ContestoPagina(contesto + foglio, true);
            }
        }
        if (modulo.usati > 0) modulo.Fiat(stampa, anno, foglio, rigo);
    }

    // ------------------------------------------------------------------------------------------------ T e RT
    /**
     * Scrive il PDF del quadro T o RT, con la veste e l'ordine del W/RW: copertina, avviso sui derivati, modulo compilato, note di
     * compilazione, quadro RX, opzioni scelte per il calcolo.
     *
     * @param percorso il file da scrivere
     * @param quadroT {@code true} per il quadro T (730), {@code false} per il quadro RT (Redditi PF)
     * @throws IOException se il PDF non risulta scritto o la stampa si interrompe
     */
    public static void ScriviRT(String percorso, FotografiaQuadri.Rt f, Righi righi, boolean quadroT) throws IOException {
        String quadro = quadroT ? "T" : "RT";
        try {
            int anno = f.anno();
            String a = String.valueOf(anno), nome = "Quadro " + quadro, sottotitolo = nome + " - anno d'imposta " + a;
            Principale_RighiStampa.Rt rt = righi.rt() != null && righi.rt().anno() == anno ? righi.rt() : null;
            String segnalazioni = "";
            if (f.errori()) {
                segnalazioni = """
                            ATTENZIONE : Sono presenti movimenti non classificati o senza prezzo nell'anno in corso o quelli precedenti.
                            Affinchè il dato sia affidabile è necessario correggere tutte le problematiche.
                                     """;
            }
            //Stessa riga di segnalazione sul modulo, il testo completo ha una pagina sua
            if (!f.avvisoDerivati().isEmpty()) {
                segnalazioni += "ATTENZIONE : nell'anno o in quelli precedenti ci sono movimenti su derivati. Vedere le note.\n";
            }
            //Il quadro T esiste dal 730/2025 (anno 2024): prima il modulo è solo un ausilio, lo dicono anche le note (chiave T)
            if (quadroT && anno < 2024) {
                segnalazioni += "ATTENZIONE : il 730 per l'anno " + a + " non prevedeva il quadro T, i valori vanno nel quadro RT del modello Redditi. Vedere le note.\n";
            }

            Stampe stampa = new Stampe(percorso);
            if (rt != null) stampa.ImpostaRighiRT(rt);
            stampa.AttivaVesteGrafica("QUADRO " + quadro, a);
            stampa.ImpostaMancanze(righi.manca());
            stampa.ApriDocumento();
            stampa.AggiungiCopertina(nome, "Cripto-attività", a, Adesso());
            if (!f.avvisoDerivati().isEmpty()) {
                stampa.NuovaPaginaTesto("Avviso derivati - anno " + a, "Movimenti su derivati", sottotitolo);
                stampa.AggiungiHtml(f.avvisoDerivati());
            }

            //Niente DistanziatoreTestata sui moduli: quelli a immagine riempiono la pagina, con 28 punti in più scivolerebbero e i valori
            //finirebbero fuori dal foglio. Sopra il loro inchiostro la testata ci sta già
            String contesto = nome + " - cripto-attività - anno " + a;
            if (quadroT) {
                StampaModuliT(stampa, f, segnalazioni, contesto);
                stampa.NuovaPaginaTesto("Note di compilazione - anno " + a, "Note di compilazione", sottotitolo);
                //Quale testo vale per l'anno lo decide il file delle note, non un if qui
                stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.T, a));
                if (!f.notaDerivatiT().isEmpty()) stampa.AggiungiHtml(f.notaDerivatiT());
                //Prima del 2024 il modulo è un ausilio e non porta righi compilati con le risposte
                if (anno >= 2024 && rt != null) stampa.AggiungiHtml(Principale_RighiStampa.NoteHtml(Principale_RighiStampa.NoteT(rt)));
            } else {
                StampaModuliRT(stampa, f, segnalazioni, contesto);
                stampa.NuovaPaginaTesto("Note di compilazione - anno " + a, "Note di compilazione", sottotitolo);
                stampa.AggiungiHtml(NoteCompilazione.Testo(NoteCompilazione.RT, a));
                String soglia = Principale_Riporti.NotaSogliaPdf(anno);
                if (!soglia.isEmpty()) stampa.AggiungiHtml(soglia);
                if (!f.notaDerivatiRT().isEmpty()) stampa.AggiungiHtml(f.notaDerivatiRT());
                if (rt != null) stampa.AggiungiHtml(Principale_RighiStampa.NoteHtml(rt.note()));
                StampaRx(stampa, anno, righi.rx());
            }

            stampa.NuovaPaginaTesto("Opzioni di calcolo - anno " + a, "Opzioni scelte per il calcolo", "Quadro T/RT - anno d'imposta " + a);
            for (String testo : f.opzioni()) stampa.AggiungiHtml(testo);
            if (!stampa.ScriviPDF(false)) throw new IOException("il PDF del quadro " + quadro + " non risulta scritto");
        } catch (RuntimeException ex) {
            throw new IOException("errore nel PDF del quadro " + quadro + ": " + ex, ex);
        }
    }

    private static void StampaModuliT(Stampe stampa, FotografiaQuadri.Rt f, String segnalazioni, String contesto) {
        int anno = f.anno();
        String a = String.valueOf(anno);
        //La sezione II (T11, redditi da derivati) sta nella pagina prima della sezione V
        boolean conSezioneII = anno >= 2024 && f.derivati().presente();
        if (conSezioneII) {
            stampa.NuovaPagina();
            stampa.ContestoPagina(contesto + " - Foglio 1", true);
            stampa.AggiungiTSezioneII(Immagine(anno < 2025 ? "QuadroT_2024_1.pdf" : "QuadroT_2025_1.pdf"), f.derivati(), "");
        }
        stampa.NuovaPagina();
        stampa.ContestoPagina(contesto + (conSezioneII ? " - Foglio 2" : ""), true);
        if (anno < 2025) stampa.AggiungiT(Immagine("QuadroT_2024.jpg"), f.vendite(), f.costi(), segnalazioni, a);
        else stampa.AggiungiT2025(Immagine("QuadroT_2025.pdf"), f.vendite(), f.costi(), segnalazioni, a);
    }

    private static void StampaModuliRT(Stampe stampa, FotografiaQuadri.Rt f, String segnalazioni, String contesto) {
        int anno = f.anno();
        String a = String.valueOf(anno);
        boolean duePagine = anno >= 2024;
        stampa.NuovaPagina();
        stampa.ContestoPagina(contesto + (duePagine ? " - Foglio 1" : ""), true);
        if (anno < 2023) {
            //Il modello di quegli anni non c'è: si stampa su quello del 2024 (il programma avvisa già che vigevano regole diverse), i redditi da
            //derivati solo nelle note, con i righi di allora
            stampa.AggiungiRT(Immagine("QuadroRT_2024.jpg"), f.vendite(), f.costi(), segnalazioni, a);
        } else if (anno == 2023) {
            stampa.AggiungiRT2023(Immagine("QuadroRT_2023.pdf"), f.vendite(), f.costi(), segnalazioni, a, f.derivati());
        } else if (anno == 2024) {
            stampa.AggiungiRT(Immagine("QuadroRT_2024.jpg"), f.vendite(), f.costi(), segnalazioni, a, f.derivati());
        } else {
            stampa.AggiungiRT2025(Immagine("QuadroRT_2025.pdf"), f.vendite(), f.costi(), segnalazioni, a, f.derivati());
        }
        if (duePagine) {
            stampa.NuovaPagina();
            stampa.ContestoPagina(contesto + " - Foglio 2", true);
            stampa.AggiungiRT2025p2(Immagine(anno == 2024 ? "QuadroRT_2024_2.pdf" : "QuadroRT_2025_2.pdf"), f.vendite(), f.costi(), segnalazioni, a, f.derivati());
        }
    }
}
