package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * La guida dell'archiviazione del T/RT: i dati dei riporti che il programma non può avere e che cambiano un numero della scheda
 * {@link Principale_Riporti}. Non ha parti grafiche: {@link GUI_RiportiGuida} mostra le domande e passa le risposte a {@link #Applica}.
 *
 * <p>Si chiede solo quello che manca e che serve:
 * <ul>
 * <li>la perdita dell'anno che si archivia, se sarà indicata in dichiarazione (da quello dipende se si riporta);</li>
 * <li>una minusvalenza di un anno prima che avrebbe plusvalenze su cui usarla ma non è ancora segnata come indicata;</li>
 * <li>la parte dell'eccedenza dell'anno prima chiesta a rimborso nel rigo RX21 colonna 4, quando l'RT45 non è stato scritto.</li>
 * </ul>
 * Non si chiede niente che non cambi un valore (RT44, RT42, gli altri redditi finanziari, gli importi compensati in F24: il quadro RT non
 * ha dove usarli). Una risposta data non si richiede più. La guida scrive solo nelle tabelle dei riporti e nei valori dichiarati, mai nei
 * totali, nelle opzioni o nel manifest della dichiarazione, che restano quelli della tabella.
 */
public final class Principale_RiportiGuida {

    private Principale_RiportiGuida() {
    }

    /** Il tipo di domanda. */
    public enum Tipo {
        /** La perdita dell'anno si indica in dichiarazione? */
        PERDITA((String) null, (String) null),
        /** Una minusvalenza di un anno prima è indicata nella sua dichiarazione? */
        CONFERMA((String) null, (String) null),
        /** Quanta eccedenza d'imposta dell'anno prima è stata chiesta a rimborso (T/RT)? */
        RIMBORSO("RX21", "RT45"),
        /** Quanto credito del bollo dell'anno prima è stato chiesto a rimborso (W/RW)? */
        RIMBORSO_BOLLO("RX27", "RW8 colonna 2"),
        //Le domande «importo» della scheda Le mie dichiarazioni (21/12/2026): un valore scritto così com'è fra i valori dichiarati
        /** Il credito d'imposta sulle plusvalenze riportato da una dichiarazione che il programma non ha (RT45). */
        CREDITO_RT45(VersamentiF24.CHIAVE_RT45, SpiegazioniRighi.Voce.RT45),
        /** Il credito del bollo riportato da una dichiarazione che il programma non ha (RW8 colonna 2). */
        CREDITO_RW8(VersamentiF24.CHIAVE_RW8_COL2, SpiegazioniRighi.Voce.RW8_COL2),
        /** La parte del credito del bollo già usata con il modello F24 (RW8 colonna 3). */
        COMPENSATO_RW8(VersamentiF24.CHIAVE_RW8_COL3, SpiegazioniRighi.Voce.RW8_COL3),
        /** Il credito dei redditi finanziari riportato dalla dichiarazione precedente (RT111 colonna 1). */
        CREDITO_RT111(VersamentiF24.CHIAVE_RT111_COL1, SpiegazioniRighi.Voce.RT111_COL1),
        /** La parte di quel credito già usata con il modello F24 (RT111 colonna 2). */
        COMPENSATO_RT111(VersamentiF24.CHIAVE_RT111_COL2, SpiegazioniRighi.Voce.RT111_COL2),
        /** La parte del credito sulle plusvalenze già usata con il modello F24 (RT112 colonna 2, solo per il 2024). */
        COMPENSATO_RT112(VersamentiF24.CHIAVE_RT112_COL2, SpiegazioniRighi.Voce.RT112_COL2),
        /** L'imposta sulle plusvalenze della dichiarazione (RT90), con la proposta calcolata. */
        IMPOSTA_RT90(VersamentiF24.CHIAVE_RT90, SpiegazioniRighi.Voce.RT90),
        /** L'imposta sui redditi finanziari della dichiarazione (RT74), con la proposta calcolata. */
        IMPOSTA_RT74(VersamentiF24.CHIAVE_RT74, SpiegazioniRighi.Voce.RT74);

        /** Il rigo di RX in cui si chiede il rimborso, {@code null} per le altre domande. */
        public final String rigoRimborso;
        /** Il rigo che riceve l'importo che resta da riportare, {@code null} per le altre domande. */
        public final String rigoRiporto;
        /** Per le domande «importo»: la chiave dei valori dichiarati in cui si scrive la risposta, {@code null} per le altre. */
        public final String chiave;
        /** Per le domande «importo»: il rigo che la risposta riempie, per la spiegazione, {@code null} per le altre. */
        public final SpiegazioniRighi.Voce rigo;

        Tipo(String rigoRimborso, String rigoRiporto) {
            this.rigoRimborso = rigoRimborso;
            this.rigoRiporto = rigoRiporto;
            this.chiave = null;
            this.rigo = null;
        }

        Tipo(String chiave, SpiegazioniRighi.Voce rigo) {
            this.rigoRimborso = null;
            this.rigoRiporto = null;
            this.chiave = chiave;
            this.rigo = rigo;
        }

        /** @return {@code true} se è la domanda sulla parte chiesta a rimborso (T/RT o W/RW) */
        public boolean Rimborso() {
            return rigoRimborso != null;
        }

        /**
         * @return {@code true} se la risposta è un importo da scrivere così com'è nella chiave {@link #chiave}: zero è una risposta, un
         *         campo vuoto no
         */
        public boolean Importo() {
            return chiave != null;
        }
    }

    /**
     * Una domanda. Per {@link Tipo#PERDITA} e {@link Tipo#CONFERMA} serve {@code minus}, per {@link Tipo#RIMBORSO} serve {@code credito}
     * (l'eccedenza dell'anno prima) e {@code rimborsoNoto} (quello già detto, {@code null} se non c'è). Per le domande
     * {@linkplain Tipo#Importo() importo} {@code rimborsoNoto} è il valore con cui il campo si apre (la proposta del programma,
     * {@code null} se non ce n'è una) e {@code credito} serve solo per quelle sulla parte già usata con il modello F24, che non lo può superare.
     */
    public record Domanda(Tipo tipo, int anno, Principale_Riporti.Minusvalenza minus, BigDecimal credito, BigDecimal rimborsoNoto,
            String titolo, String testo) {
    }

    /** Le domande di un anno, in ordine. */
    public record Esito(int anno, List<Domanda> domande) {

        public boolean Vuoto() {
            return domande.isEmpty();
        }
    }

    /**
     * La risposta a una domanda: {@code indicata} per perdita e conferma ({@code null} = deciderà dopo, non si scrive niente),
     * {@code rimborso} per l'eccedenza ({@code null} = non risponde).
     */
    public record Risposta(Domanda domanda, Boolean indicata, BigDecimal rimborso) {
    }

    /** L'elenco con la bozza al posto di quello che c'è già in archivio per lo stesso anno e quadro. */
    static List<Dichiarazioni.Dichiarazione> ConBozza(List<Dichiarazioni.Dichiarazione> archivio, Dichiarazioni.Dichiarazione bozza) {
        List<Dichiarazioni.Dichiarazione> out = new ArrayList<>();
        out.add(bozza);
        for (Dichiarazioni.Dichiarazione d : archivio) {
            if (d.Fam == bozza.Fam && d.Anno.equals(bozza.Anno)) continue;
            out.add(d);
        }
        return out;
    }

    /** Le domande per la bozza che sta per essere archiviata, con i dati dell'utente letti dal database. */
    public static Esito Esamina(Dichiarazioni.Dichiarazione bozza) {
        int anno = AnnoDi(bozza);
        if (anno < 0) return new Esito(anno, List.of());
        return Esamina(anno, bozza, Dichiarazioni.Elenco(), RiportiFiscali.LeggiMinusvalenze(), RiportiFiscali.LeggiUtilizzi(),
                VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, anno),
                VersamentiF24.LeggiEccedenzaRt45(anno - 1),
                VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, anno - 1));
    }

    private static int AnnoDi(Dichiarazioni.Dichiarazione bozza) {
        if (bozza == null || bozza.Fam != Dichiarazioni.Famiglia.RT) return -1;
        try {
            return Integer.parseInt(bozza.Anno.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * @param bozza la dichiarazione T/RT che si sta per archiviare: i suoi valori sono quelli dell'anno, non quelli di una già archiviata
     * @param archivio le dichiarazioni archiviate
     * @param rt45 l'RT45 scritto per l'anno, {@code null} se non c'è
     * @param rt45Prima il credito che l'anno prima poteva usare ({@link Principale_Riporti#EccedenzaDisponibile}), {@code null} se non c'è
     * @param rimborsoPrima l'RX21 colonna 4 dell'anno prima, {@code null} se non è stato detto
     */
    public static Esito Esamina(int anno, Dichiarazioni.Dichiarazione bozza, List<Dichiarazioni.Dichiarazione> archivio,
            List<Principale_Riporti.Minusvalenza> minus, List<Principale_Riporti.Utilizzo> utilizzi, BigDecimal rt45, BigDecimal rt45Prima,
            BigDecimal rimborsoPrima) {
        List<Domanda> domande = new ArrayList<>();
        if (AnnoDi(bozza) != anno) return new Esito(anno, domande);
        List<Dichiarazioni.Dichiarazione> elenco = ConBozza(archivio, bozza);

        //La perdita dell'anno: serve sapere se sarà indicata in dichiarazione, da quello dipende se si riporta
        for (Principale_Riporti.Minusvalenza m : Principale_Riporti.DaDichiarazioni(List.of(bozza), minus)) {
            if (m.origine() != anno || m.riportabile().signum() <= 0) continue;
            domande.add(new Domanda(Tipo.PERDITA, anno, m, null, null, "Perdita del " + anno + ", " + m.gruppo().testo.toLowerCase(),
                    "Il T/RT " + anno + " chiude in perdita di " + Due(m.realizzata()) + " euro, di cui " + Due(m.riportabile())
                    + " euro riportabili fino al " + Principale_Riporti.UltimoAnno(anno) + ". Una minusvalenza indicata nella dichiarazione si "
                    + "usa contro le plusvalenze degli anni dopo, una non indicata non si usa." + (m.nota().isBlank() ? "" : " " + m.nota())));
        }

        //Una minusvalenza di un anno prima ancora da confermare, quando quest'anno ci sono plusvalenze su cui usarla
        BigDecimal cripto = Principale_Versamenti.Numero(bozza.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS));
        BigDecimal derivati = Principale_Versamenti.Numero(bozza.Totali.get(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO));
        BigDecimal nettoCripto = Principale_Riporti.GruppoDelRisultatoCripto(anno) == Principale_Riporti.Gruppo.CRIPTO ? cripto : null;
        BigDecimal baseCripto = Principale_Riporti.Base(Principale_Riporti.Gruppo.CRIPTO, anno, nettoCripto);
        BigDecimal baseFin = Principale_Riporti.Base(Principale_Riporti.Gruppo.FINANZIARIO, anno,
                Principale_Riporti.NettoFinanziario(anno, cripto, derivati, null));
        for (Principale_Riporti.Minusvalenza m : minus) {
            if (m.indicata() || !Principale_Riporti.PROVENIENZA_DICHIARAZIONE.equals(m.provenienza())) continue;
            if (m.origine() >= anno || anno > Principale_Riporti.UltimoAnno(m.origine()) || m.riportabile().signum() <= 0) continue;
            BigDecimal residuo = Principale_Riporti.Residuo(m, utilizzi, anno);
            if (residuo.signum() <= 0) continue;
            BigDecimal base = m.gruppo() == Principale_Riporti.Gruppo.CRIPTO ? baseCripto : baseFin;
            if (base.signum() <= 0) continue;
            domande.add(new Domanda(Tipo.CONFERMA, anno, m, null, null, "Minusvalenza del " + m.origine() + ", " + m.gruppo().testo.toLowerCase(),
                    "Nel " + anno + " ci sono " + Due(base) + " euro di plusvalenze su cui usarla, e ne restano da usare " + Due(residuo)
                    + " euro. Finché non risulta indicata nella dichiarazione del " + m.origine() + " non si usa."));
        }

        //L'eccedenza dell'anno prima: nell'RT45 entra quanto era in colonna 5 del rigo RX21, non quanto era chiesto a rimborso
        Domanda rimborso = DomandaRimborso(anno, elenco, minus, utilizzi, rt45, rt45Prima, rimborsoPrima);
        if (rimborso != null) domande.add(rimborso);
        return new Esito(anno, domande);
    }

    /**
     * La domanda sulla parte dell'eccedenza dell'anno prima chiesta a rimborso, o {@code null} se non c'è niente da chiedere: l'anno prima
     * non ha un T/RT archiviato, non ha lasciato eccedenza oppure l'anno non porta un RT45.
     *
     * @param rt45 se l'RT45 dell'anno è già scritto non si chiede, tranne quando {@code rt45} è passato come {@code null} per forzare la
     *             domanda (la scheda la usa per correggere una risposta)
     */
    public static Domanda DomandaRimborso(int anno, List<Dichiarazioni.Dichiarazione> elenco, List<Principale_Riporti.Minusvalenza> minus,
            List<Principale_Riporti.Utilizzo> utilizzi, BigDecimal rt45, BigDecimal rt45Prima, BigDecimal rimborsoPrima) {
        if (rt45 != null) return null;
        Principale_Riporti.PropostaRt45 p = Principale_Riporti.ProponiRt45(anno, elenco, minus, utilizzi, rt45Prima, null);
        if (p.importo() == null || p.importo().signum() <= 0) return null;
        int prima = anno - 1;
        return new Domanda(Tipo.RIMBORSO, anno, null, p.importo(), rimborsoPrima, "Eccedenza del " + prima,
                "Il T/RT " + prima + " lascia un'eccedenza di " + Due(p.importo()) + " euro nel rigo " + Principale_Riporti.Nomi(prima).credito()
                + ". Nel rigo RT45 del " + anno + " entra solo la parte che nel rigo RX21 era in colonna 5, non quella chiesta a rimborso in "
                + "colonna 4. " + Principale_Riporti.NotaCompensazione(anno));
    }

    /**
     * La domanda sulla parte del credito del bollo dell'anno prima chiesta a rimborso nel rigo RX27 colonna 4, o {@code null} se non
     * c'è niente da chiedere: l'anno prima non ha un W/RW archiviato, non ha lasciato credito o l'anno non è il primo del bollo.
     *
     * @param rw8Colonna2 se la colonna 2 dell'anno è già scritta non si chiede, tranne quando è passata come {@code null}
     */
    public static Domanda DomandaRimborsoBollo(int anno, List<Principale_Versamenti.Versamento> pagamenti, Principale_Versamenti.Dati prima,
            BigDecimal rw8Colonna2, BigDecimal rimborsoPrima) {
        if (rw8Colonna2 != null || anno <= Principale_Versamenti.ANNO_MINIMO) return null;
        Principale_Versamenti.PropostaColonna2 p = Principale_Versamenti.ProponiColonna2(prima, pagamenti, null);
        if (p.importo() == null || p.importo().signum() <= 0) return null;
        return new Domanda(Tipo.RIMBORSO_BOLLO, anno, null, p.importo(), rimborsoPrima, "Credito del bollo del " + (anno - 1),
                "Il W/RW " + (anno - 1) + " chiude con un credito di " + Due(p.importo()) + " euro in RW8 colonna 6. Nella colonna 2 del " + anno
                + " il programma riporta quello che resta dopo il rimborso chiesto in RX27 colonna 4. Per RW8 colonna 2 le istruzioni dicono "
                + "solo «il credito che risulta dalla dichiarazione precedente», e un credito rimborsato non si riporta. La parte compensata "
                + "con il modello F24 è quella della colonna 3 e non si toglie qui.");
    }

    /** Le domande per il W/RW che si sta per archiviare, con i dati dell'utente letti dal database. */
    public static Esito EsaminaRw(Dichiarazioni.Dichiarazione bozza) {
        int anno;
        try {
            anno = bozza == null || bozza.Fam != Dichiarazioni.Famiglia.RW ? -1 : Integer.parseInt(bozza.Anno.trim());
        } catch (NumberFormatException e) {
            anno = -1;
        }
        List<Domanda> domande = new ArrayList<>();
        if (anno < 0) return new Esito(anno, domande);
        Domanda d = DomandaRimborsoBollo(anno, VersamentiF24.Leggi(),
                Principale_Versamenti.LeggiDati(anno - 1, VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, anno - 1)),
                VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, anno), VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, anno - 1));
        if (d != null) domande.add(d);
        return new Esito(anno, domande);
    }

    /**
     * Le domande sul bollo prima di archiviare un W/RW: se non c'è niente da chiedere non mostra niente.
     *
     * @return le risposte da scrivere dopo l'archiviazione, {@code null} se non ce ne sono
     */
    public static List<Risposta> ChiediPrimaDiArchiviareRw(java.awt.Window owner, Dichiarazioni.Dichiarazione bozza) {
        Esito e = EsaminaRw(bozza);
        if (e.Vuoto()) return null;
        return GUI_RiportiGuida.Chiedi(owner, "Bollo del " + e.anno(),
                "Prima di archiviare il W/RW " + e.anno() + " manca un dato sul credito del bollo dell'anno prima. "
                + "La risposta si scrive nella scheda Versamenti solo se l'archiviazione riesce, e non cambia i valori della dichiarazione.",
                e.domande(), "Salva e archivia");
    }

    /** Scrive le risposte date prima di archiviare un W/RW, dopo che l'archiviazione è riuscita. */
    public static void ScriviDopoArchiviazioneRw(java.awt.Window owner, List<Risposta> risposte) {
        if (risposte != null && !Applica(risposte)) {
            Messaggi.WarningMessage("Versamenti", "Una risposta sul bollo non si è potuta scrivere.",
                    "Si può correggere nella scheda Versamenti.", owner);
        }
    }

    /**
     * Controlla la parte chiesta a rimborso scritta dall'utente.
     *
     * @param tipo {@link Tipo#RIMBORSO} o {@link Tipo#RIMBORSO_BOLLO}, per dire il rigo giusto di RX
     * @return il motivo per cui non va bene, {@code null} se va bene
     */
    public static String ControllaRimborso(Tipo tipo, BigDecimal credito, BigDecimal rimborso) {
        if (rimborso == null) return null;
        if (rimborso.signum() < 0) return "L'importo chiesto a rimborso non può essere negativo.";
        if (rimborso.compareTo(credito) > 0) return "L'importo chiesto a rimborso supera l'eccedenza di " + Due(credito) + " euro.";
        if (rimborso.signum() > 0 && rimborso.compareTo(Principale_Riporti.MINIMO_RIMBORSO) < 0) {
            return "Il rimborso nel rigo " + tipo.rigoRimborso + " colonna 4 non può essere inferiore a " + Principale_Riporti.MINIMO_RIMBORSO.toPlainString() + " euro.";
        }
        return null;
    }

    /** L'RT45 che risulta da una parte chiesta a rimborso: l'eccedenza meno il rimborso, in euro interi. */
    public static BigDecimal Rt45Da(BigDecimal credito, BigDecimal rimborso) {
        BigDecimal r = rimborso == null ? BigDecimal.ZERO : rimborso;
        return credito.subtract(r).max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP);
    }

    /**
     * Scrive le risposte: le minusvalenze nel registro dei riporti, il rimborso e l'RT45 fra i valori dichiarati. Una risposta
     * {@code null} o rimandata non scrive niente.
     *
     * @return {@code false} se qualcosa non si è potuto scrivere (il resto è stato scritto)
     */
    public static boolean Applica(List<Risposta> risposte) {
        boolean ok = true;
        for (Risposta r : risposte) {
            Domanda d = r.domanda();
            switch (d.tipo()) {
                case PERDITA, CONFERMA -> {
                    if (r.indicata() == null) break;
                    Principale_Riporti.Minusvalenza m = d.minus();
                    Principale_Riporti.Minusvalenza scritta = new Principale_Riporti.Minusvalenza(m.id(), m.gruppo(), m.origine(), m.realizzata(),
                            m.riportabile(), r.indicata(), r.indicata() ? m.provenienza() : Principale_Riporti.PROVENIENZA_RISPOSTA, m.nota());
                    if (RiportiFiscali.ScriviMinusvalenza(scritta) < 0) ok = false;
                }
                case CREDITO_RT45, CREDITO_RW8, COMPENSATO_RW8, CREDITO_RT111, COMPENSATO_RT111, COMPENSATO_RT112, IMPOSTA_RT90, IMPOSTA_RT74 -> {
                    if (r.rimborso() == null) break;
                    if (r.rimborso().signum() < 0) {
                        ok = false;
                        break;
                    }
                    //Tutti i valori dichiarati sono in unità di euro, come la dichiarazione
                    if (!VersamentiF24.ScriviDichiarato(d.tipo().chiave, d.anno(), r.rimborso().setScale(0, RoundingMode.HALF_UP))) ok = false;
                }
                case RIMBORSO, RIMBORSO_BOLLO -> {
                    if (r.rimborso() == null) break;
                    if (ControllaRimborso(d.tipo(), d.credito(), r.rimborso()) != null) {
                        ok = false;
                        break;
                    }
                    boolean bollo = d.tipo() == Tipo.RIMBORSO_BOLLO;
                    if (!VersamentiF24.ScriviDichiarato(bollo ? VersamentiF24.CHIAVE_RX27_COL4 : VersamentiF24.CHIAVE_RX21_COL4, d.anno() - 1, r.rimborso())) ok = false;
                    if (!VersamentiF24.ScriviDichiarato(bollo ? VersamentiF24.CHIAVE_RW8_COL2 : VersamentiF24.CHIAVE_RT45, d.anno(), Rt45Da(d.credito(), r.rimborso()))) ok = false;
                }
            }
        }
        return ok;
    }

    /**
     * La risposta già data su una minusvalenza: indicata, non indicata oppure, per una letta dalla dichiarazione e non ancora confermata,
     * nessuna.
     *
     * @return {@code null} se l'utente non ha ancora risposto
     */
    static Boolean RispostaNota(Principale_Riporti.Minusvalenza m) {
        if (m.indicata()) return Boolean.TRUE;
        return Principale_Riporti.PROVENIENZA_DICHIARAZIONE.equals(m.provenienza()) ? null : Boolean.FALSE;
    }

    /**
     * Controlla che la parte di un credito già usata con il modello F24 non superi il credito. Se nello stesso elenco c'è anche la risposta
     * sul credito vale quella, altrimenti il credito scritto nella domanda.
     *
     * @return il motivo per cui le risposte non vanno d'accordo, {@code null} se vanno bene
     */
    public static String ControllaInsieme(List<Risposta> risposte) {
        for (Risposta r : risposte) {
            Tipo t = r.domanda().tipo();
            if (r.rimborso() == null || (t != Tipo.COMPENSATO_RT112 && t != Tipo.COMPENSATO_RT111 && t != Tipo.COMPENSATO_RW8)) continue;
            BigDecimal credito = r.domanda().credito();
            for (Risposta x : risposte) {
                if (CompensatoDi(x.domanda().tipo()) != t) continue;
                credito = x.rimborso() == null ? null : x.domanda().tipo().Rimborso() ? Rt45Da(x.domanda().credito(), x.rimborso()) : x.rimborso();
            }
            if (credito != null && r.rimborso().compareTo(credito) > 0) {
                return "La parte già usata con il modello F24 (" + SpiegazioniRighi.Nome(t.rigo, r.domanda().anno()) + ") supera il credito dell'anno prima, che è di "
                        + Due(credito) + " euro.";
            }
        }
        return null;
    }

    /** @return la domanda sulla parte già compensata del credito che questa domanda scrive, {@code null} se non ne scrive uno */
    private static Tipo CompensatoDi(Tipo t) {
        return switch (t) {
            case RIMBORSO, CREDITO_RT45 -> Tipo.COMPENSATO_RT112;
            case RIMBORSO_BOLLO, CREDITO_RW8 -> Tipo.COMPENSATO_RW8;
            case CREDITO_RT111 -> Tipo.COMPENSATO_RT111;
            default -> null;
        };
    }

    /**
     * Scrive le risposte corrette dall'utente, partendo da quelle che aveva già dato: a differenza di {@link #Applica} una risposta vuota
     * toglie quella di prima, e la domanda si rifà. Una risposta su una minusvalenza rimasta com'era non si riscrive. Un credito tolto o
     * portato a zero toglie anche la parte già usata con il modello F24, che senza credito non ha più senso.
     *
     * @return {@code false} se qualcosa non si è potuto scrivere (il resto è stato scritto)
     */
    public static boolean Correggi(List<Risposta> risposte) {
        boolean ok = true;
        List<Risposta> date = new ArrayList<>();
        for (Risposta r : risposte) {
            Domanda d = r.domanda();
            if (d.minus() != null) {
                Principale_Riporti.Minusvalenza m = d.minus();
                if (java.util.Objects.equals(r.indicata(), RispostaNota(m))) continue;
                boolean si = Boolean.TRUE.equals(r.indicata());
                //«No» è una risposta dell'utente, le altre due riportano la minusvalenza com'è nella dichiarazione: indicata o da confermare
                String provenienza = r.indicata() != null && !si ? Principale_Riporti.PROVENIENZA_RISPOSTA : Principale_Riporti.PROVENIENZA_DICHIARAZIONE;
                if (RiportiFiscali.ScriviMinusvalenza(new Principale_Riporti.Minusvalenza(m.id(), m.gruppo(), m.origine(), m.realizzata(),
                        m.riportabile(), si, provenienza, m.nota())) < 0) ok = false;
            } else if (r.rimborso() != null) {
                date.add(r);
            } else if (d.tipo().Rimborso()) {
                boolean bollo = d.tipo() == Tipo.RIMBORSO_BOLLO;
                if (!VersamentiF24.ScriviDichiarato(bollo ? VersamentiF24.CHIAVE_RX27_COL4 : VersamentiF24.CHIAVE_RX21_COL4, d.anno() - 1, null)) ok = false;
                if (!VersamentiF24.ScriviDichiarato(bollo ? VersamentiF24.CHIAVE_RW8_COL2 : VersamentiF24.CHIAVE_RT45, d.anno(), null)) ok = false;
            } else if (!VersamentiF24.ScriviDichiarato(d.tipo().chiave, d.anno(), null)) {
                ok = false;
            }
        }
        if (!Applica(date)) ok = false;
        for (Risposta r : risposte) {
            Tipo compensato = CompensatoDi(r.domanda().tipo());
            if (compensato == null) continue;
            BigDecimal credito = r.rimborso() == null ? BigDecimal.ZERO
                    : r.domanda().tipo().Rimborso() ? Rt45Da(r.domanda().credito(), r.rimborso()) : r.rimborso();
            if (credito.signum() == 0 && !VersamentiF24.ScriviDichiarato(compensato.chiave, r.domanda().anno(), null)) ok = false;
        }
        return ok;
    }

    /**
     * L'uso delle minusvalenze che la scheda propone per l'anno della bozza, quando per quell'anno non ne è registrato nessuno: serve a
     * non lasciare i residui sbagliati negli anni dopo. Si calcola dopo le risposte, perché una minusvalenza appena indicata cambia l'uso.
     *
     * @return gli utilizzi proposti (id zero), vuoto se non c'è niente da usare o l'uso dell'anno è già registrato
     */
    public static List<Principale_Riporti.Utilizzo> UsoProposto(int anno, Dichiarazioni.Dichiarazione bozza, List<Dichiarazioni.Dichiarazione> archivio,
            List<Principale_Riporti.Minusvalenza> minus, List<Principale_Riporti.Utilizzo> utilizzi) {
        if (utilizzi.stream().anyMatch(u -> u.anno() == anno)) return List.of();
        return UsoRicalcolato(anno, bozza, minus, utilizzi);
    }

    /**
     * L'uso delle minusvalenze dell'anno della bozza calcolato da capo, senza guardare quello già registrato per lo stesso anno: serve a
     * capire se, dopo una risposta corretta, quello registrato vale ancora.
     *
     * @return gli utilizzi (id zero), vuoto se non c'è niente da usare
     */
    public static List<Principale_Riporti.Utilizzo> UsoRicalcolato(int anno, Dichiarazioni.Dichiarazione bozza,
            List<Principale_Riporti.Minusvalenza> minus, List<Principale_Riporti.Utilizzo> utilizzi) {
        if (AnnoDi(bozza) != anno) return List.of();
        BigDecimal cripto = Principale_Versamenti.Numero(bozza.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS));
        BigDecimal derivati = Principale_Versamenti.Numero(bozza.Totali.get(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO));
        BigDecimal nettoCripto = Principale_Riporti.GruppoDelRisultatoCripto(anno) == Principale_Riporti.Gruppo.CRIPTO ? cripto : null;
        Principale_Riporti.Proposta c = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.CRIPTO, anno, nettoCripto, minus, utilizzi);
        Principale_Riporti.Proposta f = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.FINANZIARIO, anno,
                Principale_Riporti.NettoFinanziario(anno, cripto, derivati, null), minus, utilizzi);
        return Principale_Riporti.UtilizziDa(anno, c, f);
    }

    /** @return la somma degli importi degli utilizzi */
    public static BigDecimal Totale(List<Principale_Riporti.Utilizzo> usi) {
        BigDecimal s = BigDecimal.ZERO;
        for (Principale_Riporti.Utilizzo u : usi) s = s.add(u.importo());
        return s;
    }

    /**
     * Le domande sui riporti prima di archiviare un T/RT: se non c'è niente da chiedere non mostra niente.
     *
     * @return le risposte da scrivere dopo l'archiviazione, {@code null} se non ce ne sono (niente da chiedere o «continua senza salvare»)
     */
    public static List<Risposta> ChiediPrimaDiArchiviare(java.awt.Window owner, Dichiarazioni.Dichiarazione bozza) {
        Esito e = Esamina(bozza);
        if (e.Vuoto()) return null;
        return GUI_RiportiGuida.Chiedi(owner, "Riporti del " + e.anno(),
                "Prima di archiviare il T/RT " + e.anno() + " mancano dei dati sui riporti delle minusvalenze e dell'eccedenza d'imposta. "
                + "Le risposte si scrivono nella scheda Riporti solo se l'archiviazione riesce, e non cambiano i valori della dichiarazione.",
                e.domande(), "Salva e archivia");
    }

    /**
     * Scrive le risposte dopo l'archiviazione e, se le minusvalenze dell'anno hanno un uso da registrare, lo chiede.
     *
     * @param risposte quelle di {@link #ChiediPrimaDiArchiviare}, {@code null} se non ce ne sono
     */
    public static void ScriviDopoArchiviazione(java.awt.Window owner, Dichiarazioni.Dichiarazione bozza, List<Risposta> risposte) {
        int anno = AnnoDi(bozza);
        if (anno < 0) return;
        if (risposte != null && !Applica(risposte)) {
            Messaggi.WarningMessage("Riporti", "Una risposta sui riporti non si è potuta scrivere.",
                    "Il resto è stato scritto. Le altre si possono correggere nella scheda Riporti.", owner);
        }
        List<Principale_Riporti.Utilizzo> uso = UsoProposto(anno, bozza, Dichiarazioni.Elenco(), RiportiFiscali.LeggiMinusvalenze(), RiportiFiscali.LeggiUtilizzi());
        if (uso.isEmpty() || Totale(uso).signum() <= 0) return;
        AppDialog.DialogResult r = AppDialog.builder(owner).windowTitle("Uso delle minusvalenze").bodyTitle("Uso delle minusvalenze nel " + anno)
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Nel " + anno + " la scheda Riporti propone di usare " + Due(Totale(uso)) + " euro di minusvalenze di anni prima."
                        + "<br>Registrandolo, quella parte si toglie da quello che resta da usare negli anni dopo."
                        + "<br>Non registrandolo, i residui degli anni dopo restano come sono adesso.")
                .action(AppDialog.DialogAction.builder("no", "Non registrare").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", "Registra l'uso").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("si")) return;
        if (!RiportiFiscali.SostituisciUtilizzi(anno, uso)) {
            Messaggi.WarningMessage("Riporti", "L'uso non si è potuto registrare.", "Quello di prima è rimasto. Si può registrare dalla scheda Riporti.", owner);
        }
    }

    /** L'importo per i testi, in formato italiano come lo mostrano le schede. */
    static String Due(BigDecimal b) {
        return Principale_MieDichiarazioni.Due(b);
    }
}
