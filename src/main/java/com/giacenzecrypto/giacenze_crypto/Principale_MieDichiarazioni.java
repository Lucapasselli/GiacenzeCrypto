package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * La scheda «Le mie dichiarazioni» (21/12/2026): per ogni anno d'imposta con una dichiarazione archiviata, che cosa manca, che cosa
 * risulta e che cosa resta da versare, in un riquadro solo. Non ha regole proprie: le domande sono quelle dell'archiviazione
 * ({@link Principale_RiportiGuida}) più quelle «importo» per i dati che oggi si scrivono nelle schede Riporti e Versamenti, i risultati
 * sono quelli di {@link Principale_Riporti}, {@link Principale_RedditiFinanziari} e {@link Principale_Versamenti}. Senza Swing: la scheda
 * è {@link GUI_MieDichiarazioni_Pannello}.
 *
 * <p>Le domande si fanno in due tempi: prima quelle da cui dipendono i calcoli (perdite indicate, rimborsi, crediti), poi, quando non ne
 * manca nessuna, l'imposta calcolata da confermare (RT90, RT74) e l'uso delle minusvalenze da registrare. Una risposta data, zero
 * compreso, non si chiede più.</p>
 */
public final class Principale_MieDichiarazioni {

    private Principale_MieDichiarazioni() {
    }

    /** Come sta la dichiarazione di un anno. */
    public enum Stato {
        MANCA_DICHIARAZIONE("Manca la dichiarazione archiviata"),
        DA_COMPLETARE("Da completare"),
        DA_VERSARE("Da versare"),
        COMPLETA("Completa");

        public final String testo;

        Stato(String testo) {
            this.testo = testo;
        }
    }

    /**
     * Tutto quello che serve, letto una volta: le dichiarazioni archiviate, il registro dei riporti, i valori dichiarati e i versamenti.
     *
     * @param dichiarato il valore dichiarato per (chiave, anno), {@code null} se non c'è
     */
    public record Dati(List<Dichiarazioni.Dichiarazione> elenco, List<Principale_Riporti.Minusvalenza> minus,
            List<Principale_Riporti.Utilizzo> utilizzi, BiFunction<String, Integer, BigDecimal> dichiarato,
            List<Principale_Versamenti.Versamento> versamenti, LocalDate oggi) {

        BigDecimal Valore(String chiave, int anno) {
            return dichiarato.apply(chiave, anno);
        }

        /** @return il credito sulle plusvalenze che l'anno può usare in RT45 ({@link Principale_Riporti#EccedenzaDisponibile}), {@code null} se non è scritto */
        BigDecimal EccedenzaRt45(int anno) {
            return Principale_Riporti.EccedenzaDisponibile(anno, Valore(VersamentiF24.CHIAVE_RT45, anno), Valore(VersamentiF24.CHIAVE_RT112_COL2, anno));
        }
    }

    /** Una riga del risultato: il nome in parole semplici, il rigo del modulo e l'importo. {@code voce} serve alla spiegazione. */
    public record Riga(String nome, String rigo, BigDecimal importo, SpiegazioniRighi.Voce voce, String codice) {
    }

    /**
     * Il riquadro di un anno.
     *
     * @param mancanze     le dichiarazioni che mancano nell'archivio, in parole semplici
     * @param domande      le domande ancora senza risposta, nell'ordine in cui si fanno
     * @param usoProposto  l'uso delle minusvalenze proposto e non ancora registrato, vuoto se non c'è
     * @param risultato    i righi che risultano con i dati di adesso
     * @param versamenti   i righi del modello F24 con un importo dovuto
     * @param daVersare    il residuo da versare dei righi in scadenza o scaduti
     * @param attesa       l'anno prima ancora da completare da cui dipendono i numeri di questo, {@code null} se non ce n'è
     */
    public record Riquadro(int anno, Stato stato, List<String> mancanze, List<Principale_RiportiGuida.Domanda> domande,
            List<Principale_Riporti.Utilizzo> usoProposto, List<Riga> risultato, List<Principale_Versamenti.Riga> versamenti,
            BigDecimal daVersare, Integer attesa) {

        /** @return quante cose mancano: domande e uso da registrare */
        public int DaFare() {
            return domande.size() + (usoProposto.isEmpty() ? 0 : 1);
        }
    }

    /** @return i dati letti dal database e dall'archivio delle dichiarazioni */
    public static Dati Leggi(LocalDate oggi) {
        return new Dati(Dichiarazioni.Elenco(), RiportiFiscali.LeggiMinusvalenze(), RiportiFiscali.LeggiUtilizzi(),
                VersamentiF24::LeggiDichiarato, VersamentiF24.Leggi(), oggi);
    }

    /**
     * I dati come saranno dopo un'archiviazione che sta per avvenire: la dichiarazione {@code bozza} al posto di quella archiviata dello
     * stesso anno e famiglia, e le risposte appena date nella finestra dell'archiviazione, che si scrivono solo se l'archiviazione
     * riesce. Serve alle stampe, che compilano i righi con quelle risposte. Non scrive nulla.
     *
     * @param risposte quelle di {@link Principale_RiportiGuida#ChiediPrimaDiArchiviare}, {@code null} se non ce ne sono
     */
    public static Dati ConBozzaERisposte(Dati d, Dichiarazioni.Dichiarazione bozza, List<Principale_RiportiGuida.Risposta> risposte) {
        List<Dichiarazioni.Dichiarazione> elenco = bozza == null ? d.elenco() : Principale_RiportiGuida.ConBozza(d.elenco(), bozza);
        List<Principale_Riporti.Minusvalenza> minus = new ArrayList<>(d.minus());
        java.util.Map<String, BigDecimal> scritti = new java.util.HashMap<>();
        if (risposte != null) {
            for (Principale_RiportiGuida.Risposta r : risposte) {
                Principale_RiportiGuida.Domanda q = r.domanda();
                switch (q.tipo()) {
                    case PERDITA, CONFERMA -> {
                        if (r.indicata() == null) break;
                        Principale_Riporti.Minusvalenza m = q.minus();
                        Principale_Riporti.Minusvalenza nuova = new Principale_Riporti.Minusvalenza(m.id(), m.gruppo(), m.origine(), m.realizzata(),
                                m.riportabile(), r.indicata(), r.indicata() ? m.provenienza() : Principale_Riporti.PROVENIENZA_RISPOSTA, m.nota());
                        //la stessa regola di RiportiFiscali: una minusvalenza per gruppo e anno di origine
                        minus.removeIf(x -> (m.id() != 0 && x.id() == m.id()) || (x.gruppo() == m.gruppo() && x.origine() == m.origine()));
                        minus.add(nuova);
                    }
                    case RIMBORSO, RIMBORSO_BOLLO -> {
                        if (r.rimborso() == null) break;
                        boolean bollo = q.tipo() == Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO;
                        scritti.put((bollo ? VersamentiF24.CHIAVE_RX27_COL4 : VersamentiF24.CHIAVE_RX21_COL4) + "|" + (q.anno() - 1), r.rimborso());
                        scritti.put((bollo ? VersamentiF24.CHIAVE_RW8_COL2 : VersamentiF24.CHIAVE_RT45) + "|" + q.anno(),
                                Principale_RiportiGuida.Rt45Da(q.credito(), r.rimborso()));
                    }
                    default -> {
                        if (q.tipo().Importo() && r.rimborso() != null) {
                            scritti.put(q.tipo().chiave + "|" + q.anno(), r.rimborso().setScale(0, RoundingMode.HALF_UP));
                        }
                    }
                }
            }
        }
        BiFunction<String, Integer, BigDecimal> dichiarato = (k, a) -> scritti.containsKey(k + "|" + a) ? scritti.get(k + "|" + a) : d.Valore(k, a);
        return new Dati(elenco, minus, d.utilizzi(), dichiarato, d.versamenti(), d.oggi());
    }

    /**
     * @return gli anni da mostrare, dal più vecchio: dal primo all'ultimo con una dichiarazione archiviata (T/RT o W/RW) fra quelli che
     *         la scheda Versamenti sa calcolare, compresi quelli in mezzo senza dichiarazione; vuoto se non ce n'è nessuna
     */
    public static List<Integer> Anni(Dati d) {
        int primo = Integer.MAX_VALUE, ultimo = Integer.MIN_VALUE;
        for (int a = Principale_Versamenti.ANNO_MINIMO; a <= Principale_Versamenti.ANNO_MASSIMO; a++) {
            if (Archiviata(d, Dichiarazioni.Famiglia.RT, a) != null || Archiviata(d, Dichiarazioni.Famiglia.RW, a) != null) {
                primo = Math.min(primo, a);
                ultimo = Math.max(ultimo, a);
            }
        }
        List<Integer> out = new ArrayList<>();
        for (int a = primo; a <= ultimo && primo != Integer.MAX_VALUE; a++) out.add(a);
        return out;
    }

    private static Dichiarazioni.Dichiarazione Archiviata(Dati d, Dichiarazioni.Famiglia fam, int anno) {
        return Principale_Versamenti.Scegli(d.elenco(), fam, anno);
    }

    /** @return i riquadri di tutti gli anni, dal più vecchio */
    public static List<Riquadro> Esamina(Dati d) {
        List<Integer> anni = Anni(d);
        List<Riquadro> out = new ArrayList<>();
        Integer daCompletare = null;
        for (int a : anni) {
            Riquadro r = Esamina(a, d, anni, daCompletare);
            out.add(r);
            //un anno con domande da cui dipendono i numeri (non l'imposta da confermare) o con l'uso da registrare fa aspettare quelli dopo
            boolean cambiaIDopo = !r.usoProposto().isEmpty() || r.domande().stream().anyMatch(q -> !SecondoTempo(q.tipo()));
            if (daCompletare == null && cambiaIDopo) daCompletare = a;
        }
        return out;
    }

    /** @return {@code true} per le domande del secondo tempo: l'imposta da confermare, che non cambia i numeri degli anni dopo */
    static boolean SecondoTempo(Principale_RiportiGuida.Tipo t) {
        return t == Principale_RiportiGuida.Tipo.IMPOSTA_RT90 || t == Principale_RiportiGuida.Tipo.IMPOSTA_RT74;
    }

    /**
     * @param anni gli anni mostrati: una perdita registrata ma non confermata si chiede nel riquadro del suo anno, non in quelli dopo
     * @param attesa un anno prima con domande da completare, {@code null} se non c'è: finché c'è, l'imposta di questo anno non si
     *               conferma e l'uso delle minusvalenze non si registra, perché dipendono da quelle risposte
     */
    static Riquadro Esamina(int anno, Dati d, List<Integer> anni, Integer attesa) {
        Dichiarazioni.Dichiarazione rt = Archiviata(d, Dichiarazioni.Famiglia.RT, anno);
        Dichiarazioni.Dichiarazione rw = Archiviata(d, Dichiarazioni.Famiglia.RW, anno);
        List<String> mancanze = new ArrayList<>();
        if (rt == null) mancanze.add("Manca il T/RT del " + anno + " archiviato, quindi plusvalenze, riporti e imposta non si calcolano."
                + "\nSi archivia dalla scheda RT & Analisi P&L con la stampa del quadro.");
        if (rw == null) mancanze.add("Manca il W/RW del " + anno + " archiviato, quindi il bollo e gli acconti non si calcolano."
                + "\nSi archivia dalla scheda RW/W con la stampa del quadro.");
        if (rt == null && rw == null) {
            return new Riquadro(anno, Stato.MANCA_DICHIARAZIONE, mancanze, List.of(), List.of(), List.of(), List.of(), BigDecimal.ZERO, null);
        }

        List<Principale_RiportiGuida.Domanda> primoTempo = new ArrayList<>();
        List<Principale_RiportiGuida.Domanda> secondoTempo = new ArrayList<>();
        List<Riga> risultato = new ArrayList<>();
        List<Principale_Riporti.Utilizzo> uso = List.of();

        // ------------------------------------------------------------------ T/RT: perdite, rimborsi, crediti, imposta
        BigDecimal rt45 = d.Valore(VersamentiF24.CHIAVE_RT45, anno);
        if (rt != null) {
            Principale_RiportiGuida.Esito e = Principale_RiportiGuida.Esamina(anno, rt, d.elenco(), d.minus(), d.utilizzi(), rt45,
                    d.EccedenzaRt45(anno - 1), d.Valore(VersamentiF24.CHIAVE_RX21_COL4, anno - 1));
            for (Principale_RiportiGuida.Domanda q : e.domande()) {
                //una minusvalenza di un anno mostrato si conferma nel riquadro del suo anno
                if (q.tipo() == Principale_RiportiGuida.Tipo.CONFERMA && anni.contains(q.minus().origine())) continue;
                primoTempo.add(q);
            }
            //Una perdita dell'anno già nel registro ma non ancora confermata: Esamina chiede solo quelle che il registro non ha
            for (Principale_Riporti.Minusvalenza m : d.minus()) {
                if (m.origine() != anno || m.indicata() || !Principale_Riporti.PROVENIENZA_DICHIARAZIONE.equals(m.provenienza())) continue;
                if (m.riportabile().signum() <= 0) continue;
                primoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.PERDITA, anno, m, null, null,
                        "Perdita del " + anno + ", " + m.gruppo().testo.toLowerCase(),
                        "Nel " + anno + " le " + m.gruppo().testo.toLowerCase() + " chiudono in perdita di " + Due(m.realizzata()) + " euro, di cui "
                        + Due(m.riportabile()) + " euro si possono riportare fino al " + Principale_Riporti.UltimoAnno(anno) + "."
                        + "\nSi usano negli anni dopo solo se la perdita è indicata nella dichiarazione del " + anno + "."));
            }
            //Il credito che viene da una dichiarazione che il programma non ha: l'imposta sulle cripto c'è dal 2023, quindi dal 2024
            boolean rimborsoChiesto = primoTempo.stream().anyMatch(q -> q.tipo() == Principale_RiportiGuida.Tipo.RIMBORSO);
            if (rt45 == null && !rimborsoChiesto && anno > Principale_Riporti.PRIMO_ANNO_CRIPTO
                    && Archiviata(d, Dichiarazioni.Famiglia.RT, anno - 1) == null) {
                primoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.CREDITO_RT45, anno, null, null, null,
                        "Credito d'imposta sulle plusvalenze dal " + (anno - 1),
                        "Il programma non ha il T/RT del " + (anno - 1) + ", quindi non sa se da quella dichiarazione ti era avanzato un credito d'imposta sulle plusvalenze."
                        + "\nSe c'era, è la parte riportata nel rigo RX21 colonna 5 della dichiarazione del " + (anno - 1) + "."
                        + "\nScrivi zero se non c'era."));
            }
            //Solo il modulo del 2024 ha la colonna della parte già compensata
            if (rt45 != null && rt45.signum() > 0 && Principale_Riporti.HaRt112Colonna2(anno) && d.Valore(VersamentiF24.CHIAVE_RT112_COL2, anno) == null) {
                primoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.COMPENSATO_RT112, anno, null, null, null,
                        "Credito sulle plusvalenze già usato",
                        "Del credito di " + Due(rt45) + " euro, quanto hai già usato con il modello F24 per pagare altre imposte prima di presentare la dichiarazione?"
                        + "\nScrivi zero se non l'hai usato."));
            }
            BigDecimal netto = Principale_Riporti.NettoArchiviato(d.elenco(), anno);
            BigDecimal derivati = Principale_Riporti.DerivatiArchiviati(d.elenco(), anno);
            BigDecimal criptoNelGruppo = Principale_Riporti.GruppoDelRisultatoCripto(anno) == Principale_Riporti.Gruppo.CRIPTO ? netto : null;
            Principale_Riporti.Righi righi = Principale_Riporti.CalcolaRighiDelloAnno(anno, criptoNelGruppo, netto,
                    Principale_Riporti.CorrispettiviECostiArchiviati(d.elenco(), anno), d.minus(), d.utilizzi(), d.EccedenzaRt45(anno)).righi();
            BigDecimal rt90 = d.Valore(VersamentiF24.CHIAVE_RT90, anno);
            if (righi.rt90() != null) {
                Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
                if (criptoNelGruppo != null && criptoNelGruppo.signum() < 0) {
                    //Un anno in perdita: la perdita e la parte che si porta negli anni dopo, non una plusvalenza zero
                    risultato.add(new Riga("Perdita delle cripto-attività dell'anno", "", criptoNelGruppo.negate().setScale(0, RoundingMode.HALF_UP), null, null));
                    //nel modulo va la parte che si riporta: per il 2023 e il 2024 solo quella oltre i 2.000 euro, come stampa il PDF del quadro
                    BigDecimal stampata = Principale_Riporti.RisultatoStampato(anno, criptoNelGruppo.setScale(0, RoundingMode.HALF_UP)).negate();
                    risultato.add(new Riga("Perdita da riportare negli anni dopo", n.rt57().replace("col. 2", "col. 1") + " e "
                            + (anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO ? "RT94 colonna 5" : "RT105 colonna 5"), stampata, SpiegazioniRighi.Voce.RT57, null));
                } else {
                    risultato.add(new Riga("Plusvalenza delle cripto-attività", n.rt57(), righi.rt57(), SpiegazioniRighi.Voce.RT57, null));
                }
                if (righi.rt43().signum() > 0) risultato.add(new Riga("Minusvalenze degli anni prima usate", n.rt43(), righi.rt43(), SpiegazioniRighi.Voce.RT43, null));
                if (righi.rt45().signum() > 0) risultato.add(new Riga("Credito dell'anno prima usato", n.rt45(), righi.rt45(), SpiegazioniRighi.Voce.RT45, null));
                risultato.add(new Riga("Imposta sulle plusvalenze da versare", n.rt90(), righi.rt90(), SpiegazioniRighi.Voce.RT90, "1715"));
                if (righi.creditoRt112().signum() > 0) {
                    risultato.add(new Riga("Credito che resta", n.credito(), righi.creditoRt112(), SpiegazioniRighi.Voce.RT112, null));
                }
                if (rt90 == null && righi.rt90().signum() > 0) {
                    secondoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.IMPOSTA_RT90, anno, null, null, righi.rt90(),
                            "Imposta sulle plusvalenze del " + anno,
                            "Con i dati di adesso l'imposta sulle plusvalenze da versare (" + n.rt90() + ") risulta " + Due(righi.rt90()) + " euro."
                            + "\nSe nella dichiarazione presentata hai scritto un altro importo, correggilo qui: la scheda Versamenti parte da questo."));
                }
            }

            // ------------------------------------------------------------------ redditi finanziari (derivati), 2024 e 2025
            if (derivati != null && derivati.signum() != 0 && Principale_RedditiFinanziari.AnnoCalcolabile(anno)) {
                BigDecimal c1 = d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), c2 = d.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno);
                if (c1 == null) {
                    primoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.CREDITO_RT111, anno, null, null, null,
                            "Credito sui redditi finanziari dal " + (anno - 1),
                            "Il " + anno + " ha redditi finanziari, per esempio derivati."
                            + "\nSe dalla dichiarazione del " + (anno - 1) + " ti era avanzato un credito d'imposta su questi redditi, è la parte riportata nel rigo RX20 colonna 5."
                            + "\nScrivi zero se non c'era."));
                } else if (c1.signum() > 0 && c2 == null) {
                    primoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.COMPENSATO_RT111, anno, null, null, null,
                            "Credito sui redditi finanziari già usato",
                            "Del credito di " + Due(c1) + " euro, quanto hai già usato con il modello F24 per pagare altre imposte prima di presentare la dichiarazione?"
                            + "\nScrivi zero se non l'hai usato."));
                }
                BigDecimal nettoFin = Principale_Riporti.NettoFinanziario(anno, netto, derivati, null);
                Principale_Riporti.Proposta fin = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.FINANZIARIO, anno, nettoFin, d.minus(), d.utilizzi());
                Principale_RedditiFinanziari.Catena catena = Principale_RedditiFinanziari.Calcola(anno, nettoFin,
                        Principale_RedditiFinanziari.MinusUsate(anno, fin, d.minus(), d.utilizzi()), c1, c2);
                if (catena.Calcolata()) {
                    risultato.add(new Riga("Imposta sui redditi finanziari da versare", "RT74", catena.rt74(), SpiegazioniRighi.Voce.RT74, "1100"));
                    if (d.Valore(VersamentiF24.CHIAVE_RT74, anno) == null && catena.rt74().signum() > 0) {
                        secondoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.IMPOSTA_RT74, anno, null, null, catena.rt74(),
                                "Imposta sui redditi finanziari del " + anno,
                                "Con i dati di adesso l'imposta sui redditi finanziari da versare (RT74) risulta " + Due(catena.rt74()) + " euro."
                                + "\nSe nella dichiarazione presentata hai scritto un altro importo, correggilo qui: la scheda Versamenti parte da questo."));
                    }
                }
            }
            uso = Principale_RiportiGuida.UsoProposto(anno, rt, d.elenco(), d.minus(), d.utilizzi());
            if (Principale_RiportiGuida.Totale(uso).signum() <= 0) uso = List.of();
        }

        // ------------------------------------------------------------------ W/RW: il bollo
        BigDecimal col2 = d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno), col3 = d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno);
        if (rw != null) {
            Principale_Versamenti.Dati prima = Principale_Versamenti.LeggiDati(anno - 1, d.Valore(VersamentiF24.CHIAVE_RT90, anno - 1), d.elenco())
                    .ConColonneRw8(d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno - 1), d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno - 1));
            Principale_RiportiGuida.Domanda bollo = Principale_RiportiGuida.DomandaRimborsoBollo(anno, d.versamenti(), prima, col2,
                    d.Valore(VersamentiF24.CHIAVE_RX27_COL4, anno - 1));
            if (bollo != null) {
                primoTempo.add(bollo);
            } else if (col2 == null && anno > Principale_Versamenti.ANNO_MINIMO && Archiviata(d, Dichiarazioni.Famiglia.RW, anno - 1) == null) {
                primoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.CREDITO_RW8, anno, null, null, null,
                        "Credito del bollo dal " + (anno - 1),
                        "Il programma non ha il W/RW del " + (anno - 1) + ", quindi non sa se gli acconti del bollo di quell'anno avevano superato l'imposta."
                        + "\nSe sì, il credito è nel rigo RW8 colonna 6 della dichiarazione del " + (anno - 1) + ", meno la parte chiesta a rimborso in RX27 colonna 4."
                        + "\nScrivi zero se non c'era."));
            }
            if (col2 != null && col2.signum() > 0 && col3 == null) {
                primoTempo.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.COMPENSATO_RW8, anno, null, null, null,
                        "Credito del bollo già usato",
                        "Del credito del bollo di " + Due(col2) + " euro, quanto hai già usato con il modello F24 per pagare altre imposte?"
                        + "\nScrivi zero se non l'hai usato."));
            }
        }

        // ------------------------------------------------------------------ versamenti
        Principale_Versamenti.Dati dati = Principale_Versamenti.LeggiDati(anno, d.Valore(VersamentiF24.CHIAVE_RT90, anno), d.elenco())
                .ConColonneRw8(col2, col3).ConRt74(d.Valore(VersamentiF24.CHIAVE_RT74, anno));
        List<Principale_Versamenti.Riga> righe = new ArrayList<>();
        BigDecimal daVersare = BigDecimal.ZERO;
        for (Principale_Versamenti.Riga r : Principale_Versamenti.Calcola(dati, d.versamenti(), d.oggi())) {
            if (r.dovuto() == null || r.dovuto().signum() <= 0) continue;
            righe.add(r);
            if ((r.stato() == Principale_Versamenti.Stato.DA_VERSARE || r.stato() == Principale_Versamenti.Stato.IN_PROROGA
                    || r.stato() == Principale_Versamenti.Stato.SCADUTO) && r.residuo() != null) {
                daVersare = daVersare.add(r.residuo());
            }
        }
        if (rw != null && dati.rw8Colonna1() != null) {
            risultato.add(new Riga("Imposta sul valore delle cripto-attività dell'anno (bollo)", "RW8 colonna 1", dati.rw8Colonna1(), SpiegazioniRighi.Voce.RW8_COL1, null));
        }

        //Secondo tempo: imposta da confermare e uso da registrare solo quando le domande da cui dipendono hanno una risposta
        List<Principale_RiportiGuida.Domanda> domande = new ArrayList<>(primoTempo);
        if (primoTempo.isEmpty() && attesa == null) domande.addAll(secondoTempo);
        if (!primoTempo.isEmpty() || attesa != null) uso = List.of();

        Stato stato = !mancanze.isEmpty() || !domande.isEmpty() || !uso.isEmpty() || attesa != null ? Stato.DA_COMPLETARE
                : daVersare.signum() > 0 ? Stato.DA_VERSARE : Stato.COMPLETA;
        return new Riquadro(anno, stato, mancanze, domande, uso, risultato, righe, daVersare.setScale(2, RoundingMode.HALF_UP), attesa);
    }

    /** @return la riga di stato del riquadro, in parole semplici */
    public static String Riassunto(Riquadro r) {
        return switch (r.stato()) {
            case MANCA_DICHIARAZIONE -> "Manca la dichiarazione archiviata del " + r.anno() + ".";
            case COMPLETA -> "Completa: non manca niente e non resta niente da versare.";
            case DA_VERSARE -> "Restano da versare " + Due(r.daVersare()) + " euro.";
            case DA_COMPLETARE -> {
                int n = r.DaFare();
                String cose = n == 0 ? "" : (n == 1 ? " Manca una risposta." : " Mancano " + n + " risposte.");
                yield "Da completare." + (r.mancanze().isEmpty() ? "" : " Manca una dichiarazione archiviata.") + cose
                        + (r.attesa() == null ? "" : " Prima va completata la dichiarazione del " + r.attesa() + ".");
            }
        };
    }

    /**
     * @return gli anni dopo {@code annoRisposto} i cui numeri (righi e versamenti) sono cambiati fra le due letture: servono a dire che
     *         una risposta ha cambiato anche gli anni dopo
     */
    public static List<Integer> Cambiati(List<Riquadro> prima, List<Riquadro> dopo, int annoRisposto) {
        List<Integer> out = new ArrayList<>();
        for (Riquadro b : dopo) {
            if (b.anno() <= annoRisposto) continue;
            Riquadro a = prima.stream().filter(x -> x.anno() == b.anno()).findFirst().orElse(null);
            if (a == null || !Impronta(a).equals(Impronta(b))) out.add(b.anno());
        }
        return out;
    }

    private static String Impronta(Riquadro r) {
        StringBuilder sb = new StringBuilder();
        for (Riga x : r.risultato()) sb.append(x.rigo()).append('=').append(x.importo() == null ? "" : x.importo().stripTrailingZeros().toPlainString()).append(';');
        for (Principale_Versamenti.Riga v : r.versamenti()) sb.append(v.voce().codice).append('=').append(v.dovuto().stripTrailingZeros().toPlainString()).append(';');
        return sb.toString();
    }

    /** @return le minusvalenze scritte a mano, quelle di anni che il programma non conosce */
    public static List<Principale_Riporti.Minusvalenza> ScritteAMano(Dati d) {
        List<Principale_Riporti.Minusvalenza> out = new ArrayList<>();
        for (Principale_Riporti.Minusvalenza m : d.minus()) {
            if (Principale_Riporti.PROVENIENZA_MANUALE.equals(m.provenienza())) out.add(m);
        }
        return out;
    }

    /** L'importo in formato italiano, con il punto delle migliaia e due decimali, come lo mostra la scheda. */
    static String Due(BigDecimal b) {
        String t = FormatoNumeri.Formatta(b.setScale(2, RoundingMode.HALF_UP).toPlainString(), FormatoNumeri.Tipo.EURO);
        return t == null ? b.toPlainString() : t;
    }
}
