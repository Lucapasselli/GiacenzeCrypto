package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;

import java.awt.Window;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Logica del tab "ISEE" di Dichiarazioni (il Quadro FC2 della DSU): anni, calcolo con il pre-scarico dei prezzi di
 * fine anno, modifica dei dati di un rapporto, prezzo al 31/12 e dati rimasti senza rapporto. Nessun campo Swing:
 * la parte grafica è {@link GUI_ISEE_Pannello} con i testi di {@link Principale_ISEEVista}, il calcolo {@link Calcoli_ISEE},
 * i dati dell'utente {@link RapportiISEE}.
 */
public final class Principale_ISEE {

    private Principale_ISEE() {
    }

    private static final DateTimeFormatter GG_MM_AAAA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Gli anni di riferimento selezionabili: dal primo movimento all'anno scorso, il più recente per primo. */
    public static List<Integer> Anni(int annoCorrente) {
        int primo = annoCorrente - 2;
        if (!MappaCryptoWallet.isEmpty()) {
            try {
                primo = Math.min(primo, Integer.parseInt(MappaCryptoWallet.firstKey().substring(0, 4)));
            } catch (RuntimeException ignorato) {
                // ID non nel formato con la data in testa: resta l'anno proposto
            }
        }
        List<Integer> out = new ArrayList<>();
        for (int a = annoCorrente - 1; a >= primo; a--) {
            out.add(a);
        }
        return out;
    }

    /** L'anno proposto: il secondo precedente, cioè il patrimonio della DSU presentata quest'anno. */
    public static int AnnoProposto(int annoCorrente) {
        return annoCorrente - 2;
    }

    /**
     * Scarica in un lotto i prezzi di fine anno delle monete in giacenza, poi calcola i rapporti con i dati scritti
     * dall'utente. Da chiamare in un thread di background.
     *
     * @return {@code null} se l'utente ha interrotto
     */
    public static Calcoli_ISEE.Risultato Calcola(int anno, Download progress) {
        if (progress != null) {
            progress.SetLabel("Prezzi di fine " + anno + " in corso...");
        }
        Prezzi.PreScaricaPrezziMonete(Calcoli_ISEE.moneteAFineAnno(anno), Calcoli_ISEE.istanteFineAnno(anno),
                progress, "ISEE");
        if (progress != null && progress.FineThread()) {
            return null;
        }
        if (progress != null) {
            progress.SetLabel("Calcolo dei rapporti del " + anno + " in corso...");
        }
        return Calcoli_ISEE.calcola(anno, RapportiISEE.datiUtente());
    }

    // --- monete nel prospetto ----------------------------------------------------

    /** Colonne della tabella delle monete nel prospetto, nell'ordine del model. */
    public static final String[] COLONNE_MONETE = {"Moneta", "Quantità al 31/12", "Valore al 31/12 (EUR)", "Nota"};

    /**
     * Le monete al 31/12 di un rapporto, una riga per moneta, poi la liquidità se sta qui e il totale, così che la
     * scheda torni con il "Valore al 31/12" del rapporto. Un rapporto senza monete (conto corrente, cessato prima
     * del 31/12) ha una sola riga che dice perché.
     */
    public static List<Object[]> Monete(Calcoli_ISEE.Rapporto r) {
        List<Object[]> out = new ArrayList<>();
        if (r == null) {
            return out;
        }
        if (r.contoCorrente()) {
            out.add(new Object[] {"", "", "", "Rapporto 01: il valore è il saldo del conto in valuta, non ci sono monete"});
            return out;
        }
        if (r.diCarta()) {
            out.add(new Object[] {"Saldo della carta", "", euro2(r.valore),
                r.valoreManuale != null ? "scritto a mano" : "dalle righe della carta"});
            return out;
        }
        if (!r.copreFineAnno) {
            out.add(new Object[] {"", "", "", "Rapporto cessato prima del 31/12: le monete stanno sul rapporto successivo"});
            return out;
        }
        for (Calcoli_ISEE.Posizione p : r.posizioni) {
            String nota = p.negativa() ? "giacenza negativa, conta zero"
                    : p.valoreFine == null ? "prezzo mancante: il valore del rapporto è incompleto" : "";
            out.add(new Object[] {p.moneta, p.qtaFine.stripTrailingZeros().toPlainString(),
                p.valoreFine == null ? "n.d." : euro2(p.valoreFine), nota});
        }
        //Il 99 senza conto corrente porta sempre la liquidità del gruppo, anche quando il gruppo non ne ha
        if (r.conLiquidita && r.liquidita.signum() != 0) {
            out.add(new Object[] {"Liquidità in valuta", "", euro2(r.liquidita), "saldo in valuta del gruppo, in euro"});
        }
        out.add(new Object[] {"Totale", "", euro2(r.valore), r.valoreIncompleto ? "incompleto" : ""});
        return out;
    }

    // --- prezzo al 31/12 ---------------------------------------------------------

    /**
     * Chiede e scrive il prezzo al 31/12 delle monete di un rapporto che non ce l'hanno: una domanda sola se la moneta è una, altrimenti la
     * finestra con l'elenco. È un prezzo personalizzato, quindi vale anche per il quadro W/RW e per Giacenze a data.
     *
     * @return {@code true} se è stato scritto almeno un prezzo (il chiamante ricalcola)
     */
    public static boolean ScriviPrezzoFineAnno(Calcoli_ISEE.Risultato ris, Calcoli_ISEE.Rapporto r, Window owner) {
        List<Calcoli_ISEE.PrezzoMancante> mancanti = Principale_ISEE_Media.SenzaPrezzoAFineAnno(ris, r);
        if (mancanti.isEmpty()) {
            Messaggi.WarningMessage("Prezzo al 31/12", "Da qui non si riesce a riconoscere la moneta senza prezzo. "
                    + "Il prezzo si può scrivere da Giacenze a data, con Modifica Valore.", owner);
            return false;
        }
        if (mancanti.size() > 1) {
            GUI_PrezziMancantiISEE d = GUI_PrezziMancantiISEE.AFineAnno(owner, mancanti, ris.anno);
            d.setVisible(true);
            return d.modificato;
        }
        BigDecimal prezzo = GUI_PrezziMancantiISEE.ChiediPrezzo(owner, "Prezzo di " + mancanti.get(0).moneta.Moneta + " al 31/12/" + ris.anno
                + ", in euro per una unità.\nLo usano anche il quadro W/RW e Giacenze a data.");
        if (prezzo == null) {
            return false;
        }
        if (Principale_ISEE_Media.ScriviPrezzi(mancanti, prezzo, null)) {
            return true;
        }
        Messaggi.WarningMessage("Prezzo non salvato", "La scrittura nel database non è riuscita: i dettagli sono nel log.", owner);
        return false;
    }

    // --- dati scritti dall'utente ------------------------------------------------

    /**
     * Apre la modifica dei dati di un rapporto e li salva. I campi partono dai dati <b>salvati</b>, non da quelli
     * calcolati: confermare senza toccare nulla non deve trasformare l'operatore del periodo FIAT o il primo
     * movimento in una scelta dell'utente, che poi non seguirebbe più le correzioni del periodo.
     *
     * @return {@code true} se i dati sono cambiati (il chiamante ricalcola)
     */
    public static boolean ModificaDati(Calcoli_ISEE.Rapporto r, int anno, Window owner) {
        if (r == null) {
            return false;
        }
        Calcoli_ISEE.DatiUtente salvati = RapportiISEE.Leggi().get(r.chiave);
        String titolo = Calcoli_ISEE.nome(r) + ", rapporto "
                + (r.contoCorrente() ? "01 conto corrente" : "99 altri strumenti");
        GUI_ModificaRapportoISEE dlg = new GUI_ModificaRapportoISEE(owner, titolo, salvati,
                Calcoli_ISEE.nome(r), r.operatorePeriodo);
        if (r.diCarta()) {
            dlg.PerCarta(anno, r.valoreManuale, r.valoreCalcolato);
        }
        dlg.setVisible(true);
        if (!dlg.confermato) {
            return false;
        }
        boolean ok = RapportiISEE.Scrivi(r.chiave, dlg.risultato);
        if (ok && r.diCarta()) {
            ok = RapportiISEE.ScriviValoreAnno(r.chiave, anno, dlg.valoreAnno);
        }
        if (!ok) {
            Messaggi.WarningMessage("Dati non salvati", "La scrittura nel database non è riuscita: i dettagli sono nel log.", owner);
            return false;
        }
        return true;
    }

    /**
     * I dati scritti dall'utente che non corrispondono più a nessun periodo FIAT del loro gruppo (periodo cancellato
     * o rinumerato): il calcolo non li legge più.
     */
    public static Map<String, Calcoli_ISEE.DatiUtente> DatiScollegati() {
        Map<String, Calcoli_ISEE.DatiUtente> tutti = RapportiISEE.Leggi();
        Set<String> orfane = RapportiISEE.Orfane(tutti.keySet(), Principale_GruppiWalletRW::caricaPeriodi);
        Map<String, Calcoli_ISEE.DatiUtente> out = new LinkedHashMap<>();
        for (String k : orfane) {
            out.put(k, tutti.get(k));
        }
        return out;
    }

    /** Descrizione leggibile di una chiave di rapporto: gruppo, tipo e periodo FIAT. */
    public static String DescriviChiave(String chiave) {
        if (chiave.equals(Calcoli_ISEE.chiaveCarta(Calcoli_ISEE.ID_CARTA_CRYPTOCOM))) {
            return Calcoli_ISEE.NOME_CARTA_CRYPTOCOM + ", tipo " + Calcoli_ISEE.TIPO_ALTRI_STRUMENTI;
        }
        String[] p = chiave.split("\\|", -1);
        if (p.length != 3) {
            return chiave;
        }
        String periodo = Calcoli_ISEE.SENZA_PERIODO.equals(p[2]) ? "senza periodo FIAT"
                : p[2].matches("P\\d+") ? "periodo FIAT n. " + p[2].substring(1) : "periodo FIAT predefinito " + p[2];
        return Calcoli_ISEE.aliasDi(p[0]) + ", tipo " + p[1] + ", " + periodo;
    }

    /** I dati scritti, in una riga. */
    public static String DescriviDati(Calcoli_ISEE.DatiUtente d) {
        List<String> parti = new ArrayList<>();
        if (!d.identificativo.isBlank()) {
            parti.add("identificativo " + d.identificativo);
        }
        if (!d.operatore.isBlank()) {
            parti.add("operatore " + d.operatore);
        }
        if (d.apertura != null) {
            parti.add("apertura " + data(d.apertura));
        }
        if (d.chiusura != null) {
            parti.add("chiusura " + data(d.chiusura));
        }
        return parti.isEmpty() ? "nessuno" : String.join(", ", parti);
    }

    /** Cancella i dati scollegati di una chiave, dopo conferma. */
    public static boolean EliminaDatiScollegati(String chiave, Calcoli_ISEE.DatiUtente d, Window owner) {
        AppDialog.DialogResult res = AppDialog.builder(owner)
                .windowTitle("Dati senza rapporto")
                .bodyTitle("Eliminare questi dati?")
                .showTitleInBody(false)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message(DescriviChiave(chiave))
                .details(DescriviDati(d) + "\n\nNessun periodo FIAT del gruppo corrisponde più a questi dati, quindi il "
                        + "calcolo non li usa. Se valgono per un rapporto ancora presente, vanno riscritti su quel rapporto.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina").role(AppDialog.ActionRole.DANGER).build())
                .showDialog();
        return res != null && res.isAction("elimina") && RapportiISEE.Cancella(chiave);
    }

    // --- formati ---------------------------------------------------------------

    static String data(LocalDate d) {
        return d == null ? "" : d.format(GG_MM_AAAA);
    }

    /** Euro arrotondati all'unità come nella DSU, con il separatore delle migliaia. */
    static String euro(BigDecimal v) {
        return NumberFormat.getIntegerInstance(Locale.ITALY).format(Calcoli_ISEE.euro(v));
    }

    static String euro2(BigDecimal v) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.ITALY);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return f.format(v);
    }
}
