package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Le versioni precedenti di un movimento ({@link MovimentiStorico}) raccontate come passaggi: che cosa è cambiato ogni volta, prima e dopo, e che cosa si può rimettere
 * com'era. Niente Swing: la finestra è {@link GUI_StoricoMovimento}.
 *
 * <p>Una versione salvata è la riga com'era <b>prima</b> di una modifica. Il dopo è la versione successiva della catena, o il movimento di adesso per la più recente.
 */
final class Principale_VersioniVista {

    private Principale_VersioniVista() {
    }

    /** Un campo da confrontare. {@code posizioni} sono quelle della riga che lo compongono. */
    enum Campo {
        DATA("Data e ora", false, 0, 1),
        WALLET("Wallet", false, 3),
        SOTTOWALLET("Dettaglio del wallet", false, 4),
        OPERAZIONE("Operazione", false, 5),
        CLASSIFICAZIONE("Classificazione", false, 18),
        COLLEGATI("Movimenti collegati", false, 20),
        CAUSALE("Causale originale", false, 7),
        ESCE("Esce", true, 8, 9, 10, 26),
        ENTRA("Entra", true, 11, 12, 13, 28),
        VALORE("Valore", true, 15, 32),
        FONTE("Fonte del prezzo", true, 40),
        DAL_FILE("Valore nel file", false, 14),
        NOTE("Note", true, 21),
        RETE("Rete", false, 34),
        CONTROPARTE("Indirizzo della controparte", false, 30),
        HASH("Hash della transazione", false, 24),
        DOCUMENTI("Documenti", false, 41),
        COMMISSIONI("Commissioni collegate", false, CommissioniCollegate.CAMPO),
        DERIVATO("Tipo di derivato", false, Derivati.CAMPO),
        CONTRATTO("Gruppo dell'operazione", false, GruppoOperazione.CAMPO);

        final String nome;
        /** Si può rimettere com'era da qui: non cambia l'ID del movimento né i collegamenti con altri. */
        final boolean rimettibile;
        final int[] posizioni;

        Campo(String nome, boolean rimettibile, int... posizioni) {
            this.nome = nome;
            this.rimettibile = rimettibile;
            this.posizioni = posizioni;
        }

        /** Le posizioni che tornano com'erano quando si rimette: di una moneta solo la quantità, il nome può averlo cambiato il programma su tutto l'archivio. */
        private int[] DaRimettere() {
            return this == ESCE ? new int[] {10} : this == ENTRA ? new int[] {13} : posizioni;
        }

        /** Il valore come si legge a video, vuoto se non c'è. */
        String Testo(String[] v) {
            String s = Cella(v, posizioni[0]);
            return switch (this) {
                case DATA -> FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v));
                case OPERAZIONE -> s.isBlank() ? "" : Principale_TransazioniVista.Tipo(s);
                case CLASSIFICAZIONE -> s.isBlank() ? "" : Principale_DepositiPrelievi_Vista.Classificazione(s);
                case COLLEGATI -> s.isBlank() ? "" : s.split(",").length == 1 ? "1 movimento" : s.split(",").length + " movimenti";
                case ESCE, ENTRA -> s.isBlank() ? "" : Principale_TransazioniVista.Gamba(v, this == ESCE, false);
                case VALORE -> {
                    BigDecimal b = Principale_TransazioniVista.NumeroDi(Cella(v, 15));
                    yield b == null ? Cella(v, 15) : b.signum() == 0 && !"SI".equalsIgnoreCase(Cella(v, 32)) ? "Manca" : Principale_TransazioniVista.Euro(b);
                }
                case FONTE -> Fonte(s);
                case DAL_FILE -> s;
                case NOTE -> Principale_TransazioniVista.SenzaHtml(s);
                case DOCUMENTI -> Documenti(s);
                default -> s;
            };
        }

        /** Per ESCE ed ENTRA conta anche quello che nel testo non si vede, il tipo della moneta e il suo indirizzo. */
        boolean Diverso(String[] a, String[] b) {
            if (this == DATA) return !Testo(a).equals(Testo(b));
            for (int i : posizioni) if (!Cella(a, i).equals(Cella(b, i))) return true;
            return false;
        }
    }

    private static String Cella(String[] v, int i) {
        return v != null && i < v.length && v[i] != null ? v[i] : "";
    }

    private static String Fonte(String campo40) {
        if (campo40.isBlank()) return "";
        Prezzi.InfoPrezzo p = new Prezzi.InfoPrezzo(campo40);
        String nome = Principale_PrezzoVista.NomeFonte(p.Fonte);
        if (p.prezzoUnitario == null || p.Moneta == null || p.Moneta.isBlank() || p.Moneta.equalsIgnoreCase("EUR")) return nome;
        String quando = p.timestamp > 0 ? " alle " + FunzioniDate.ConvertiDatadaLongAlSecondo(p.timestamp).substring(11, 16) : "";
        return (nome.isEmpty() ? "" : nome + ", ") + "1 " + p.Moneta + " a " + Principale_PrezzoVista.Euro(p.prezzoUnitario) + quando;
    }

    private static String Documenti(String campo41) {
        if (campo41.isBlank()) return "";
        List<String> l = new ArrayList<>();
        int id = DocumentiFonte.IdDaCampo41(campo41);
        if (id > 0) l.add("n. " + id);
        for (Object s : DocumentiFonte.Supporti(campo41)) l.add("n. " + s);
        return String.join(", ", l);
    }

    /** Un campo prima e dopo. */
    record Diverso(Campo campo, String prima, String dopo) {
    }

    // ------------------------------------------------------------------------------------------------ i passaggi

    /**
     * Una modifica.
     *
     * @param prima le righe di prima: una, o tutte quelle di un'unione, dalla più vecchia
     * @param dopo la riga che la modifica ha lasciato, {@code null} se il movimento non c'è più
     */
    record Passaggio(long quando, String operazione, List<String[]> prima, String[] dopo) {

        boolean Unione() {
            return operazione.equals(Principale_Movimenti_SeparaUnisci.OP_UNIONE) && prima.size() > 1;
        }

        String Quando() {
            return FunzioniDate.DataItaliana(FunzioniDate.ConvertiDatadaLongAlSecondo(quando));
        }

        /** I campi che questa modifica ha cambiato. Una classificazione non lascia versioni, quindi fra due righe può esserci altro: di un prezzo si guarda solo il prezzo. */
        List<Diverso> Cambiati() {
            Set<Campo> suoi = Toccati(operazione);
            return Unione() || dopo == null ? List.of() : Confronta(prima.get(0), dopo, false).stream().filter(x -> suoi.contains(x.campo())).toList();
        }

        /** Breve, per l'elenco: {@code Quantità e prezzo}. */
        String Titolo() {
            if (Unione()) return "Unione di " + prima.size() + " movimenti";
            String speciale = Speciale(operazione);
            if (speciale != null) return speciale;
            List<String> l = new ArrayList<>();
            List<Campo> c = Cambiati().stream().map(Diverso::campo).toList();
            if (c.isEmpty()) return dopo == null || Confronta(prima.get(0), dopo, false).isEmpty() ? "Nessun cambiamento" : "Altri dati";
            if (c.contains(Campo.DATA)) l.add("Data");
            if (c.contains(Campo.WALLET) || c.contains(Campo.SOTTOWALLET)) l.add("Wallet");
            if (c.contains(Campo.OPERAZIONE) || c.contains(Campo.CLASSIFICAZIONE)) l.add("Tipo");
            if (c.contains(Campo.ESCE) || c.contains(Campo.ENTRA)) l.add("Quantità");
            if (c.contains(Campo.VALORE) || c.contains(Campo.FONTE)) l.add("Prezzo");
            if (c.contains(Campo.NOTE)) l.add("Note");
            if (l.isEmpty()) return "Altri dati";
            for (int i = 1; i < l.size(); i++) l.set(i, l.get(i).toLowerCase(java.util.Locale.ITALY));
            return l.size() == 1 ? l.get(0) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
        }

        /** Che cosa è successo, per intero. */
        String Frase() {
            if (Unione()) return "Hai unito " + prima.size() + " movimenti";
            return switch (operazione) {
                case "TraslaOrario" -> "Hai spostato l'orario";
                case MovimentiStorico.OP_PREZZO -> "Hai cambiato il prezzo";
                case MovimentiStorico.OP_NOTE -> "Hai cambiato le note";
                case MovimentiStorico.OP_RIMESSA -> "Hai rimesso com'era prima";
                case MovimentiStorico.OP_SOVRASCRITTURA -> "Il file ricaricato lo ha sostituito";
                case MiniPay_SpeseCarta.OP_DIVISIONE -> "Diviso per pagamento con la carta";
                case MiniPay_SpeseCarta.OP_ORARIO -> "Orario portato a quello del pagamento con la carta";
                case Principale_TipologiaReward.OP_REWARD_IN_DEPOSITO -> "Provento riportato a deposito da classificare";
                case Principale_TipologiaReward.OP_TIPOLOGIA_REWARD -> "Hai cambiato la tipologia di provento";
                case Principale_DerivatiMarcatura.OP_MARCA -> "Riconosciuto come derivato";
                case Principale_DerivatiMarcatura.OP_SPOSTA -> "Spostato sul conto derivati";
                case Principale_Derivati.OP_CLASSIFICA -> "Classificato come derivato";
                case Principale_Derivati.OP_ANNULLA -> "Derivato riportato da classificare";
                case Principale_Movimenti_SeparaUnisci.OP_UNIONE -> "Hai unito il movimento con altri";
                default -> "Hai modificato il movimento";
            };
        }
    }

    /** Che cosa può toccare un'operazione: quelle sul posto non cambiano né l'ID né la classificazione. */
    private static Set<Campo> Toccati(String operazione) {
        return switch (operazione) {
            case MovimentiStorico.OP_PREZZO -> EnumSet.of(Campo.VALORE, Campo.FONTE);
            case MovimentiStorico.OP_NOTE -> EnumSet.of(Campo.NOTE);
            case MovimentiStorico.OP_IN_PLACE, MovimentiStorico.OP_RIMESSA -> EnumSet.of(Campo.ESCE, Campo.ENTRA, Campo.VALORE, Campo.FONTE, Campo.NOTE);
            default -> EnumSet.allOf(Campo.class);
        };
    }

    /** Il nome breve delle operazioni che si riconoscono meglio dal gesto che dai campi, {@code null} per le altre. */
    private static String Speciale(String operazione) {
        return switch (operazione) {
            case "TraslaOrario", MiniPay_SpeseCarta.OP_ORARIO -> "Orario";
            case MiniPay_SpeseCarta.OP_DIVISIONE -> "Diviso in più pagamenti";
            case MovimentiStorico.OP_SOVRASCRITTURA -> "File ricaricato";
            case Principale_TipologiaReward.OP_REWARD_IN_DEPOSITO, Principale_TipologiaReward.OP_TIPOLOGIA_REWARD -> "Tipo di provento";
            case Principale_DerivatiMarcatura.OP_MARCA, Principale_DerivatiMarcatura.OP_SPOSTA, Principale_Derivati.OP_CLASSIFICA, Principale_Derivati.OP_ANNULLA -> "Derivato";
            case Principale_Movimenti_SeparaUnisci.OP_UNIONE -> "Unione";
            default -> null;
        };
    }

    /** Le righe di un'unione si salvano una dopo l'altra, in pochi millisecondi: oltre questa distanza sono due unioni. */
    private static final long STESSA_UNIONE = 2000;

    /**
     * I passaggi dal più recente.
     *
     * @param versioni quelle di {@link MovimentiStorico#Versioni}, {@code {IdVecchio, DataModifica, RigaOriginale, Operazione, IdNuovo}}
     * @param vivo il movimento di adesso, {@code null} se non c'è più
     */
    static List<Passaggio> Leggi(List<String[]> versioni, String[] vivo) {
        List<String[]> l = new ArrayList<>(versioni);
        l.sort(Comparator.comparingLong(v -> Long.parseLong(v[1])));
        //dalla più vecchia: le righe di un'unione finiscono nello stesso passaggio. Con la sola data la finestra di prima mostrava sempre la prima (bug B43)
        List<List<String[]>> gruppi = new ArrayList<>();
        for (String[] v : l) {
            List<String[]> g = gruppi.isEmpty() ? null : gruppi.get(gruppi.size() - 1);
            String[] p = g == null ? null : g.get(g.size() - 1);
            boolean insieme = p != null && Principale_Movimenti_SeparaUnisci.OP_UNIONE.equals(v[3]) && v[3].equals(p[3]) && Objects.equals(v[4], p[4])
                    && Long.parseLong(v[1]) - Long.parseLong(p[1]) < STESSA_UNIONE;
            if (insieme) g.add(v);
            else gruppi.add(new ArrayList<>(List.<String[]>of(v)));
        }
        List<Passaggio> r = new ArrayList<>();
        for (int i = 0; i < gruppi.size(); i++) {
            List<String[]> g = gruppi.get(i);
            String[] dopo = i == gruppi.size() - 1 ? vivo : Seguente(gruppi.get(i + 1), g.get(0)[4]);
            List<String[]> prima = new ArrayList<>(g.stream().map(v -> Importazioni.DeserializzaRiga(v[2])).toList());
            prima.sort(Comparator.comparing(v -> Cella(v, 1)));
            r.add(0, new Passaggio(Long.parseLong(g.get(0)[1]), g.get(0)[3] == null ? "" : g.get(0)[3], prima, dopo));
        }
        return r;
    }

    /** Fra le righe del passaggio dopo quella nata da questo: con un'unione sono più di una. */
    private static String[] Seguente(List<String[]> gruppo, String idNuovo) {
        for (String[] v : gruppo) if (Objects.equals(v[0], idNuovo)) return Importazioni.DeserializzaRiga(v[2]);
        return Importazioni.DeserializzaRiga(gruppo.get(0)[2]);
    }

    /** @param tutto anche i campi uguali, tranne quelli vuoti da tutte e due le parti */
    static List<Diverso> Confronta(String[] prima, String[] dopo, boolean tutto) {
        List<Diverso> l = new ArrayList<>();
        for (Campo c : Campo.values()) {
            boolean diverso = c.Diverso(prima, dopo);
            String a = c.Testo(prima), b = c.Testo(dopo);
            if (tutto ? a.isEmpty() && b.isEmpty() : !diverso) continue;
            //cambiato, ma si leggerebbe uguale: il tipo o l'indirizzo della moneta, o un prezzo confermato
            if (diverso && a.equals(b)) {
                a = Dettaglio(c, prima);
                b = Dettaglio(c, dopo);
                if (a.equals(b) && !tutto) continue;
            }
            l.add(new Diverso(c, a, b));
        }
        return l;
    }

    private static String Dettaglio(Campo c, String[] v) {
        if (c == Campo.VALORE) return c.Testo(v) + ("SI".equalsIgnoreCase(Cella(v, 32)) ? ", confermato" : ", da confermare");
        if (c != Campo.ESCE && c != Campo.ENTRA) return Cella(v, c.posizioni[0]);
        int base = c == Campo.ESCE ? 8 : 11, indirizzo = c == Campo.ESCE ? 26 : 28;
        return c.Testo(v) + (Cella(v, base + 1).isBlank() ? "" : ", " + Cella(v, base + 1)) + (Cella(v, indirizzo).isBlank() ? "" : ", " + Cella(v, indirizzo));
    }

    // ------------------------------------------------------------------------------------------------ rimettere com'era

    /** Che cosa tornerebbe com'era. {@code motivo} dice perché non si può, vuoto se si può. */
    record Ritorno(List<Campo> campi, Map<Integer, String> valori, String motivo) {

        boolean Possibile() {
            return motivo.isEmpty();
        }

        /** {@code Rimetti il prezzo di prima}. */
        String Pulsante() {
            boolean q = campi.contains(Campo.ESCE) || campi.contains(Campo.ENTRA), p = campi.contains(Campo.VALORE) || campi.contains(Campo.FONTE), n = campi.contains(Campo.NOTE);
            if (q && !p && !n) return "Rimetti la quantità di prima";
            if (p && !q && !n) return "Rimetti il prezzo di prima";
            if (n && !p && !q) return "Rimetti le note di prima";
            return "Rimetti com'era prima";
        }
    }

    /**
     * Che cosa torna com'era prima di un passaggio: solo i campi che quel passaggio ha cambiato, e solo se il movimento di adesso li ha diversi. Data, wallet, tipo e
     * collegamenti non si toccano: cambiano l'ID del movimento o anche altri movimenti, e per quelli c'è la maschera <i>Modifica</i>.
     */
    static Ritorno Torna(Passaggio p, String[] vivo) {
        if (vivo == null) return new Ritorno(List.of(), Map.of(), "Il movimento non c'è più.");
        if (p.Unione() || p.dopo() == null) return new Ritorno(List.of(), Map.of(), "I movimenti di partenza non ci sono più nell'archivio, qui ne resta la copia.");
        String[] prima = p.prima().get(0);
        List<Campo> cambiati = p.Cambiati().stream().map(Diverso::campo).toList();
        if (cambiati.isEmpty()) return new Ritorno(List.of(), Map.of(), "Qui non c'è niente da rimettere.");
        if (cambiati.stream().anyMatch(c -> !c.rimettibile && c != Campo.DAL_FILE)) return new Ritorno(List.of(), Map.of(), "Questo passaggio ha cambiato anche data, wallet, tipo o collegamenti.\nPer tornare indietro usa Modifica.");
        if (cambiati.contains(Campo.ESCE) || cambiati.contains(Campo.ENTRA)) for (int i : new int[] {8, 9, 26, 11, 12, 28})
            if (!SenzaMarca(Cella(prima, i)).equals(SenzaMarca(Cella(p.dopo(), i)))) return new Ritorno(List.of(), Map.of(), "Questo passaggio ha cambiato anche la moneta.\nPer tornare indietro usa Modifica.");
        List<Campo> campi = new ArrayList<>();
        Map<Integer, String> valori = new TreeMap<>();
        for (Campo c : cambiati) {
            int quanti = valori.size();
            for (int i : c.DaRimettere()) if (c.rimettibile && !Cella(prima, i).equals(Cella(vivo, i))) valori.put(i, Cella(prima, i));
            if (valori.size() > quanti) campi.add(c);
        }
        if (campi.isEmpty()) return new Ritorno(List.of(), Map.of(), "Il movimento è già com'era prima di questo passaggio.");
        boolean quantita = campi.contains(Campo.ESCE) || campi.contains(Campo.ENTRA);
        if (quantita && GUI_ModificaMovimento.SoloPrezzoENote(vivo)) return new Ritorno(List.of(), Map.of(), "La quantità è legata ad altri movimenti.\nPer cambiarla usa Modifica, che prima scioglie il collegamento.");
        return new Ritorno(campi, valori, "");
    }

    /** Un token segnato come truffa prende due asterischi su tutto l'archivio: è sempre la stessa moneta. */
    private static String SenzaMarca(String moneta) {
        return Funzioni.isSCAM(moneta) ? moneta.substring(0, moneta.length() - 3) : moneta;
    }

    /** Scrive i valori di prima sul movimento e lo registra come una modifica in più: si può tornare indietro anche da questa. */
    static void Rimetti(String[] vivo, Ritorno r) {
        MovimentiStorico.AccodaPrimaDiModificare(vivo, MovimentiStorico.OP_RIMESSA);
        r.valori().forEach((i, valore) -> vivo[i] = valore);
    }

    /** Il documento da cui è arrivato il movimento, per la prima voce dell'elenco. */
    static String Origine(String[] v) {
        int id = DocumentiFonte.IdDaCampo41(Cella(v, 41));
        DocumentiFonte.Documento d = id > 0 && DatabaseH2.connectionPersonale != null ? DocumentiFonte.Leggi(id) : null;
        return d != null ? Principale_GestioneDocumentale.Nome(d) : "Prima di ogni modifica";
    }
}
