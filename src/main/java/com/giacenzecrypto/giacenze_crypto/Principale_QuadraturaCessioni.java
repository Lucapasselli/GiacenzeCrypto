package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/**
 * Quadratura per cessione (18/12/2026): per ogni vendita con una cripto in uscita e la plusvalenza calcolata ("S") controlla che i numeri
 * che il motore ha scritto sulla riga stiano in piedi con i lotti che ha davvero tolto dalla pila LIFO. Tre controlli, uno per colonna:
 * <ul>
 *   <li><b>quantità</b>: la quantità venduta è uguale alla somma delle quantità dei lotti usciti;</li>
 *   <li><b>costo</b>: il costo registrato in {@code v[16]} è uguale alla somma dei costi dei lotti usciti;</li>
 *   <li><b>guadagno</b>: corrispettivo meno costo registrato è uguale alla plusvalenza registrata in {@code v[19]}. Se l'utente deduce le commissioni
 *       ({@link DeduzioneCommissioni}) si tolgono anche quelle.</li>
 * </ul>
 * <b>Informativo, non ricalcola niente.</b> I lotti sono quelli che il motore registra a ogni passata ({@code LifoXID.StackUscito}, popolato
 * anche senza i dettagli LIFO completi), quindi il controllo non è una terza copia delle regole di carico e scarico e non cambia nessun
 * valore dei quadri. Non può accorgersi di un lotto sbagliato per ordine (i lotti li legge dal motore stesso): controlla che l'aritmetica
 * tra la riga e i suoi lotti sia coerente. Idea dal «confrontaLotti» di Tax Rebirth (MIT, {@code THIRD-PARTY-LICENSES.md}), riscritta sulle
 * strutture di questo programma.
 * <p>
 * Una cessione con un lotto mancante (vendita senza carico sufficiente) o senza dati dei lotti è «non verificabile»: la quantità non può
 * quadrare per costruzione, ed è già segnalata a parte come «parte del LiFo mancante».
 */
final class Principale_QuadraturaCessioni {

    private Principale_QuadraturaCessioni() {
    }

    /** Scarto massimo fra due quantità, in unità del token (le quantità si scrivono con otto decimali). */
    static final BigDecimal TOLLERANZA_QTA = new BigDecimal("0.00000001");
    /** Scarto massimo fra due importi in euro: ognuno è arrotondato al centesimo, la somma dei tre può scostarsi di un centesimo. */
    static final BigDecimal TOLLERANZA_EURO = new BigDecimal("0.015");

    /** L'esito del controllo di una cessione. */
    enum Stato {
        QUADRA("Quadra"),
        NON_QUADRA("Non quadra"),
        NON_VERIFICABILE("Non verificabile");

        final String testo;

        Stato(String testo) {
            this.testo = testo;
        }
    }

    /** Le colonne del foglio «Lotti per cessione» dell'Excel RT, nell'ordine di {@link Riga#RigaExcel()}. */
    static final String[] COLONNE = {
        "Data e Ora", "Tipologia", "Sottotipo", "Wallet", "Moneta Uscita", "Qta venduta", "Qta dei lotti", "Lotti usciti",
        "Corrispettivo", "Costo registrato", "Costo dei lotti", "Plusvalenza", "Esito", "Dettaglio", "ID"
    };

    /** Il controllo di una cessione. */
    static final class Riga {
        String id = "", data = "", tipologia = "", sottotipo = "", wallet = "", moneta = "";
        BigDecimal qtaVenduta, qtaLotti, corrispettivo, costoRegistrato, costoLotti, plusvalenza, commissioni = BigDecimal.ZERO;
        int lotti;
        /** I lotti usciti dalla pila per questa cessione, come li ha scritti il motore ({@code moneta, quantità, costo, id del lotto}). */
        List<String[]> lottiUsciti = List.of();
        Stato stato = Stato.NON_VERIFICABILE;
        boolean qtaKo, costoKo, guadagnoKo;
        String dettaglio = "";

        /** @return la riga del foglio Excel, nell'ordine di {@link #COLONNE} */
        Object[] RigaExcel() {
            return new Object[]{data, tipologia, sottotipo, wallet, moneta, Dec(qtaVenduta), Dec(qtaLotti), lotti, Dec(corrispettivo),
                Dec(costoRegistrato), Dec(costoLotti), Dec(plusvalenza), stato.testo, dettaglio, id};
        }

        private static Object Dec(BigDecimal b) {
            return b == null ? "" : b;
        }
    }

    /** I controlli di un insieme di cessioni. */
    static final class Esito {
        final List<Riga> righe = new ArrayList<>();
        int quadrano, nonQuadrano, nonVerificabili, qtaKo, costoKo, guadagnoKo;
        BigDecimal plusvalenza = BigDecimal.ZERO;

        void aggiungi(Riga r) {
            righe.add(r);
            switch (r.stato) {
                case QUADRA -> quadrano++;
                case NON_QUADRA -> nonQuadrano++;
                default -> nonVerificabili++;
            }
            if (r.qtaKo) qtaKo++;
            if (r.costoKo) costoKo++;
            if (r.guadagnoKo) guadagnoKo++;
            if (r.plusvalenza != null) plusvalenza = plusvalenza.add(r.plusvalenza);
        }

        /** @return il numero di cessioni controllate, di qualunque esito */
        int totale() {
            return righe.size();
        }

        /** @return vero se non c'è nessuna cessione da controllare */
        boolean vuoto() {
            return righe.isEmpty();
        }

        /** @return le righe di testo sotto il titolo del foglio: una frase per riga, i controlli con i loro conteggi, nessun consiglio */
        List<String> TestoControlli() {
            List<String> t = new ArrayList<>();
            t.add("Cessioni controllate: " + totale() + ". Quadrano: " + quadrano + ". Non quadrano: " + nonQuadrano
                    + ". Non verificabili: " + nonVerificabili + ".");
            t.add("Quantità: la quantità venduta è uguale alla somma delle quantità dei lotti usciti dalla pila. Non coincide in "
                    + qtaKo + " cessioni.");
            t.add("Costo: il costo registrato è uguale alla somma dei costi dei lotti usciti. Non coincide in " + costoKo + " cessioni.");
            t.add("Guadagno: corrispettivo meno costo registrato è uguale alla plusvalenza registrata, con uno scarto massimo di 0,015 euro."
                    + " Non coincide in " + guadagnoKo + " cessioni.");
            t.add("Non verificabile vuol dire che la vendita ha una parte senza lotto in pila (vendita senza carico sufficiente) o che i lotti non sono "
                    + "stati registrati: la quantità non può quadrare e la cessione non è contata né fra quelle che quadrano né fra quelle che non quadrano.");
            t.add("Il controllo è informativo: legge i lotti che il motore ha già registrato, non li ricalcola e non cambia nessun valore dei quadri.");
            return t;
        }
    }

    /**
     * @return vero se il movimento è una cessione da controllare: plusvalenza calcolata ("S") e una cripto (non FIAT) in uscita
     */
    static boolean Cessione(String[] v) {
        return v != null && v.length > 33 && "S".equals(v[33]) && v[8] != null && !v[8].isBlank() && !"FIAT".equalsIgnoreCase(v[9]);
    }

    /**
     * Controlla una cessione.
     *
     * @param v il movimento
     * @param usciti i lotti usciti dalla pila per questo movimento ({@code Calcoli_PlusvalenzeNew.LifoXID#Get_CryptoStackUscito()}),
     *        {@code null} se il motore non ne ha registrati
     */
    static Riga Controlla(String[] v, ArrayDeque<String[]> usciti) {
        Riga r = new Riga();
        r.id = v[0];
        r.data = v[1];
        r.tipologia = v[5];
        r.sottotipo = v[18] == null ? "" : v[18];
        r.wallet = v[3];
        r.moneta = v[8];
        r.corrispettivo = Numero(Prestiti.CorrispettivoFiscale(v));
        r.costoRegistrato = v[16] == null || v[16].isBlank() ? BigDecimal.ZERO : Numero(v[16]);
        r.plusvalenza = Numero(v[19]);
        r.commissioni = DeduzioneCommissioni.Dedotte(v);
        //Le quote di una posizione di liquidita' al posto della quantita' dell'NFT, come le toglie il motore (PosizioniLiquidita.QtaPila)
        r.qtaVenduta = Numero(PosizioniLiquidita.QtaPila(v, v[8], true, v[10]));
        if (r.qtaVenduta != null) r.qtaVenduta = r.qtaVenduta.abs();

        //Una quantità zero non toglie nessun lotto: zero lotti sono la risposta giusta, non un dato mancante (prelievi di quantità zero con "S")
        boolean quantitaZero = r.qtaVenduta != null && r.qtaVenduta.signum() == 0;
        if (usciti == null || (usciti.isEmpty() && !quantitaZero)) {
            r.dettaglio = "Il motore non ha registrato lotti usciti per questa cessione.";
            return r;
        }
        r.lottiUsciti = new ArrayList<>(usciti);
        BigDecimal qtaLotti = BigDecimal.ZERO, costoLotti = BigDecimal.ZERO;
        boolean mancante = false, illeggibile = false;
        for (String[] l : usciti) {
            BigDecimal q = l.length > 1 ? Numero(l[1]) : null, c = l.length > 2 ? Numero(l[2]) : null;
            if (q == null || c == null) illeggibile = true;
            if (q != null) qtaLotti = qtaLotti.add(q.abs());
            if (c != null) costoLotti = costoLotti.add(c);
            if (l.length < 4 || l[3] == null || l[3].isBlank()) mancante = true;
        }
        r.lotti = usciti.size();
        r.qtaLotti = qtaLotti;
        r.costoLotti = costoLotti;
        if (mancante) {
            r.dettaglio = "Una parte della vendita non ha un lotto in pila.";
            return r;
        }
        if (illeggibile || r.qtaVenduta == null || r.corrispettivo == null || r.plusvalenza == null || r.costoRegistrato == null) {
            r.dettaglio = "Un valore della riga o di un lotto non è un numero.";
            return r;
        }
        StringBuilder d = new StringBuilder();
        if (r.qtaVenduta.subtract(qtaLotti).abs().compareTo(TOLLERANZA_QTA) > 0) {
            r.qtaKo = true;
            d.append("La quantità venduta è ").append(r.qtaVenduta.stripTrailingZeros().toPlainString())
                    .append(" e i lotti usciti sono ").append(qtaLotti.stripTrailingZeros().toPlainString()).append(". ");
        }
        if (r.costoRegistrato.subtract(costoLotti).abs().compareTo(TOLLERANZA_EURO) > 0) {
            r.costoKo = true;
            d.append("Il costo registrato è ").append(Euro(r.costoRegistrato)).append(" e i lotti costano ").append(Euro(costoLotti)).append(". ");
        }
        BigDecimal atteso = r.corrispettivo.subtract(r.costoRegistrato).subtract(r.commissioni);
        if (atteso.subtract(r.plusvalenza).abs().compareTo(TOLLERANZA_EURO) > 0) {
            r.guadagnoKo = true;
            d.append(r.commissioni.signum() == 0 ? "Corrispettivo meno costo fa " : "Corrispettivo meno costo e commissioni dedotte fa ").append(Euro(atteso)).append(" e la plusvalenza registrata è ").append(Euro(r.plusvalenza)).append(". ");
        }
        if (r.qtaKo || r.costoKo || r.guadagnoKo) {
            r.stato = Stato.NON_QUADRA;
            r.dettaglio = d.toString().trim();
        } else {
            r.stato = Stato.QUADRA;
            r.dettaglio = "Quantità, costo e guadagno coincidono con i lotti usciti."
                    + (r.commissioni.signum() == 0 ? "" : " La plusvalenza è al netto di " + Euro(r.commissioni) + " di commissioni dedotte.");
        }
        return r;
    }

    /**
     * Controlla tutte le cessioni di un insieme di movimenti, nell'ordine in cui arrivano.
     *
     * @param usciti per ID del movimento, i lotti usciti dalla pila ({@code null} se non ce ne sono)
     */
    static Esito Calcola(Collection<String[]> movimenti, Function<String, ArrayDeque<String[]>> usciti) {
        Esito e = new Esito();
        for (String[] v : movimenti) {
            if (Cessione(v)) e.aggiungi(Controlla(v, usciti.apply(v[0])));
        }
        return e;
    }

    /**
     * Le cessioni di un anno dell'archivio caricato, con i lotti dell'ultima passata del motore.
     * Da chiamare dopo il calcolo delle plusvalenze: con lo stato del motore vuoto le cessioni risultano tutte non verificabili.
     */
    static Esito CalcolaAnno(String anno) {
        List<String[]> dellAnno = new ArrayList<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v != null && v.length > 1 && v[1] != null && v[1].startsWith(anno)) dellAnno.add(v);
        }
        return Calcola(dellAnno, id -> {
            Calcoli_PlusvalenzeNew.LifoXID lifo = Calcoli_PlusvalenzeNew.getIDLiFo(id);
            return lifo == null ? null : lifo.Get_CryptoStackUscito();
        });
    }

    private static BigDecimal Numero(String s) {
        if (s == null || s.isBlank() || !Funzioni.isNumeric(s, false)) return null;
        return new BigDecimal(s.trim());
    }

    private static String Euro(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
