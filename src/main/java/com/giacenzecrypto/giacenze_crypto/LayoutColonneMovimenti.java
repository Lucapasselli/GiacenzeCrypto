package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JTable;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Layout personalizzabile delle colonne della tabella dei movimenti
 * ({@code Principale.TransazioniCryptoTabella}): quali colonne sono visibili, in quale ordine e con
 * quale larghezza.
 *
 * <p><b>Agisce solo sul {@link TableColumnModel} (la vista), mai sul {@link javax.swing.table.TableModel}.</b>
 * Il model resta com'è, nell'ordine originale, quindi continuano a funzionare senza modifiche:
 * i filtri per colonna ({@code Tabelle.tableFilters}, indicizzati per model), l'ordinamento, le somme
 * nell'header, l'export Excel e ogni {@code getValueAt(modelRow, N)} dei renderer. Nascondere una
 * colonna = {@code removeColumn}; mostrarla = ricrearla e riordinarla. {@code convertColumnIndexToModel}
 * regge perché ogni {@link TableColumn} conserva il proprio {@code modelIndex}.
 *
 * <p>Le colonne 0-39 sono i campi del movimento ({@code v[0..39]}, via {@code Funzioni.Converti_String_Object}).
 * Le colonne 40 ("Fonte Prezzi") e 41 ("Alias Gruppo Wallet") sono state aggiunte in coda apposta per non
 * spostare nessun indice esistente: la 40 è comunque un campo reale del movimento ({@code v[40]}, già
 * esistente e usato da {@link Prezzi.InfoPrezzo#Ritorna40()} ma mai mostrato in questa tabella prima d'ora),
 * la 41 è **derivata** — non esiste in {@code v[]}, viene calcolata dal ciclo di caricamento risalendo dal
 * gruppo wallet di {@code v[3]} all'alias in {@code GRUPPO_ALIAS} — quindi non può ottenersi semplicemente
 * spuntando un campo esistente, a differenza di tutte le altre. Anche la 42 ("Operazione", prima "Gruppo Collegato") è una
 * colonna di model che non coincide con {@code v[42]}: mostra {@code v[43]}, la chiave di
 * {@code CommissioniCollegate} (commissioni e contratti Dual Investment), perché il model non contiene
 * i campi 40-44 e senza quella colonna né la ricerca né i filtri potrebbero trovarla.
 *
 * <p>La 47 (<i>Da sistemare</i>, {@link Principale_TransazioniVista#DaSistemare}) dice che cosa manca al movimento.
 *
 * La preferenza dell'utente è salvata in {@code personale.mv.db} sotto {@link #OPZIONE} come JSON
 * versionato: un JSON di schema diverso o corrotto viene ignorato e si torna al default.
 *
 * <p><b>Il meccanismo non è più solo della tabella movimenti</b>: ciò che dipende dalla tabella (quali colonne sono
 * interne o fisse, l'ordine di default, il massimo indice, le larghezze base, la chiave in {@code personale.mv.db})
 * sta in un {@link Profilo}. {@link #PROFILO_MOVIMENTI} è quello dei movimenti, {@link #PROFILO_GIACENZE_DETTAGLIO} quello della
 * tabella dettaglio movimenti di "Giacenze a data". Ogni layout ricorda il proprio profilo; le funzioni senza profilo
 * esplicito lavorano sul profilo dei movimenti, come prima.
 */
public final class LayoutColonneMovimenti {

    /** Versione dello schema serializzato. Un JSON con {@code v} diverso viene scartato da {@link #fromJson}. */
    public static final int VERSIONE_SCHEMA = 1;

    /** Chiave in {@code personale.mv.db} (via {@code DatabaseH2.Pers_Opzioni_*}), dalla scheda del 25/12/2026. */
    public static final String OPZIONE = "Movimenti_LayoutColonne_Scheda";

    /**
     * La chiave di prima, con le monete in colonne a parte. Ogni chiusura del programma salva il layout, quindi ce l'ha anche chi non ha
     * mai scelto le colonne: si legge ancora, con {@link #MovimentiSalvato}, e non si scrive più.
     */
    public static final String OPZIONE_PRECEDENTE = "Movimenti_LayoutColonne";

    /** Segno che la colonna "PnL Derivati in Euro" (44), in vista di default, e' gia' stata aggiunta al layout salvato dell'utente. */
    public static final String OPZIONE_MIGRAZIONE_PNL_DERIVATI = "Movimenti_LayoutColonne_PnLDerivati";

    /** Indici di model mai offerti all'utente: id, campi ausiliari letti dai renderer, colonne "null". */
    static final List<Integer> COLONNE_INTERNE = List.of(0,2,22, 32, 33, 35, 36, 37, 38, 39);

    /**
     * Indici di model sempre visibili (scelta di prodotto: set ridotto). Checkbox bloccata nel dialogo. Le monete (8 e 11) no: finché
     * la loro colonna non c'è, la quantità (10 e 13) si disegna con la moneta sotto ({@link Principale_Transazioni_Maschera}).
     */
    static final List<Integer> COLONNE_FISSE = List.of(1, 5, 10, 13);

    /** Ordine di default delle colonne visibili. */
    static final List<Integer> ORDINE_DEFAULT = List.of(1, 3, 5, 10, 13, 15, 17, 19, 44, 47);

    /** L'ordine predefinito fino al 25/12/2026: chi lo ha salvato, con o senza la 44 arrivata dopo, non ha scelto niente. */
    static final List<Integer> ORDINE_PRECEDENTE = List.of(1, 3, 4, 5, 6, 8, 10, 11, 13, 15, 17, 19, 44);

    /**
     * I titoli brevi della tabella dei movimenti, per l'intestazione, i filtri attivi e il dialogo delle colonne. Il nome del model resta
     * quello di prima: lo leggono l'esportazione in Excel e il dettaglio di Giacenze a data.
     */
    static final Map<Integer, String> TITOLI_MOVIMENTI = Map.ofEntries(Map.entry(1, "Data e ora"), Map.entry(3, "Exchange o wallet"), Map.entry(4, "Sotto-wallet"),
            Map.entry(5, "Tipo"), Map.entry(6, "Dettaglio"), Map.entry(7, "Causale originale"), Map.entry(8, "Moneta che esce"), Map.entry(9, "Tipo della moneta che esce"),
            Map.entry(10, "Esce"), Map.entry(11, "Moneta che entra"), Map.entry(12, "Tipo della moneta che entra"), Map.entry(13, "Entra"), Map.entry(14, "Valore nel CSV"),
            Map.entry(15, "Valore"), Map.entry(16, "Costo che esce"), Map.entry(17, "Costo di carico"), Map.entry(18, "Classificazione"), Map.entry(19, "Plusvalenza"),
            Map.entry(20, "Movimenti collegati"), Map.entry(40, "Fonte del prezzo"), Map.entry(41, "Gruppo wallet"), Map.entry(44, "Derivati"),
            Map.entry(45, "Plusvalenza e derivati"), Map.entry(46, "Corrispettivo fiscale"), Map.entry(47, "Da sistemare"), Map.entry(48, "Commissioni"));

    /** Indice di model massimo esistente (0-based): 40 = Fonte Prezzi, 41 = Alias Gruppo Wallet, 42 = Operazione, 43 = Derivato (marcatore v[44]), 44 = PnL Derivati in Euro (v[46]), 45 = PnL Crypto e Derivati (v[19] + v[46], solo vista), 46 = Corrispettivo fiscale ({@link Prestiti#ColonnaCorrispettivo}, solo vista). */
    static final int COLONNA_MASSIMA = 48;

    /** Che cosa manca al movimento ({@link Principale_TransazioniVista#DaSistemare}): derivata, non è {@code v[47]}. */
    static final int COLONNA_DA_SISTEMARE = 47;

    /**
     * Il valore delle commissioni dentro la riga ({@link Principale_CommissioniInRiga}): derivata, piena solo con quella scelta accesa. Va in vista con lei
     * ({@link #ConCommissioni}), quindi il dialogo delle colonne non la offre, e il dettaglio di Giacenze a data non ce l'ha.
     */
    static final int COLONNA_COMMISSIONI = 48;

    /**
     * Ciò che distingue una tabella personalizzabile dall'altra. Gli indici sono sempre quelli del
     * <b>model</b>, che non cambia mai.
     */
    public static final class Profilo {
        /** Chiave in {@code personale.mv.db} dove si salva il layout. */
        public final String opzione;
        /** Indici mai offerti all'utente né mostrati (id, campi letti dai renderer). */
        final List<Integer> interne;
        /** Indici sempre visibili. */
        final List<Integer> fisse;
        /** Ordine di default delle colonne visibili. */
        final List<Integer> ordineDefault;
        /** Indice di model massimo esistente. */
        final int colonnaMassima;
        /** Riporta ogni colonna a una larghezza preferita ragionevole, subito dopo che le colonne sono state ricreate. */
        final Consumer<TableColumnModel> larghezzeBase;
        /** Titoli dei gruppi di colonne nel dialogo: indice di model da cui il gruppo comincia → titolo. Vuota se nessuno. */
        final Map<Integer, String> sezioni;

        Profilo(String opzione, List<Integer> interne, List<Integer> fisse, List<Integer> ordineDefault,
                int colonnaMassima, Consumer<TableColumnModel> larghezzeBase) {
            this(opzione, interne, fisse, ordineDefault, colonnaMassima, larghezzeBase, Map.of());
        }

        Profilo(String opzione, List<Integer> interne, List<Integer> fisse, List<Integer> ordineDefault,
                int colonnaMassima, Consumer<TableColumnModel> larghezzeBase, Map<Integer, String> sezioni) {
            this.opzione = opzione;
            this.interne = interne;
            this.fisse = fisse;
            this.ordineDefault = ordineDefault;
            this.colonnaMassima = colonnaMassima;
            this.larghezzeBase = larghezzeBase;
            this.sezioni = sezioni;
        }
    }

    /** La tabella dei movimenti della pagina principale. */
    public static final Profilo PROFILO_MOVIMENTI = new Profilo(OPZIONE, COLONNE_INTERNE, COLONNE_FISSE,
            ORDINE_DEFAULT, COLONNA_MASSIMA, LayoutColonneMovimenti::larghezzeMovimenti);

    /** Chiave in {@code personale.mv.db} del layout della tabella dettaglio movimenti di "Giacenze a data". */
    public static final String OPZIONE_GIACENZE_DETTAGLIO = "GiacenzeaData_Dettaglio_LayoutColonne";

    /**
     * La tabella dettaglio movimenti di "Giacenze a data". Il model ha 19 colonne: 8-12 (ID, saldi negativi
     * precedenti e tre colonne "null") sono interne e non vengono mai mostrate; Data, Quantità e Qta Residua sono
     * fisse. La 18 (Qta Blockchain) non è del layout: la mette in vista e la toglie {@code Principale}, solo quando il
     * wallet si può confrontare con la blockchain, quindi non si offre e non si salva. Il costo di carico del movimento (13) sta <b>prima</b> della Qta Residua (7) pur essendo in coda al
     * model: gli indici fissi di {@code Tabelle.ColoraRigheTabella1GiacenzeaData} e quelli letti da selezione e popup
     * non si spostano, si riordina solo la vista.
     *
     * <p>Dalla 19 in poi il model ripete le 43 colonne della tabella dei movimenti, la N di quella alla
     * {@code 19 + N} ({@link Principale_GiacenzeaData#DETTAGLIO_INIZIO_MOVIMENTI}): si offrono le stesse che offre
     * {@link #PROFILO_MOVIMENTI}, le sue interne restano interne anche qui. Nessuna è nel default, quindi un layout
     * salvato prima di averle resta valido così com'è.
     */
    public static final Profilo PROFILO_GIACENZE_DETTAGLIO = new Profilo(OPZIONE_GIACENZE_DETTAGLIO,
            interneDettaglio(), List.of(0, 5, 7),
            List.of(0, 1, 2, 3, 4, 5, 6, 13, 7, 14, 15, 16, 17),
            Principale_GiacenzeaData.DETTAGLIO_INIZIO_MOVIMENTI + COLONNA_DA_SISTEMARE,
            cm -> {
                preferita(cm, 0, 130);   // Data
                preferita(cm, 1, 110);   // Wallet
                preferita(cm, 2, 60);    // Moneta
                preferita(cm, 3, 110);   // Address Moneta
                preferita(cm, 4, 150);   // Tipo Movimento
                preferita(cm, 5, 110);   // Quantita'
                preferita(cm, 6, 100);   // Valore in Euro
                preferita(cm, 7, 110);   // Qta Residua
                preferita(cm, 13, 100);  // Costo Carico Movimento
                preferita(cm, 14, 90);   // Prezzo Unitario
                preferita(cm, 15, 100);  // Valore Qta Residua
                preferita(cm, 16, 110);  // Costo Carico Qta Residua
                preferita(cm, 17, 110);  // Plus/Minus Latente Qta Residua
                impostaLarghezzeBase(cm, Principale_GiacenzeaData.DETTAGLIO_INIZIO_MOVIMENTI);
            },
            Map.of(0, "Colonne del dettaglio",
                    Principale_GiacenzeaData.DETTAGLIO_INIZIO_MOVIMENTI, "Colonne della tabella dei movimenti"));

    /** Le interne del dettaglio: le sue (8-12 e la 18) e quelle della tabella dei movimenti, spostate in coda. */
    private static List<Integer> interneDettaglio() {
        List<Integer> l = new ArrayList<>(List.of(8, 9, 10, 11, 12, 18));
        for (int m : COLONNE_INTERNE) l.add(Principale_GiacenzeaData.DETTAGLIO_INIZIO_MOVIMENTI + m);
        return List.copyOf(l);
    }

    /** Chiave in {@code personale.mv.db} del layout della tabella dei depositi/prelievi da classificare, dalla scheda del 22/12/2026. */
    public static final String OPZIONE_DEPOSITI_PRELIEVI = "DepositiPrelievi_LayoutColonne_Scheda";

    /**
     * La chiave di prima, quando l'elenco era a tutta larghezza con undici colonne. Ogni chiusura del programma salva il layout, quindi
     * ce l'ha anche chi non ha mai scelto le colonne: si legge ancora, con {@link #DepositiPrelieviSalvato}, e non si scrive più.
     */
    static final String OPZIONE_DEPOSITI_PRELIEVI_PRECEDENTE = "DepositiPrelievi_LayoutColonne";

    /** L'ordine predefinito di quella tabella: chi lo ha salvato non ha scelto niente. */
    private static final List<Integer> DEPOSITI_PRELIEVI_ORDINE_PRECEDENTE = List.of(1, 2, 10, 3, 4, 5, 6, 7, 8, 9, 11);

    /**
     * La tabella della scheda Depositi/Prelievi. Il model ha 12 colonne: la 0 (ID) è interna, letta da selezione e
     * popup; Data, Tipo, Moneta e Quantità sono fisse. Dettaglio DeFi (8), Controparte (9), Gruppo Wallet (10) e Note (11) non
     * sono nel predefinito perché la scheda del movimento scelto le mostra già ({@link Principale_DepositiPrelievi_Maschera}):
     * chi le vuole anche in elenco le aggiunge da <i>Colonne</i>. I minimi fanno stare date, valori e classificazione interi su
     * una finestra larga 1366.
     */
    public static final Profilo PROFILO_DEPOSITI_PRELIEVI = new Profilo(OPZIONE_DEPOSITI_PRELIEVI,
            List.of(0), List.of(1, 3, 4, 5),
            List.of(1, 2, 3, 4, 5, 7, 6), 11,
            cm -> {
                preferita(cm, 1, 150, 134);  // Data e Ora
                preferita(cm, 2, 135, 90);   // Exchange / Wallet
                preferita(cm, 3, 90, 68);    // Tipo
                preferita(cm, 4, 110, 50);   // Moneta
                preferita(cm, 5, 100, 68);   // Quantità
                preferita(cm, 6, 170, 150);  // Classificazione
                preferita(cm, 7, 110, 110);  // Valore
                preferita(cm, 8, 130, 60);   // Dett. Defi/CSV
                preferita(cm, 9, 130, 60);   // Controparte
                preferita(cm, 10, 120, 60);  // Gruppo Wallet
                preferita(cm, 11, 160, 60);  // Note
            });

    /**
     * Il layout salvato della tabella dei depositi/prelievi, {@code null} per il predefinito. Un layout salvato prima della scheda nuova
     * vale solo se l'utente aveva scelto le colonne, e senza le larghezze, che erano quelle di un elenco largo il doppio.
     *
     * @param nuovo il valore di {@link #OPZIONE_DEPOSITI_PRELIEVI}
     * @param precedente il valore di {@link #OPZIONE_DEPOSITI_PRELIEVI_PRECEDENTE}
     */
    static LayoutColonneMovimenti DepositiPrelieviSalvato(String nuovo, String precedente) {
        LayoutColonneMovimenti l = fromJson(nuovo, PROFILO_DEPOSITI_PRELIEVI);
        if (l != null) return l;
        l = fromJson(precedente, PROFILO_DEPOSITI_PRELIEVI);
        if (l == null || l.ordine.equals(DEPOSITI_PRELIEVI_ORDINE_PRECEDENTE)) return null;
        return new LayoutColonneMovimenti(PROFILO_DEPOSITI_PRELIEVI, l.ordine, Map.of());
    }

    /**
     * Il layout salvato della tabella dei movimenti, {@code null} per il predefinito. Un layout salvato prima della scheda nuova vale solo
     * se l'utente aveva scelto le colonne: perde le due monete, che ora stanno sotto la quantità, prende <i>Da sistemare</i> in fondo
     * e non tiene le larghezze, pensate per un'altra tabella.
     *
     * @param nuovo il valore di {@link #OPZIONE}
     * @param precedente il valore di {@link #OPZIONE_PRECEDENTE}
     * @param conDerivati se la 44 era già stata aggiunta al layout precedente ({@link #OPZIONE_MIGRAZIONE_PNL_DERIVATI}): se non c'è l'ha tolta l'utente
     */
    static LayoutColonneMovimenti MovimentiSalvato(String nuovo, String precedente, boolean conDerivati) {
        LayoutColonneMovimenti l = fromJson(nuovo);
        if (l != null) return l;
        l = fromJson(precedente);
        if (l == null) return null;
        List<Integer> scelte = (conDerivati ? l : l.conColonna(44, 19)).ordine();
        if (scelte.equals(ORDINE_PRECEDENTE)) return null;
        scelte.removeAll(List.of(8, 11));
        return new LayoutColonneMovimenti(scelte, Map.of()).conColonna(47, -1);
    }

    private final Profilo profilo;
    private final List<Integer> ordine;
    private final Map<Integer, Integer> larghezze;

    LayoutColonneMovimenti(List<Integer> ordine, Map<Integer, Integer> larghezze) {
        this(PROFILO_MOVIMENTI, ordine, larghezze);
    }

    LayoutColonneMovimenti(Profilo profilo, List<Integer> ordine, Map<Integer, Integer> larghezze) {
        this.profilo = profilo;
        this.ordine = new ArrayList<>(ordine);
        this.larghezze = new LinkedHashMap<>(larghezze);
    }

    /** @return il profilo della tabella a cui appartiene questo layout. */
    public Profilo profilo() {
        return profilo;
    }

    /** @return gli indici di model visibili, nell'ordine di vista. */
    public List<Integer> ordine() {
        return new ArrayList<>(ordine);
    }

    /** @return larghezza in pixel per indice di model (solo per le colonne che ne hanno una salvata). */
    public Map<Integer, Integer> larghezze() {
        return new LinkedHashMap<>(larghezze);
    }

    /** @return gli indici di model proponibili nel dialogo (tutti i non interni, in ordine di model). */
    static List<Integer> colonneOffribili() {
        return colonneOffribili(PROFILO_MOVIMENTI);
    }

    static List<Integer> colonneOffribili(Profilo profilo) {
        List<Integer> l = new ArrayList<>();
        for (int m = 0; m <= profilo.colonnaMassima; m++) {
            if (!profilo.interne.contains(m) && !(profilo == PROFILO_MOVIMENTI && m == COLONNA_COMMISSIONI)) l.add(m);
        }
        return l;
    }

    /**
     * Il layout con la colonna {@code colonna} in più, se non c'è già: va subito dopo {@code dopo} se questa è in vista,
     * altrimenti in coda. Serve a mostrare una colonna nuova a chi ha già un layout salvato.
     */
    LayoutColonneMovimenti conColonna(int colonna, int dopo) {
        if (ordine.contains(colonna)) return this;
        List<Integer> nuovo = new ArrayList<>(ordine);
        int pos = nuovo.indexOf(dopo);
        nuovo.add(pos >= 0 ? pos + 1 : nuovo.size(), colonna);
        return new LayoutColonneMovimenti(profilo, nuovo, larghezze);
    }

    /**
     * Il layout con la colonna delle commissioni, oppure senza: c'è solo mentre la scelta è accesa, e resta dove l'utente l'ha trascinata. La prima volta va
     * accanto al valore, o davanti ai costi e alla plusvalenza se il valore non è in vista.
     */
    LayoutColonneMovimenti ConCommissioni(boolean si) {
        if (si == ordine.contains(COLONNA_COMMISSIONI)) return this;
        List<Integer> nuovo = new ArrayList<>(ordine);
        if (si) {
            int pos = nuovo.indexOf(15) + 1;
            for (int m : new int[] {16, 17, 46, 19, 45, 44, COLONNA_DA_SISTEMARE}) if (pos == 0 && nuovo.contains(m)) pos = nuovo.indexOf(m);
            if (pos == 0) pos = nuovo.size();
            nuovo.add(pos, COLONNA_COMMISSIONI);
        } else nuovo.remove((Integer) COLONNA_COMMISSIONI);
        return new LayoutColonneMovimenti(profilo, nuovo, larghezze);
    }

    /** @return vero se sono le colonne predefinite, con o senza quella delle commissioni */
    boolean Predefinito() {
        return ConCommissioni(false).ordine.equals(profilo.ordineDefault);
    }

    static LayoutColonneMovimenti predefinito() {
        return predefinito(PROFILO_MOVIMENTI);
    }

    static LayoutColonneMovimenti predefinito(Profilo profilo) {
        return new LayoutColonneMovimenti(profilo, profilo.ordineDefault, Map.of());
    }

    String toJson() {
        JSONObject o = new JSONObject();
        o.put("v", VERSIONE_SCHEMA);
        JSONArray col = new JSONArray();
        for (int m : ordine) {
            JSONObject c = new JSONObject();
            c.put("m", m);
            Integer w = larghezze.get(m);
            if (w != null) c.put("w", (int) w);
            col.put(c);
        }
        o.put("col", col);
        return o.toString();
    }

    /** @return il layout descritto dal JSON, oppure {@code null} se assente, di schema diverso o non valido. */
    static LayoutColonneMovimenti fromJson(String s) {
        return fromJson(s, PROFILO_MOVIMENTI);
    }

    /** @return il layout descritto dal JSON per il profilo indicato, oppure {@code null} se assente, di schema diverso o non valido. */
    static LayoutColonneMovimenti fromJson(String s, Profilo profilo) {
        if (s == null || s.isBlank()) return null;
        try {
            JSONObject o = new JSONObject(s);
            if (o.optInt("v", -1) != VERSIONE_SCHEMA) return null;
            JSONArray col = o.optJSONArray("col");
            if (col == null) return null;
            List<Integer> ord = new ArrayList<>();
            Map<Integer, Integer> larg = new LinkedHashMap<>();
            for (int i = 0; i < col.length(); i++) {
                JSONObject c = col.getJSONObject(i);
                int m = c.getInt("m");
                if (m < 0 || m > profilo.colonnaMassima || profilo.interne.contains(m) || ord.contains(m)) continue;
                ord.add(m);
                if (c.has("w")) {
                    int w = c.getInt("w");
                    if (w > 0 && w < 4000) larg.put(m, w);
                }
            }
            if (ord.isEmpty()) return null;
            return new LayoutColonneMovimenti(profilo, ord, larg);
        } catch (Exception e) {
            System.out.println("LayoutColonneMovimenti.fromJson : " + e.getMessage());
            return null;
        }
    }

    /** Legge dalla tabella il layout attualmente in vista (ordine e larghezze correnti). */
    static LayoutColonneMovimenti daTabella(JTable tabella) {
        return daTabella(tabella, PROFILO_MOVIMENTI);
    }

    /** Legge dalla tabella il layout attualmente in vista (ordine e larghezze correnti), per il profilo indicato. */
    static LayoutColonneMovimenti daTabella(JTable tabella, Profilo profilo) {
        List<Integer> ord = new ArrayList<>();
        Map<Integer, Integer> larg = new LinkedHashMap<>();
        TableColumnModel cm = tabella.getColumnModel();
        for (int v = 0; v < cm.getColumnCount(); v++) {
            TableColumn c = cm.getColumn(v);
            int m = c.getModelIndex();
            if (profilo.interne.contains(m) || ord.contains(m)) continue;
            ord.add(m);
            larg.put(m, c.getWidth() > 0 ? c.getWidth() : c.getPreferredWidth());
        }
        if (ord.isEmpty()) return predefinito(profilo);
        return new LayoutColonneMovimenti(profilo, ord, larg);
    }

    /**
     * Applica il layout alla tabella. {@code layout == null} ripristina il default.
     *
     * <p>Ricostruisce da zero il {@link TableColumnModel} ({@code createDefaultColumnsFromModel}),
     * riapplica le larghezze di base, poi rimuove le colonne non visibili, riordina e imposta le
     * larghezze salvate. Le colonne fisse ({@link #COLONNE_FISSE}) sono forzate visibili anche se il
     * layout salvato le omettesse.
     */
    static void applica(JTable tabella, LayoutColonneMovimenti layout) {
        applica(tabella, layout, PROFILO_MOVIMENTI);
    }

    /** Come {@link #applica(JTable, LayoutColonneMovimenti)} per un profilo qualunque; {@code layout == null} ripristina il default di quel profilo. */
    static void applica(JTable tabella, LayoutColonneMovimenti layout, Profilo profilo) {
        if (layout == null) layout = predefinito(profilo);

        tabella.setAutoCreateColumnsFromModel(false);
        tabella.createDefaultColumnsFromModel();          // viewIndex == modelIndex
        impostaLarghezzeBase(tabella, profilo);
        tabella.getTableHeader().setReorderingAllowed(true);

        TableColumnModel cm = tabella.getColumnModel();

        // 1. quali colonne restano visibili, in quale ordine
        List<Integer> visibili = new ArrayList<>();
        for (int m : layout.ordine) {
            if (m >= 0 && m <= profilo.colonnaMassima && !profilo.interne.contains(m) && !visibili.contains(m)) visibili.add(m);
        }
        for (int f : profilo.fisse) {
            if (!visibili.contains(f)) visibili.add(f);
        }

        // 2. rimuovo dalla vista tutto ciò che non è visibile
        for (TableColumn c : Collections.list(cm.getColumns())) {
            if (!visibili.contains(c.getModelIndex())) cm.removeColumn(c);
        }

        // 3. riordino secondo 'visibili'
        for (int pos = 0; pos < visibili.size(); pos++) {
            int cur = indiceVista(cm, visibili.get(pos));
            if (cur >= 0 && cur != pos) cm.moveColumn(cur, pos);
        }

        // 4. larghezze salvate
        for (Map.Entry<Integer, Integer> e : layout.larghezze.entrySet()) {
            int cur = indiceVista(cm, e.getKey());
            if (cur >= 0) {
                TableColumn c = cm.getColumn(cur);
                c.setPreferredWidth(e.getValue());
                c.setWidth(e.getValue());
            }
        }
    }

    private static int indiceVista(TableColumnModel cm, int modelIndex) {
        for (int v = 0; v < cm.getColumnCount(); v++) {
            if (cm.getColumn(v).getModelIndex() == modelIndex) return v;
        }
        return -1;
    }

    /**
     * Riporta ogni colonna a una larghezza <i>preferita</i> ragionevole, senza mai bloccarne il
     * ridimensionamento: min basso e max alto per tutte, così l'utente può trascinare le
     * intestazioni liberamente. I valori "preferiti" ricalcano quelli storici di
     * {@code initComponents()}, che ora sono solo un punto di partenza. Qui gli indici di vista
     * coincidono con quelli di model, perché le colonne sono appena state ricreate da
     * {@code createDefaultColumnsFromModel()}.
     */
    private static void impostaLarghezzeBase(JTable tabella, Profilo profilo) {
        TableColumnModel cm = tabella.getColumnModel();
        for (int v = 0; v < cm.getColumnCount(); v++) {
            TableColumn c = cm.getColumn(v);
            c.setMinWidth(30);
            c.setMaxWidth(2000);
            c.setPreferredWidth(110);
        }
        profilo.larghezzeBase.accept(cm);
    }

    /** Le larghezze della tabella dei movimenti. Con i minimi le colonne predefinite stanno accanto alla scheda anche su una finestra larga 1366. */
    private static void larghezzeMovimenti(TableColumnModel cm) {
        impostaLarghezzeBase(cm, 0);
        preferita(cm, 1, 138, 134);   // Data e ora
        preferita(cm, 3, 130, 84);    // Exchange o wallet
        preferita(cm, 5, 180, 100);   // Tipo
        preferita(cm, 6, 130, 60);    // Dettaglio
        preferita(cm, 7, 130, 60);    // Causale originale
        preferita(cm, 10, 128, 120);  // Esce: ci sta -0,00000257 BNB
        preferita(cm, 13, 132, 120);  // Entra
        preferita(cm, 15, 96, 78);    // Valore
        preferita(cm, 16, 100, 78);   // Costo che esce
        preferita(cm, 17, 108, 104);  // Costo di carico
        preferita(cm, 19, 98, 82);    // Plusvalenza
        preferita(cm, 44, 84, 62);    // Derivati
        preferita(cm, 47, 124, 116);  // Da sistemare
        preferita(cm, 48, 112, 104);  // Commissioni: ci sta 0,00522 BNB
    }

    /** Le larghezze preferite della tabella movimenti, con le colonne a partire dall'indice di model {@code inizio}. */
    private static void impostaLarghezzeBase(TableColumnModel cm, int inizio) {
        preferita(cm, inizio + 1, 140);    // Data e Ora (yyyy-MM-dd HH:mm:ss)
        preferita(cm, inizio + 4, 90);     // Dettaglio Wallet
        preferita(cm, inizio + 8, 80);     // Moneta Ven./Trasf.
        preferita(cm, inizio + 11, 80);    // Moneta Acq./Ric.
        preferita(cm, inizio + 12, 70);    // Tipo Moneta Acq./Ric.
        preferita(cm, inizio + 15, 100);   // Valore transazione in EURO
        preferita(cm, inizio + 16, 100);   // Costo di Carico C.A. Uscente
        preferita(cm, inizio + 17, 100);   // Nuovo Costo di Carico in EURO
        preferita(cm, inizio + 18, 100);   // Tipo Trasferimento
        preferita(cm, inizio + 19, 100);   // PnL Crypto in Euro
        preferita(cm, inizio + 40, 100);   // Fonte Prezzi
        preferita(cm, inizio + 41, 120);   // Alias Gruppo Wallet
        preferita(cm, inizio + 42, 150);   // Operazione
        preferita(cm, inizio + 44, 100);   // PnL Derivati in Euro
        preferita(cm, inizio + 45, 110);   // PnL Crypto e Derivati
        preferita(cm, inizio + 46, 100);   // Corrispettivo fiscale
    }

    /** Larghezza preferita e minima: sotto il minimo la colonna taglierebbe un dato che va letto intero. */
    private static void preferita(TableColumnModel cm, int modelIndex, int pref, int min) {
        preferita(cm, modelIndex, pref);
        if (modelIndex >= 0 && modelIndex < cm.getColumnCount() && cm.getColumn(modelIndex).getModelIndex() == modelIndex) {
            cm.getColumn(modelIndex).setMinWidth(min);
        }
    }

    private static void preferita(TableColumnModel cm, int modelIndex, int pref) {
        if (modelIndex < 0 || modelIndex >= cm.getColumnCount()) return;
        TableColumn c = cm.getColumn(modelIndex);
        if (c.getModelIndex() != modelIndex) return;
        c.setPreferredWidth(pref);
    }
}
