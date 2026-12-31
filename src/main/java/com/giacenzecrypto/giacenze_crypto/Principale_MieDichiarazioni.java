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
        MANCA_DICHIARAZIONE("Da preparare"),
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

    /** Una dichiarazione dell'anno che manca nell'archivio: quale, e la spiegazione in parole semplici. */
    public record Mancanza(Dichiarazioni.Famiglia famiglia, String testo) {
    }

    /**
     * Il riquadro di un anno.
     *
     * @param mancanze     le dichiarazioni dell'anno che mancano nell'archivio (T/RT, W/RW)
     * @param domande      le domande ancora senza risposta, nell'ordine in cui si fanno
     * @param usoProposto  l'uso delle minusvalenze proposto e non ancora registrato, vuoto se non c'è
     * @param risultato    i righi che risultano con i dati di adesso
     * @param versamenti   i righi del modello F24 con un importo dovuto
     * @param daVersare    il residuo da versare dei righi in scadenza o scaduti
     * @param attesa       l'anno prima ancora da completare da cui dipendono i numeri di questo, {@code null} se non ce n'è
     * @param date         le risposte già date, da correggere con {@link Principale_RiportiGuida#Correggi}
     */
    public record Riquadro(int anno, Stato stato, List<Mancanza> mancanze, List<Principale_RiportiGuida.Domanda> domande,
            List<Principale_Riporti.Utilizzo> usoProposto, List<Riga> risultato, List<Principale_Versamenti.Riga> versamenti,
            BigDecimal daVersare, Integer attesa, RisposteDate date) {

        /** @return quante cose mancano: domande e uso da registrare */
        public int DaFare() {
            return domande.size() + (usoProposto.isEmpty() ? 0 : 1);
        }
    }

    /**
     * Le risposte già date per un anno, con il loro valore di adesso.
     *
     * @param domande       una per risposta: {@code rimborsoNoto} è l'importo scritto, per una minusvalenza vale
     *                      {@link Principale_RiportiGuida#RispostaNota}
     * @param usoRegistrato quanto risulta registrato di minusvalenze usate nell'anno, zero se niente
     * @param usoNuovo      l'uso che risulta con i dati di adesso quando è diverso da quello registrato (anche vuoto), {@code null} se quello
     *                      registrato vale ancora o non ce n'è
     * @param diverse       le risposte che non coincidono con quello che risulta adesso, una frase ciascuna: capita quando si corregge un
     *                      anno prima, oppure quando si è scritto apposta un importo diverso da quello calcolato
     */
    public record RisposteDate(List<Principale_RiportiGuida.Domanda> domande, BigDecimal usoRegistrato,
            List<Principale_Riporti.Utilizzo> usoNuovo, List<String> diverse) {

        static final RisposteDate NESSUNA = new RisposteDate(List.of(), BigDecimal.ZERO, null, List.of());

        /** @return {@code true} se c'è qualcosa da correggere */
        public boolean Correggibili() {
            return !domande.isEmpty() || usoNuovo != null;
        }
    }

    /** @return i dati letti dal database e dall'archivio delle dichiarazioni */
    public static Dati Leggi(LocalDate oggi) {
        return new Dati(Dichiarazioni.Elenco(), RiportiFiscali.LeggiMinusvalenze(), RiportiFiscali.LeggiUtilizzi(),
                VersamentiF24::LeggiDichiarato, VersamentiF24.Leggi(), oggi);
    }

    /**
     * I dati come sono con una dichiarazione al posto di quella che la scheda usa per lo stesso anno e quadro ({@link Principale_Versamenti#Scegli}).
     * Serve a compilare i righi di una dichiarazione che sta per nascere, o di una in preparazione accanto a quella presentata.
     */
    public static Dati ConBozza(Dati d, Dichiarazioni.Dichiarazione bozza) {
        return new Dati(Principale_RiportiGuida.ConBozza(d.elenco(), bozza), d.minus(), d.utilizzi(), d.dichiarato(), d.versamenti(), d.oggi());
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
            //un anno con domande da cui dipendono i numeri (non l'imposta da confermare) o con l'uso da registrare fa aspettare quelli dopo.
            //Gli acconti del bollo non fermano niente: cambiano solo il rigo RW8, e la catena degli anni la segue già Principale_RighiStampa
            boolean cambiaIDopo = !r.usoProposto().isEmpty()
                    || r.domande().stream().anyMatch(q -> !SecondoTempo(q.tipo()) && q.tipo() != Principale_RiportiGuida.Tipo.ACCONTI_BOLLO);
            if (daCompletare == null && cambiaIDopo) daCompletare = a;
        }
        return out;
    }

    /**
     * I riquadri della scheda: quelli di {@link #Esamina(Dati)} più uno vuoto per ogni anno che si può preparare e non c'è ancora. Gli anni vuoti
     * non cambiano gli altri: la catena degli anni è quella delle dichiarazioni che ci sono.
     *
     * @param daPreparare gli anni con dei movimenti ({@link Principale_DichiarazioneAnno#Anni}), quelli che la scheda non sa calcolare si ignorano
     */
    static List<Riquadro> ConAnniDaPreparare(Dati d, List<Integer> daPreparare) {
        java.util.TreeMap<Integer, Riquadro> out = new java.util.TreeMap<>();
        for (Riquadro r : Esamina(d)) out.put(r.anno(), r);
        for (int a : daPreparare) {
            if (a >= Principale_Versamenti.ANNO_MINIMO && a <= Principale_Versamenti.ANNO_MASSIMO && !out.containsKey(a)) out.put(a, Esamina(a, d, List.of(), null));
        }
        return new ArrayList<>(out.values());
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
        List<Mancanza> mancanze = new ArrayList<>();
        if (rt == null) mancanze.add(new Mancanza(Dichiarazioni.Famiglia.RT, "Manca il T/RT del " + anno + ", quindi plusvalenze, riporti e imposta non si calcolano."));
        if (rw == null) mancanze.add(new Mancanza(Dichiarazioni.Famiglia.RW, "Manca il W/RW del " + anno + ", quindi il bollo e gli acconti non si calcolano."));
        if (rt == null && rw == null) {
            return new Riquadro(anno, Stato.MANCA_DICHIARAZIONE, mancanze, List.of(), List.of(), List.of(), List.of(), BigDecimal.ZERO, null, RisposteDate.NESSUNA);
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
                primoTempo.add(ChiediPerdita(anno, m));
            }
            //Il credito che viene da una dichiarazione che il programma non ha: l'imposta sulle cripto c'è dal 2023, quindi dal 2024
            boolean rimborsoChiesto = primoTempo.stream().anyMatch(q -> q.tipo() == Principale_RiportiGuida.Tipo.RIMBORSO);
            if (rt45 == null && !rimborsoChiesto && anno > Principale_Riporti.PRIMO_ANNO_CRIPTO
                    && Archiviata(d, Dichiarazioni.Famiglia.RT, anno - 1) == null) {
                primoTempo.add(ChiediCreditoRt45(anno, null));
            }
            //Solo il modulo del 2024 ha la colonna della parte già compensata
            if (rt45 != null && rt45.signum() > 0 && Principale_Riporti.HaRt112Colonna2(anno) && d.Valore(VersamentiF24.CHIAVE_RT112_COL2, anno) == null) {
                primoTempo.add(ChiediCompensatoRt112(anno, rt45, null));
            }
            BigDecimal netto = Principale_Riporti.NettoArchiviato(d.elenco(), anno);
            BigDecimal derivati = Principale_Riporti.DerivatiArchiviati(d.elenco(), anno);
            BigDecimal criptoNelGruppo = CriptoNelGruppo(anno, netto);
            Principale_Riporti.Righi righi = RighiCripto(anno, d);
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
                    secondoTempo.add(ChiediImposta(Principale_RiportiGuida.Tipo.IMPOSTA_RT90, anno, righi.rt90(), null));
                }
            }

            // ------------------------------------------------------------------ redditi finanziari (derivati), 2024 e 2025
            if (derivati != null && derivati.signum() != 0 && Principale_RedditiFinanziari.AnnoCalcolabile(anno)) {
                BigDecimal c1 = d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), c2 = d.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno);
                if (c1 == null) {
                    primoTempo.add(ChiediCreditoRt111(anno, null));
                } else if (c1.signum() > 0 && c2 == null) {
                    primoTempo.add(ChiediCompensatoRt111(anno, c1, null));
                }
                BigDecimal nettoFin = Principale_Riporti.NettoFinanziario(anno, netto, derivati, null);
                Principale_Riporti.Proposta fin = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.FINANZIARIO, anno, nettoFin, d.minus(), d.utilizzi());
                Principale_RedditiFinanziari.Catena catena = Principale_RedditiFinanziari.Calcola(anno, nettoFin,
                        Principale_RedditiFinanziari.MinusUsate(anno, fin, d.minus(), d.utilizzi()), c1, c2);
                if (catena.Calcolata()) {
                    risultato.add(new Riga("Imposta sui redditi finanziari da versare", "RT74", catena.rt74(), SpiegazioniRighi.Voce.RT74, "1100"));
                    if (d.Valore(VersamentiF24.CHIAVE_RT74, anno) == null && catena.rt74().signum() > 0) {
                        secondoTempo.add(ChiediImposta(Principale_RiportiGuida.Tipo.IMPOSTA_RT74, anno, catena.rt74(), null));
                    }
                }
            }
            uso = Principale_RiportiGuida.UsoProposto(anno, rt, d.elenco(), d.minus(), d.utilizzi());
            if (Principale_RiportiGuida.Totale(uso).signum() <= 0) uso = List.of();
        }

        // ------------------------------------------------------------------ W/RW: il bollo
        BigDecimal col2 = d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno), col3 = d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno);
        if (rw != null) {
            Principale_Versamenti.Dati prima = BolloDellAnnoPrima(anno, d);
            Principale_RiportiGuida.Domanda bollo = Principale_RiportiGuida.DomandaRimborsoBollo(anno, d.versamenti(), prima, col2,
                    d.Valore(VersamentiF24.CHIAVE_RX27_COL4, anno - 1));
            if (bollo != null) {
                primoTempo.add(bollo);
            } else if (col2 == null && anno > Principale_Versamenti.ANNO_MINIMO && Archiviata(d, Dichiarazioni.Famiglia.RW, anno - 1) == null) {
                primoTempo.add(ChiediCreditoRw8(anno, null));
            }
            if (col2 != null && col2.signum() > 0 && col3 == null) {
                primoTempo.add(ChiediCompensatoRw8(anno, col2, null));
            }
        }

        //Gli acconti che non risultano tutti versati: chi non li ha versati lo dice qui. Ad anno finito, prima si possono ancora versare
        Principale_RiportiGuida.Domanda acconti = rw != null && anno > Principale_Versamenti.ANNO_MINIMO && d.oggi().getYear() > anno
                && Principale_RighiStampa.AccontiNonNoti(anno, d) != null ? ChiediAcconti(anno, d) : null;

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
        if (acconti != null) domande.add(acconti);
        if (primoTempo.isEmpty() && attesa == null) domande.addAll(secondoTempo);
        if (!primoTempo.isEmpty() || attesa != null) uso = List.of();

        Stato stato = !mancanze.isEmpty() || !domande.isEmpty() || !uso.isEmpty() || attesa != null ? Stato.DA_COMPLETARE
                : daVersare.signum() > 0 ? Stato.DA_VERSARE : Stato.COMPLETA;
        return new Riquadro(anno, stato, mancanze, domande, uso, risultato, righe, daVersare.setScale(2, RoundingMode.HALF_UP), attesa,
                RisposteDi(anno, d, anni, risultato));
    }

    private static BigDecimal CriptoNelGruppo(int anno, BigDecimal netto) {
        return Principale_Riporti.GruppoDelRisultatoCripto(anno) == Principale_Riporti.Gruppo.CRIPTO ? netto : null;
    }

    /** La catena dei righi delle plusvalenze dell'anno con i dati di adesso, la stessa del riquadro: i campi sono {@code null} dove non si calcola. */
    static Principale_Riporti.Righi RighiCripto(int anno, Dati d) {
        BigDecimal netto = Principale_Riporti.NettoArchiviato(d.elenco(), anno);
        return Principale_Riporti.CalcolaRighiDelloAnno(anno, CriptoNelGruppo(anno, netto), netto,
                Principale_Riporti.CorrispettiviECostiArchiviati(d.elenco(), anno), d.minus(), d.utilizzi(), d.EccedenzaRt45(anno)).righi();
    }

    /** Il W/RW dell'anno prima, con le colonne 2 e 3 che l'utente ha scritto: dice quanto credito del bollo ha lasciato. */
    private static Principale_Versamenti.Dati BolloDellAnnoPrima(int anno, Dati d) {
        return Principale_Versamenti.LeggiDati(anno - 1, d.Valore(VersamentiF24.CHIAVE_RT90, anno - 1), d.elenco())
                .ConColonneRw8(d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno - 1), d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno - 1));
    }

    // ------------------------------------------------------------------------------------------------ le domande, nuove e già risposte
    private static Principale_RiportiGuida.Domanda Importo(Principale_RiportiGuida.Tipo tipo, int anno, BigDecimal credito, BigDecimal valore,
            String titolo, String testo) {
        return new Principale_RiportiGuida.Domanda(tipo, anno, null, credito, valore, titolo, testo);
    }

    private static Principale_RiportiGuida.Domanda ChiediPerdita(int anno, Principale_Riporti.Minusvalenza m) {
        return new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.PERDITA, anno, m, null, null,
                "Perdita del " + anno + ", " + m.gruppo().testo.toLowerCase(),
                "Nel " + anno + " le " + m.gruppo().testo.toLowerCase() + " chiudono in perdita di " + Due(m.realizzata()) + " euro, di cui "
                + Due(m.riportabile()) + " euro si possono riportare fino al " + Principale_Riporti.UltimoAnno(anno) + "."
                + "\nSi usano negli anni dopo solo se la perdita è indicata nella dichiarazione del " + anno + ".");
    }

    private static Principale_RiportiGuida.Domanda ChiediCreditoRt45(int anno, BigDecimal valore) {
        return Importo(Principale_RiportiGuida.Tipo.CREDITO_RT45, anno, null, valore, "Credito d'imposta sulle plusvalenze dal " + (anno - 1),
                "Il programma non ha il T/RT del " + (anno - 1) + ", quindi non sa se da quella dichiarazione ti era avanzato un credito d'imposta sulle plusvalenze."
                + "\nSe c'era, è la parte riportata nel rigo RX21 colonna 5 della dichiarazione del " + (anno - 1) + "."
                + "\nScrivi zero se non c'era.");
    }

    private static Principale_RiportiGuida.Domanda ChiediCompensatoRt112(int anno, BigDecimal credito, BigDecimal valore) {
        return Importo(Principale_RiportiGuida.Tipo.COMPENSATO_RT112, anno, credito, valore, "Credito sulle plusvalenze già usato",
                "Del credito di " + Due(credito) + " euro, quanto hai già usato con il modello F24 per pagare altre imposte prima di presentare la dichiarazione?"
                + "\nScrivi zero se non l'hai usato.");
    }

    private static Principale_RiportiGuida.Domanda ChiediCreditoRt111(int anno, BigDecimal valore) {
        return Importo(Principale_RiportiGuida.Tipo.CREDITO_RT111, anno, null, valore, "Credito sui redditi finanziari dal " + (anno - 1),
                "Il " + anno + " ha redditi finanziari, per esempio derivati."
                + "\nSe dalla dichiarazione del " + (anno - 1) + " ti era avanzato un credito d'imposta su questi redditi, è la parte riportata nel rigo RX20 colonna 5."
                + "\nScrivi zero se non c'era.");
    }

    private static Principale_RiportiGuida.Domanda ChiediCompensatoRt111(int anno, BigDecimal credito, BigDecimal valore) {
        return Importo(Principale_RiportiGuida.Tipo.COMPENSATO_RT111, anno, credito, valore, "Credito sui redditi finanziari già usato",
                "Del credito di " + Due(credito) + " euro, quanto hai già usato con il modello F24 per pagare altre imposte prima di presentare la dichiarazione?"
                + "\nScrivi zero se non l'hai usato.");
    }

    private static Principale_RiportiGuida.Domanda ChiediCreditoRw8(int anno, BigDecimal valore) {
        return Importo(Principale_RiportiGuida.Tipo.CREDITO_RW8, anno, null, valore, "Credito del bollo dal " + (anno - 1),
                "Il programma non ha il W/RW del " + (anno - 1) + ", quindi non sa se gli acconti del bollo di quell'anno avevano superato l'imposta."
                + "\nSe sì, il credito è nel rigo RW8 colonna 6 della dichiarazione del " + (anno - 1) + ", meno la parte chiesta a rimborso in RX27 colonna 4."
                + "\nScrivi zero se non c'era.");
    }

    private static Principale_RiportiGuida.Domanda ChiediCompensatoRw8(int anno, BigDecimal credito, BigDecimal valore) {
        return Importo(Principale_RiportiGuida.Tipo.COMPENSATO_RW8, anno, credito, valore, "Credito del bollo già usato",
                "Del credito del bollo di " + Due(credito) + " euro, quanto hai già usato con il modello F24 per pagare altre imposte?"
                + "\nScrivi zero se non l'hai usato.");
    }

    private static Principale_RiportiGuida.Domanda ChiediAcconti(int anno, Dati d) {
        BigDecimal scritti = Principale_Versamenti.AccontiBollo(d.versamenti(), anno);
        return new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.ACCONTI_BOLLO, anno, null, scritti, null, "Acconti del bollo versati per il " + anno,
                "Nella scheda Versamenti " + (scritti.signum() > 0 ? "risultano " + Due(scritti) + " euro di acconti" : "non risultano acconti")
                + " del bollo per il " + anno + " (codici 1728 e 1729)."
                + "\nQuello che hai versato di acconto va nel rigo RW8 colonna 4."
                + "\nSe ne hai versati" + (scritti.signum() > 0 ? " altri" : "") + ", scrivili nella scheda Versamenti con l'anno " + anno + ", invece di rispondere qui."
                + "\nLa risposta riguarda solo il rigo del quadro: la scheda Versamenti non cambia.");
    }

    /**
     * L'imposta da confermare.
     *
     * @param calcolata quella che risulta con i dati di adesso
     * @param scritta   quella già scritta, che il campo mostra, {@code null} se non c'è: il campo si apre con quella calcolata
     */
    static Principale_RiportiGuida.Domanda ChiediImposta(Principale_RiportiGuida.Tipo tipo, int anno, BigDecimal calcolata, BigDecimal scritta) {
        boolean cripto = tipo == Principale_RiportiGuida.Tipo.IMPOSTA_RT90;
        String nome = cripto ? "sulle plusvalenze" : "sui redditi finanziari";
        return Importo(tipo, anno, null, scritta == null ? calcolata : scritta, "Imposta " + nome + " del " + anno,
                "Con i dati di adesso l'imposta " + nome + " da versare (" + (cripto ? Principale_Riporti.Nomi(anno).rt90() : "RT74") + ") risulta " + Due(calcolata) + " euro."
                + "\nSe nella dichiarazione presentata hai scritto un altro importo, correggilo qui: la scheda Versamenti parte da questo.");
    }

    /** @return l'imposta calcolata fra i righi che risultano, {@code null} se con i dati di adesso non si calcola */
    static BigDecimal Calcolata(List<Riga> risultato, Principale_RiportiGuida.Tipo tipo) {
        String codice = tipo == Principale_RiportiGuida.Tipo.IMPOSTA_RT90 ? "1715" : "1100";
        for (Riga x : risultato) if (codice.equals(x.codice()) && x.importo() != null) return x.importo();
        return null;
    }

    /**
     * Le risposte già date per l'anno, con le stesse condizioni delle domande: si ricostruiscono da quello che è scritto nel registro delle
     * minusvalenze e fra i valori dichiarati, quindi comprendono anche quelle date archiviando o scritte nelle schede Riporti e
     * Versamenti. Le minusvalenze scritte a mano non ci sono: si correggono in «Prima di cominciare».
     */
    private static RisposteDate RisposteDi(int anno, Dati d, List<Integer> anni, List<Riga> risultato) {
        List<Principale_RiportiGuida.Domanda> date = new ArrayList<>();
        List<String> diverse = new ArrayList<>();
        BigDecimal usoRegistrato = BigDecimal.ZERO;
        List<Principale_Riporti.Utilizzo> usoNuovo = null;
        Dichiarazioni.Dichiarazione rt = Archiviata(d, Dichiarazioni.Famiglia.RT, anno);
        if (rt != null) {
            Integer primoConRt = anni.stream().filter(a -> Archiviata(d, Dichiarazioni.Famiglia.RT, a) != null).findFirst().orElse(null);
            for (Principale_Riporti.Minusvalenza m : d.minus()) {
                if (Principale_Riporti.PROVENIENZA_MANUALE.equals(m.provenienza()) || m.riportabile().signum() <= 0
                        || Principale_RiportiGuida.RispostaNota(m) == null) continue;
                if (m.origine() == anno) {
                    date.add(ChiediPerdita(anno, m));
                } else if (primoConRt != null && primoConRt == anno && m.origine() < anno && !anni.contains(m.origine())
                        && anno <= Principale_Riporti.UltimoAnno(m.origine())) {
                    //di un anno che la scheda non mostra: si corregge nella prima sezione, una volta sola
                    date.add(new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.CONFERMA, anno, m, null, null,
                            "Minusvalenza del " + m.origine() + ", " + m.gruppo().testo.toLowerCase(),
                            "La dichiarazione del " + m.origine() + " chiude in perdita di " + Due(m.realizzata()) + " euro, di cui " + Due(m.riportabile())
                            + " euro si possono riportare fino al " + Principale_Riporti.UltimoAnno(m.origine()) + "."
                            + "\nSi usano solo se la perdita è indicata in quella dichiarazione."));
                }
            }

            BigDecimal rt45 = d.Valore(VersamentiF24.CHIAVE_RT45, anno);
            if (rt45 != null) {
                Credito(date, diverse, anno, rt45, d.Valore(VersamentiF24.CHIAVE_RX21_COL4, anno - 1), Archiviata(d, Dichiarazioni.Famiglia.RT, anno - 1) != null,
                        rimborso -> Principale_RiportiGuida.DomandaRimborso(anno, d.elenco(), d.minus(), d.utilizzi(), null, d.EccedenzaRt45(anno - 1), rimborso),
                        ChiediCreditoRt45(anno, rt45), "Il credito sulle plusvalenze del " + (anno - 1), "T/RT");
                BigDecimal usato = d.Valore(VersamentiF24.CHIAVE_RT112_COL2, anno);
                if (rt45.signum() > 0 && usato != null && Principale_Riporti.HaRt112Colonna2(anno)) date.add(ChiediCompensatoRt112(anno, rt45, usato));
            }
            BigDecimal derivati = Principale_Riporti.DerivatiArchiviati(d.elenco(), anno);
            if (derivati != null && derivati.signum() != 0 && Principale_RedditiFinanziari.AnnoCalcolabile(anno)) {
                BigDecimal c1 = d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), c2 = d.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno);
                if (c1 != null) date.add(ChiediCreditoRt111(anno, c1));
                if (c1 != null && c1.signum() > 0 && c2 != null) date.add(ChiediCompensatoRt111(anno, c1, c2));
            }

            for (Principale_Riporti.Utilizzo u : d.utilizzi()) if (u.anno() == anno) usoRegistrato = usoRegistrato.add(u.importo());
            if (usoRegistrato.signum() > 0) {
                List<Principale_Riporti.Utilizzo> daCapo = Principale_RiportiGuida.UsoRicalcolato(anno, rt, d.minus(), d.utilizzi());
                if (!PerMinusvalenza(daCapo, anno).equals(PerMinusvalenza(d.utilizzi(), anno))) {
                    usoNuovo = daCapo;
                    diverse.add("Le minusvalenze registrate come usate nel " + anno + " sono " + Due(usoRegistrato) + " euro, con i dati di adesso risultano "
                            + Due(Principale_RiportiGuida.Totale(daCapo)) + " euro.");
                }
            }
        }

        if (Archiviata(d, Dichiarazioni.Famiglia.RW, anno) != null) {
            BigDecimal col2 = d.Valore(VersamentiF24.CHIAVE_RW8_COL2, anno), col3 = d.Valore(VersamentiF24.CHIAVE_RW8_COL3, anno);
            if (col2 != null) {
                Credito(date, diverse, anno, col2, d.Valore(VersamentiF24.CHIAVE_RX27_COL4, anno - 1), Archiviata(d, Dichiarazioni.Famiglia.RW, anno - 1) != null,
                        rimborso -> Principale_RiportiGuida.DomandaRimborsoBollo(anno, d.versamenti(), BolloDellAnnoPrima(anno, d), null, rimborso),
                        ChiediCreditoRw8(anno, col2), "Il credito del bollo del " + (anno - 1), "W/RW");
                if (col2.signum() > 0 && col3 != null) date.add(ChiediCompensatoRw8(anno, col2, col3));
            }
            if (d.Valore(VersamentiF24.CHIAVE_RW8_ACCONTI, anno) != null) date.add(ChiediAcconti(anno, d));
        }

        //L'imposta per ultima, come nelle domande: dipende da tutte le altre
        if (rt != null) {
            for (Principale_RiportiGuida.Tipo t : new Principale_RiportiGuida.Tipo[]{Principale_RiportiGuida.Tipo.IMPOSTA_RT90, Principale_RiportiGuida.Tipo.IMPOSTA_RT74}) {
                BigDecimal scritta = d.Valore(t.chiave, anno), calcolata = Calcolata(risultato, t);
                if (scritta == null || calcolata == null || (scritta.signum() == 0 && calcolata.signum() == 0)) continue;
                date.add(ChiediImposta(t, anno, calcolata, scritta));
                if (scritta.compareTo(calcolata) != 0) {
                    diverse.add("L'imposta " + (t == Principale_RiportiGuida.Tipo.IMPOSTA_RT90 ? "sulle plusvalenze" : "sui redditi finanziari") + " scritta è "
                            + Due(scritta) + " euro, con i dati di adesso risulta " + Due(calcolata) + " euro.");
                }
            }
        }
        return new RisposteDate(date, usoRegistrato, usoNuovo, diverse);
    }

    /**
     * La risposta su un credito dell'anno prima (RT45 o RW8 colonna 2). Se l'anno prima ha una dichiarazione archiviata che lascia un
     * credito si richiede la parte chiesta a rimborso, altrimenti si corregge l'importo scritto.
     *
     * @param scritto  il credito scritto per l'anno
     * @param rimborso la parte chiesta a rimborso detta dall'utente, {@code null} se non c'è
     * @param chiedi   la domanda sul rimborso, dato quello con cui si apre: {@code null} se l'anno prima non lascia un credito
     * @param aMano    la domanda sull'importo, per quando il credito non viene da una dichiarazione archiviata
     */
    private static void Credito(List<Principale_RiportiGuida.Domanda> date, List<String> diverse, int anno, BigDecimal scritto, BigDecimal rimborso,
            boolean primaArchiviata, java.util.function.Function<BigDecimal, Principale_RiportiGuida.Domanda> chiedi,
            Principale_RiportiGuida.Domanda aMano, String nome, String quadro) {
        Principale_RiportiGuida.Domanda q = chiedi.apply(rimborso);
        if (q != null) {
            BigDecimal noto = rimborso == null ? BigDecimal.ZERO : rimborso, risulta = Principale_RiportiGuida.Rt45Da(q.credito(), noto);
            if (scritto.compareTo(risulta) == 0) {
                date.add(new Principale_RiportiGuida.Domanda(q.tipo(), anno, null, q.credito(), noto, q.titolo(), q.testo()));
                return;
            }
            //Il credito scritto non è quello che risulta: si corregge l'importo, aperto con quello scritto, così salvare senza toccarlo non lo cambia
            date.add(new Principale_RiportiGuida.Domanda(aMano.tipo(), anno, null, null, scritto, aMano.titolo(),
                    "Con i dati di adesso il " + quadro + " del " + (anno - 1) + " archiviato lascia un credito di " + Due(q.credito()) + " euro"
                    + (noto.signum() == 0 ? "." : ", di cui " + Due(noto) + " chiesti a rimborso nel rigo " + q.tipo().rigoRimborso + " colonna 4.")
                    + "\nDa riportare risultano " + Due(risulta) + " euro, e qui ne sono scritti " + Due(scritto) + "."));
            diverse.add(nome + " scritto nel " + anno + " è " + Due(scritto) + " euro, con i dati di adesso risulta " + Due(risulta) + " euro.");
        } else if (!primaArchiviata) {
            date.add(aMano);
        } else if (scritto.signum() > 0) {
            date.add(new Principale_RiportiGuida.Domanda(aMano.tipo(), anno, null, null, scritto, aMano.titolo(),
                    "Con i dati di adesso il " + quadro + " del " + (anno - 1) + " archiviato non lascia un credito da riportare, e qui ne sono scritti " + Due(scritto) + " euro."
                    + "\nScrivi zero se non c'era."));
            diverse.add(nome + " scritto nel " + anno + " è " + Due(scritto) + " euro, con i dati di adesso risulta zero.");
        }
    }

    /** Gli utilizzi di un anno per minusvalenza, confrontabili: gli importi senza zeri in coda. */
    private static java.util.Map<Integer, BigDecimal> PerMinusvalenza(List<Principale_Riporti.Utilizzo> utilizzi, int anno) {
        java.util.Map<Integer, BigDecimal> out = new java.util.TreeMap<>();
        for (Principale_Riporti.Utilizzo u : utilizzi) if (u.anno() == anno) out.merge(u.minusId(), u.importo(), BigDecimal::add);
        out.replaceAll((k, v) -> v.stripTrailingZeros());
        out.values().removeIf(v -> v.signum() == 0);
        return out;
    }

    /**
     * Che cosa chiedere dopo una correzione: le domande che le risposte corrette hanno fatto nascere e l'imposta già scritta, se quella
     * calcolata è cambiata e non è più quella.
     *
     * @param prima    il riquadro com'era prima della correzione
     * @param dopo     il riquadro riletto dopo
     * @param risposte le risposte appena corrette: una tolta apposta e un'imposta appena riscritta non si richiedono subito
     */
    static List<Principale_RiportiGuida.Domanda> DaChiedereDopo(Riquadro prima, Riquadro dopo, List<Principale_RiportiGuida.Risposta> risposte) {
        java.util.Set<Principale_RiportiGuida.Tipo> escluse = new java.util.HashSet<>();
        for (Principale_RiportiGuida.Domanda q : prima.domande()) escluse.add(q.tipo());
        for (Principale_RiportiGuida.Risposta r : risposte) {
            Principale_RiportiGuida.Domanda q = r.domanda();
            boolean tolta = r.indicata() == null && r.rimborso() == null;
            boolean riscritta = SecondoTempo(q.tipo()) && r.rimborso() != null && r.rimborso().compareTo(q.rimborsoNoto()) != 0;
            if (tolta || riscritta) escluse.add(q.tipo());
        }
        List<Principale_RiportiGuida.Domanda> out = new ArrayList<>();
        for (Principale_RiportiGuida.Domanda q : dopo.domande()) if (!escluse.contains(q.tipo())) out.add(q);
        for (Principale_RiportiGuida.Domanda q : ImposteDaAggiornare(dopo)) {
            BigDecimal comEra = Calcolata(prima.risultato(), q.tipo());
            if (!escluse.contains(q.tipo()) && (comEra == null || q.rimborsoNoto().compareTo(comEra) != 0)) out.add(q);
        }
        return out;
    }

    /** @return una domanda per ogni imposta scritta che non è quella che risulta, aperta con quella che risulta adesso */
    static List<Principale_RiportiGuida.Domanda> ImposteDaAggiornare(Riquadro r) {
        List<Principale_RiportiGuida.Domanda> out = new ArrayList<>();
        for (Principale_RiportiGuida.Domanda q : r.date().domande()) {
            if (!SecondoTempo(q.tipo())) continue;
            BigDecimal calcolata = Calcolata(r.risultato(), q.tipo());
            if (calcolata.compareTo(q.rimborsoNoto()) == 0) continue;
            Principale_RiportiGuida.Domanda nuova = ChiediImposta(q.tipo(), r.anno(), calcolata, null);
            out.add(new Principale_RiportiGuida.Domanda(nuova.tipo(), nuova.anno(), null, null, calcolata, nuova.titolo(),
                    nuova.testo() + "\nAdesso sono scritti " + Due(q.rimborsoNoto()) + " euro."));
        }
        return out;
    }

    /** @return la riga di stato del riquadro, in parole semplici */
    public static String Riassunto(Riquadro r) {
        return switch (r.stato()) {
            case MANCA_DICHIARAZIONE -> "Il T/RT e il W/RW del " + r.anno() + " sono ancora da preparare.";
            case COMPLETA -> "Completa: non manca niente e non resta niente da versare.";
            case DA_VERSARE -> "Restano da versare " + Due(r.daVersare()) + " euro.";
            case DA_COMPLETARE -> {
                int n = r.DaFare();
                String cose = n == 0 ? "" : (n == 1 ? " Manca una risposta." : " Mancano " + n + " risposte.");
                //qui ne manca al massimo una: se mancano tutte e due lo stato è MANCA_DICHIARAZIONE
                yield "Da completare." + (r.mancanze().isEmpty() ? "" : " Manca il " + r.mancanze().get(0).famiglia().Etichetta + ".") + cose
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
        //una risposta che non coincide più: i numeri sono quelli di prima, ma la sezione ha qualcosa da rivedere
        for (String x : r.date().diverse()) sb.append(x).append(';');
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
