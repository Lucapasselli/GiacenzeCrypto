package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * La logica della sezione «Pool di liquidità» di Analisi Crypto (12/12/2026, decisioni D-PL1..3 in
 * {@code nocommit/Documentazione/Analisi_Sezione_Pool_Liquidita.md}): le posizioni ricavate dai movimenti, con versato, ritirato,
 * commissioni, costi di rete, risultato economico, confronto col tenere fermi i token e plusvalenze fiscali. Senza Swing.
 *
 * <p><b>Informativa</b>: niente {@code Epoca()}, golden master né dichiarazioni. Non ricalcola niente del motore: le plusvalenze sono
 * i {@code [19]} già scritti, i valori i {@code [15]} delle righe. Tre famiglie: gli NFT delle posizioni
 * ({@link PosizioniLiquidita#IsNFTPosizione}), i token LP e vault fungibili ({@link TokenPool}), le pool interne degli exchange
 * ({@link PoolInterne}).</p>
 *
 * <p><b>Una posizione si segue per identità del token, mai per wallet</b>: un trasferimento fra wallet propri ({@code PTW},
 * {@code DTW}, {@code TI}) la sposta senza chiuderla. Una posizione LP si chiude quando la quantità scende sotto un milionesimo
 * della massima raggiunta: rientrare dopo è una posizione nuova.</p>
 */
final class Principale_PoolLiquidita {

    private Principale_PoolLiquidita() {
    }

    private static final MathContext MC = new MathContext(34, RoundingMode.HALF_EVEN);
    /** Sotto questa parte della quantità massima una posizione LP è chiusa (resto degli arrotondamenti). */
    static final BigDecimal SOGLIA_CHIUSURA_LP = new BigDecimal("0.000001");
    /** Una pool interna si chiude con il ritiro che porta via almeno questa parte della liquidità (come {@link PoolInterne}). */
    private static final BigDecimal TOLLERANZA_CHIUSURA_INTERNA = new BigDecimal("0.999");

    enum Tipo {
        NFT("Posizione NFT"), LP("Token LP o vault"), INTERNA("Pool interna");

        final String Testo;

        Tipo(String t) {
            Testo = t;
        }
    }

    enum TipoOperazione {
        APERTURA("Apertura"), VERSAMENTO("Versamento"), RITIRO("Ritiro"), CHIUSURA("Chiusura"),
        COMMISSIONI("Commissioni della pool"), RICOMPENSA("Ricompensa nel token della pool"),
        ENTRATA("Entrata senza contropartita"), USCITA("Uscita senza contropartita"), SCAMBIO_POOL("Scambio della pool");

        final String Testo;

        TipoOperazione(String t) {
            Testo = t;
        }
    }

    /** Una moneta con la sua quantità, per i token versati, ritirati o incassati. */
    static final class Token {
        final String Simbolo, Tipo, Address, Rete;
        BigDecimal Qta = BigDecimal.ZERO;

        Token(String simbolo, String tipo, String address, String rete) {
            Simbolo = simbolo;
            Tipo = tipo;
            Address = address == null ? "" : address.trim();
            Rete = rete == null ? "" : rete.trim();
        }

        String Chiave() {
            return Address.isEmpty() ? Simbolo.toUpperCase(Locale.ROOT) : Rete.toUpperCase(Locale.ROOT) + "|" + Address.toLowerCase(Locale.ROOT);
        }

        Moneta Moneta(BigDecimal q) {
            Moneta m = new Moneta();
            m.Moneta = Simbolo;
            m.Tipo = Tipo;
            m.MonetaAddress = Address;
            m.Rete = Rete;
            m.Qta = q.abs().stripTrailingZeros().toPlainString();
            return m;
        }
    }

    /** Un'operazione di una posizione: le righe della stessa transazione e dello stesso verso, unite. */
    static final class Operazione {
        final String Id, Data, Wallet;
        TipoOperazione Tipo;
        final List<String> Ids = new ArrayList<>();
        final Map<String, Token> Dati = new LinkedHashMap<>(), Ricevuti = new LinkedHashMap<>();
        BigDecimal Valore = BigDecimal.ZERO;
        BigDecimal Plusvalenza = BigDecimal.ZERO;
        boolean SenzaPrezzo;
        String Note = "", Tx = "";
        Posizione Posizione;

        Operazione(String id, String data, String wallet, TipoOperazione tipo) {
            Id = id;
            Data = data;
            Wallet = wallet;
            Tipo = tipo;
        }

        String TestoDati() {
            return Testo(Dati);
        }

        String TestoRicevuti() {
            return Testo(Ricevuti);
        }
    }

    /** Una posizione: un episodio di un token di pool, dall'entrata a quando la quantità torna a zero. */
    static final class Posizione {
        final Tipo Tipo;
        final String Identita;
        final int Episodio;
        /** Il token della posizione (NFT, LP, o la coppia per una pool interna). */
        final String Token, NomeEsteso, Address, Rete;
        String Gruppo = "";
        final Set<String> Wallet = new LinkedHashSet<>();
        String PrimoId, UltimoId, Apertura = "", Chiusura = "", IdChiusura = "", TxChiusura = "";
        boolean Aperta = true;
        BigDecimal Quantita = BigDecimal.ZERO, QtaMassima = BigDecimal.ZERO;
        BigDecimal Versato = BigDecimal.ZERO, Ritirato = BigDecimal.ZERO, Commissioni = BigDecimal.ZERO, CostiRete = BigDecimal.ZERO,
                Ricompense = BigDecimal.ZERO, Plusvalenze = BigDecimal.ZERO;
        boolean ValoriMancanti;
        final Map<String, Token> TokenVersati = new LinkedHashMap<>(), TokenRitirati = new LinkedHashMap<>(),
                TokenCommissioni = new LinkedHashMap<>();
        final List<Operazione> Operazioni = new ArrayList<>();
        /** Indirizzi delle pool ({@code [30]}) e transazioni ({@code [24]|wallet}) delle righe della posizione. */
        final Set<String> Pool = new HashSet<>(), Transazioni = new LinkedHashSet<>();
        /** Prezzi unitari dei token nelle righe dell'ultima operazione: alla chiusura il confronto col tenere li usa senza cercarli. */
        final Map<String, BigDecimal> PrezziUltimaOperazione = new HashMap<>();
        /** Come {@link #PrezziUltimaOperazione}, per transazione (chiave {@code firma minuscola|wallet}): le commissioni di una raccolta si valutano col prezzo della sua transazione. */
        final Map<String, Map<String, BigDecimal>> PrezziPerTx = new HashMap<>();
        /** Orca: le firme originali (maiuscole e minuscole contano) delle transazioni della posizione, per leggere le commissioni dalla blockchain. */
        final Set<String> FirmeSolana = new LinkedHashSet<>();
        /** Le transazioni che hanno già le commissioni in righe a parte (importate col programma da quando le divide): la blockchain non si legge. */
        final Set<String> TxConCommissioni = new HashSet<>();
        /** Orca, posizioni già in archivio: valore delle commissioni lette dalla blockchain e spostate da ritirato a commissioni, solo a video. */
        BigDecimal CommissioniLette = BigDecimal.ZERO;
        boolean CommissioniLetteFatto;
        String NotaCommissioniLette = "";
        /** Per le pool interne: le monete ancora nel sotto-wallet (stima del valore attuale). */
        final Map<String, Token> Residuo = new LinkedHashMap<>();
        /** Il riconoscimento del token LP (regola o scelta a mano), vuoto per NFT e pool interne. */
        String Riconoscimento = "";
        /** Il nome da mostrare: la coppia dei token versati, o il token. */
        String Nome = "";

        //Valutazione (in sottofondo, vedi Valuta)
        volatile boolean Valutata;
        BigDecimal ValoreAttuale, ValoreTenuti, ValoreRitiratiFine, ValoreCommissioniFine;
        String DataFine = "", NotaValutazione = "";
        /** Con che prezzi è valutata una posizione aperta: di adesso, o con l'ultimo prezzo salvato (vuoto per le chiuse). */
        String PrezziUsati = "";

        Posizione(Tipo tipo, String identita, int episodio, String token, String nome, String address, String rete) {
            Tipo = tipo;
            Identita = identita;
            Episodio = episodio;
            Token = token;
            NomeEsteso = nome == null ? "" : nome.trim();
            Address = address == null ? "" : address.trim();
            Rete = rete == null ? "" : rete.trim();
        }

        String Chiave() {
            return Identita + "#" + Episodio;
        }

        /** Ritirato + commissioni + valore attuale (se aperta) − versato − costi di rete; {@code null} se manca il valore attuale. */
        BigDecimal Risultato() {
            BigDecimal r = Ritirato.add(Commissioni).subtract(Versato).subtract(CostiRete);
            if (!Aperta) return r;
            return ValoreAttuale == null ? null : r.add(ValoreAttuale);
        }

        /**
         * Valore alla fine dei token ritirati (più il valore attuale se aperta) meno il valore alla fine dei token versati: quanto la pool
         * ha reso rispetto al tenerli fermi. Non è la perdita impermanente: dentro ci sono i rendimenti dei vault e le commissioni già nel
         * token LP, e vale anche quando si esce con token diversi da quelli versati.
         */
        BigDecimal PoolControTenere() {
            if (ValoreTenuti == null || ValoreRitiratiFine == null || (Aperta && ValoreAttuale == null)) return null;
            return ValoreRitiratiFine.add(Aperta ? ValoreAttuale : BigDecimal.ZERO).subtract(ValoreTenuti);
        }

        /** Pool contro tenere fermi più le commissioni raccolte a parte, valutate alla fine. */
        BigDecimal RispettoAlTenere() {
            BigDecimal pi = PoolControTenere();
            return pi == null || ValoreCommissioniFine == null ? null : pi.add(ValoreCommissioniFine);
        }
    }

    record Problema(String Id, String Data, String Pool, boolean Avviso, String Testo) {
    }

    /** Un token di pool fungibile visto nell'archivio, per la scheda dei token. */
    record TokenVisto(String Simbolo, String NomeEsteso, String Address, String Rete, String Motivo, boolean Pool, boolean AMano, int Righe) {
        String Chiave() {
            return TokenPool.Chiave(Simbolo, Address, Rete);
        }
    }

    record Quadro(List<Posizione> Posizioni, List<Operazione> Operazioni, List<Problema> Problemi, List<TokenVisto> Token) {
    }

    // ------------------------------------------------------------------------------------------------------ calcolo

    /**
     * Il quadro sulle righe di adesso, con le scelte e le regole dei token di pool di adesso. Il gruppo è sempre quello vero del wallet
     * (è un filtro per l'utente, non la pila del LiFo: non dipende dall'opzione delle plusvalenze per wallet).
     */
    static Quadro Calcola() {
        return Calcola(new ArrayList<>(Principale.MappaCryptoWallet.values()), Prestiti.Gruppo(true), TokenPool.Riconoscitore.Attuale(),
                SottoWalletDalleConfigurazioni());
    }

    /** Come {@link #Calcola(Collection, Function, TokenPool.Riconoscitore, List)} senza sotto-wallet dalle configurazioni. */
    static Quadro Calcola(Collection<String[]> Movimenti, Function<String[], String> Gruppo, TokenPool.Riconoscitore R) {
        return Calcola(Movimenti, Gruppo, R, List.of());
    }

    /**
     * Un sotto-wallet che è una pool interna: dalle configurazioni di importazione ({@code sottoWalletPool}, con le causali di
     * {@code walletSpecularePerCausale} che ci portano le monete), come lo usa {@link PoolInterne#Chiudi}.
     * @param Causali le causali ({@code [7]}) dei trasferimenti della pool, {@code null} = tutti i trasferimenti del sotto-wallet
     */
    record SottoWalletPool(String Exchange, String SottoWallet, Set<String> Causali) {
    }

    /**
     * I sotto-wallet delle pool interne dichiarati nelle configurazioni di importazione in uso ({@code config/import/} e la
     * cartella vecchia), letti solo per le tre chiavi che servono. Una configurazione che non si legge si salta.
     */
    static List<SottoWalletPool> SottoWalletDalleConfigurazioni() {
        List<SottoWalletPool> l = new ArrayList<>();
        for (String Cartella : new String[]{VarStatiche.getCartella_ConfigImport(), VarStatiche.getCartella_ImportConfig()}) {
            java.io.File[] f = Cartella == null ? null : new java.io.File(Cartella).listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".json"));
            if (f == null) continue;
            for (java.io.File x : f) {
                try {
                    l.addAll(SottoWalletDa(java.nio.file.Files.readString(x.toPath())));
                } catch (Exception ex) {
                    //una configurazione illeggibile non toglie le altre
                }
            }
        }
        return l;
    }

    /** I sotto-wallet delle pool di una configurazione di importazione (testo JSON). */
    static List<SottoWalletPool> SottoWalletDa(String Json) {
        List<SottoWalletPool> l = new ArrayList<>();
        com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(Json).getAsJsonObject();
        if (!o.has("sottoWalletPool") || !o.get("sottoWalletPool").isJsonArray() || !o.has("nomeExchange")) return l;
        String Ex = o.get("nomeExchange").getAsString().trim();
        com.google.gson.JsonObject Spec = o.has("walletSpecularePerCausale") && o.get("walletSpecularePerCausale").isJsonObject()
                ? o.getAsJsonObject("walletSpecularePerCausale") : new com.google.gson.JsonObject();
        for (com.google.gson.JsonElement e : o.getAsJsonArray("sottoWalletPool")) {
            String sw = e.getAsString().trim();
            if (sw.isEmpty()) continue;
            Set<String> C = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Map.Entry<String, com.google.gson.JsonElement> c : Spec.entrySet()) {
                if (c.getValue().isJsonPrimitive() && c.getValue().getAsString().trim().equalsIgnoreCase(sw)) C.add(c.getKey().trim());
            }
            if (!C.isEmpty()) l.add(new SottoWalletPool(Ex, sw, C));
        }
        return l;
    }

    /**
     * @param Movimenti le righe in ordine di ID
     * @param Gruppo il gruppo wallet di una riga
     * @param R il riconoscimento dei token LP
     * @param SottoWallet i sotto-wallet delle pool interne dichiarati nelle configurazioni (oltre a quelli con scambi della pool)
     */
    static Quadro Calcola(Collection<String[]> Movimenti, Function<String[], String> Gruppo, TokenPool.Riconoscitore R, List<SottoWalletPool> SottoWallet) {
        TreeMap<String, String[]> Ordinate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : Movimenti) if (v != null && v.length > 34 && v[0] != null) Ordinate.put(v[0], v);
        Stato S = new Stato(Gruppo, R, Ordinate);
        for (String[] v : Ordinate.values()) S.Riga(v);
        S.PoolInterne(SottoWallet);
        S.Commissioni();
        S.CostiDiRete();
        S.DaClassificare();
        for (Posizione p : S.Tutte) {
            p.Nome = NomePosizione(p);
            if (p.Tipo != Tipo.INTERNA && p.Quantita.compareTo(p.QtaMassima.multiply(SOGLIA_CHIUSURA_LP).negate()) < 0) {
                S.Problemi.add(new Problema(p.UltimoId, Data(p.UltimoId, Ordinate), p.Nome, false,
                        "Esce più token della pool di quanto ne è entrato: manca una parte della storia (un'importazione o un movimento)"));
            }
        }
        List<Operazione> Tutte = new ArrayList<>();
        for (Posizione p : S.Tutte) Tutte.addAll(p.Operazioni);
        Tutte.sort((a, b) -> a.Id.compareToIgnoreCase(b.Id));
        List<Posizione> Pos = new ArrayList<>(S.Tutte);
        Pos.sort((a, b) -> b.PrimoId.compareToIgnoreCase(a.PrimoId));
        S.Problemi.sort((a, b) -> a.Id().compareToIgnoreCase(b.Id()));
        List<TokenVisto> Tok = new ArrayList<>(S.TokenVisti.values());
        Tok.sort((a, b) -> a.Simbolo().compareToIgnoreCase(b.Simbolo()));
        return new Quadro(Pos, Tutte, S.Problemi, Tok);
    }

    /** Lo stato della passata sulle righe. */
    private static final class Stato {
        final Function<String[], String> Gruppo;
        final TokenPool.Riconoscitore R;
        final TreeMap<String, String[]> Righe;
        final List<Posizione> Tutte = new ArrayList<>();
        final List<Problema> Problemi = new ArrayList<>();
        final Map<String, Posizione> Corrente = new HashMap<>();
        final Map<String, Integer> Episodi = new HashMap<>();
        /** Riga → posizione (per le commissioni collegate con [20]). */
        final Map<String, Posizione> PerRiga = new HashMap<>();
        /** Transazione|wallet → posizioni toccate. */
        final Map<String, Set<Posizione>> PerTransazione = new HashMap<>();
        final List<String[]> Reward = new ArrayList<>();
        final Map<String, List<String[]>> CommissioniRete = new HashMap<>();
        final Map<String, TokenVisto> TokenVisti = new LinkedHashMap<>();
        /** Ultima operazione aperta per posizione + transazione + verso, per unire le righe. */
        final Map<String, Operazione> OpAperte = new HashMap<>();

        Stato(Function<String[], String> gruppo, TokenPool.Riconoscitore r, TreeMap<String, String[]> righe) {
            Gruppo = gruppo;
            R = r;
            Righe = righe;
        }

        /** L'identità del token di pool della gamba, {@code null} se non è di pool. */
        String Identita(String[] v, boolean uscita) {
            String s = uscita ? v[8] : v[11];
            if (Funzioni.noData(s)) return null;
            if (PosizioniLiquidita.Gamba(v, uscita)) return "NFT|" + s.trim();
            String nome = uscita ? v[25] : v[27], tipo = uscita ? v[9] : v[12], ad = uscita ? v[26] : v[28];
            TokenPool.Esito e = R.Esito(s.trim(), nome, tipo, ad, Rete(v));
            if (!e.motivo().isEmpty()) {
                String k = TokenPool.Chiave(s.trim(), ad, Rete(v));
                TokenVisto t = TokenVisti.get(k);
                //Le righe a mano non hanno nome esteso, indirizzo né rete: restano quelli della prima riga che li ha
                String n = T(nome), a = T(ad).isEmpty() ? TokenPool.IndirizzoNelSimbolo(s) : T(ad), rt = Rete(v);
                if (t != null) {
                    if (n.isEmpty()) n = t.NomeEsteso();
                    if (a.isEmpty()) a = t.Address();
                    if (rt.isEmpty()) rt = t.Rete();
                }
                TokenVisti.put(k, new TokenVisto(t == null ? s.trim() : t.Simbolo(), n, a, rt, t != null && !t.Motivo().isEmpty() && !e.pool() == !t.Pool() ? t.Motivo() : e.motivo(),
                        e.pool(), e.aMano(), t == null ? 1 : t.Righe() + 1));
            }
            if (!e.pool()) return null;
            return "LP|" + TokenPool.Chiave(s.trim(), ad, "");
        }

        void Riga(String[] v) {
            String cat = Categoria(v);
            if (Commissione(v)) {
                if (!Funzioni.noData(v[24])) CommissioniRete.computeIfAbsent(Tx(v), k -> new ArrayList<>()).add(v);
                return;
            }
            if (PosizioniLiquidita.CAMPO5_REWARD.equalsIgnoreCase(T(v[5]))) {
                Reward.add(v);
                return;
            }
            String U = Identita(v, true), E = Identita(v, false);
            if (U == null && E == null) return;
            if (U != null && U.equals(E)) return;
            if (cat.equalsIgnoreCase("TI")) {
                //Trasferimento interno: la posizione resta dov'è, si annota solo il wallet
                Posizione p = Corrente.get(U != null ? U : E);
                if (p != null) p.Wallet.add(Wallet(v));
                return;
            }
            //PTW e DTW sono sempre spostamenti fra wallet propri, anche quelli di uno scambio differito: lo scambio vero è la
            //riga SC che la classificazione genera, e la si conta lì (visto sui GM di GMX e sugli LP del 2022)
            String c18 = T(v[18]).toUpperCase(Locale.ROOT);
            if (c18.startsWith("PTW") || c18.startsWith("DTW")) {
                Posizione p = Corrente.get(U != null ? U : E);
                if (p != null) p.Wallet.add(Wallet(v));
                return;
            }
            boolean DueGambe = !Funzioni.noData(v[8]) && !Funzioni.noData(v[11]);
            if (U != null) {
                //Esce il token della pool: ritiro (scambio o scambio differito) o uscita senza contropartita
                TipoOperazione t = DueGambe ? TipoOperazione.RITIRO : TipoOperazione.USCITA;
                Posizione p = Posizione(U, v, true);
                BigDecimal q = Abs(v[10]);
                p.Quantita = p.Quantita.subtract(q);
                Operazione op = Op(p, v, t, "U");
                op.Valore = op.Valore.add(Abs(v[15]));
                Aggiungi(op.Dati, v, true, q);
                p.Ritirato = p.Ritirato.add(Abs(v[15]));
                SenzaPrezzo(p, op, v);
                if (DueGambe) {
                    Token r = Aggiungi(op.Ricevuti, v, false, Abs(v[13]));
                    Aggiungi(p.TokenRitirati, v, false, Abs(v[13]));
                    Prezzo(p, r, v);
                }
                //Uno scambio fra due token di pool conta, per le plusvalenze, nella posizione da cui si esce
                BigDecimal pl = Num(v[19]);
                if (pl != null) {
                    op.Plusvalenza = op.Plusvalenza.add(pl);
                    p.Plusvalenze = p.Plusvalenze.add(pl);
                }
                if (t == TipoOperazione.USCITA && c18.isEmpty()) {
                    Problemi.add(new Problema(v[0], v[1], p.Token, false, "Il token della pool esce senza che sia indicato dove va: prelievo da classificare"));
                }
                Chiudi(p, op);
            }
            if (E != null) {
                TipoOperazione t;
                if (DueGambe) t = TipoOperazione.VERSAMENTO;
                else if (Ricompensa(v)) t = TipoOperazione.RICOMPENSA;
                else t = TipoOperazione.ENTRATA;
                Posizione p = Posizione(E, v, false);
                boolean Nuova = p.Operazioni.isEmpty();
                BigDecimal q = Abs(v[13]);
                p.Quantita = p.Quantita.add(q);
                if (p.Quantita.compareTo(p.QtaMassima) > 0) p.QtaMassima = p.Quantita;
                Operazione op = Op(p, v, t == TipoOperazione.VERSAMENTO && Nuova ? TipoOperazione.APERTURA : t, "E");
                Aggiungi(op.Ricevuti, v, false, q);
                if (t == TipoOperazione.RICOMPENSA) {
                    op.Valore = op.Valore.add(Abs(v[15]));
                    p.Ricompense = p.Ricompense.add(Abs(v[15]));
                } else {
                    op.Valore = op.Valore.add(Abs(v[15]));
                    p.Versato = p.Versato.add(Abs(v[15]));
                    SenzaPrezzo(p, op, v);
                    if (DueGambe) {
                        //Anche il token di un'altra pool (LP versato in un vault): il confronto col tenere lo valuta come gli altri
                        Aggiungi(op.Dati, v, true, Abs(v[10]));
                        Aggiungi(p.TokenVersati, v, true, Abs(v[10]));
                    } else if (T(v[18]).isEmpty()) {
                        Problemi.add(new Problema(v[0], v[1], p.Token, true,
                                "Il token della pool entra senza contropartita: vale il suo valore di mercato come versato"));
                    }
                }
            }
        }

        /** La posizione corrente dell'identità, o una nuova se non c'è o è chiusa. */
        Posizione Posizione(String Id, String[] v, boolean uscita) {
            Posizione p = Corrente.get(Id);
            //Una riga della stessa transazione che ha chiuso la posizione resta nella posizione (le gambe di una chiusura)
            boolean StessaChiusura = p != null && !p.Aperta && p.TxChiusura.equals(Funzioni.noData(v[24]) ? v[0].split("_")[0] : Tx(v));
            if (p == null || (!p.Aperta && !StessaChiusura)) {
                int ep = Episodi.merge(Id, 1, Integer::sum);
                boolean nft = Id.startsWith("NFT|");
                p = new Posizione(nft ? Tipo.NFT : Tipo.LP, Id, ep, T(uscita ? v[8] : v[11]), uscita ? v[25] : v[27], uscita ? v[26] : v[28], Rete(v));
                p.Gruppo = Gruppo.apply(v);
                p.PrimoId = v[0];
                p.Apertura = v[1];
                if (!nft) {
                    TokenPool.Esito e = R.Esito(T(uscita ? v[8] : v[11]), uscita ? v[25] : v[27], uscita ? v[9] : v[12], uscita ? v[26] : v[28], Rete(v));
                    p.Riconoscimento = e.motivo();
                }
                Corrente.put(Id, p);
                Tutte.add(p);
            }
            p.Wallet.add(Wallet(v));
            p.UltimoId = v[0];
            if (p.Tipo == Tipo.NFT && "SOL".equalsIgnoreCase(Rete(v)) && !Funzioni.noData(v[24])) p.FirmeSolana.add(T(v[24]));
            if (!T(v[30]).isEmpty()) p.Pool.add(T(v[30]).toLowerCase(Locale.ROOT) + "|" + T(v[3]));
            if (!Funzioni.noData(v[24])) {
                p.Transazioni.add(Tx(v));
                PerTransazione.computeIfAbsent(Tx(v), k -> new LinkedHashSet<>()).add(p);
            }
            PerRiga.put(v[0], p);
            return p;
        }

        /** L'operazione della posizione per la transazione e il verso della riga (le righe di una transazione si uniscono). */
        Operazione Op(Posizione p, String[] v, TipoOperazione t, String Verso) {
            String Tx = Funzioni.noData(v[24]) ? v[0].split("_")[0] : Tx(v);
            //Le righe della stessa transazione e dello stesso verso si uniscono, ma una ricompensa o un'entrata senza contropartita
            //resta un'operazione a sé accanto a un versamento
            String Classe = t == TipoOperazione.APERTURA || t == TipoOperazione.VERSAMENTO ? "V" : t == TipoOperazione.RITIRO ? "R" : t.name();
            String k = p.Chiave() + "|" + Tx + "|" + Verso + "|" + Classe;
            Operazione op = OpAperte.get(k);
            if (op == null) {
                op = new Operazione(v[0], v[1], Wallet(v), t);
                op.Posizione = p;
                op.Tx = Tx;
                p.Operazioni.add(op);
                OpAperte.put(k, op);
                //Le commissioni arrivano dopo la passata: non cancellano i prezzi dell'ultima operazione vera
                if (t != TipoOperazione.COMMISSIONI) p.PrezziUltimaOperazione.clear();
            }
            op.Ids.add(v[0]);
            return op;
        }

        /** Dopo un'uscita: la posizione si chiude se la quantità torna a zero (per gli LP sotto la soglia). */
        void Chiudi(Posizione p, Operazione op) {
            if (!p.Aperta || p.Quantita.compareTo(p.QtaMassima.multiply(SOGLIA_CHIUSURA_LP)) > 0) return;
            p.Aperta = false;
            p.Chiusura = op.Data;
            p.IdChiusura = op.Id;
            p.TxChiusura = op.Tx;
            if (op.Tipo == TipoOperazione.RITIRO) op.Tipo = TipoOperazione.CHIUSURA;
        }

        /**
         * Le pool interne degli exchange: i sotto-wallet delle configurazioni di importazione (anche con soli versamenti) e quelli con
         * scambi della pool ({@link PoolInterne}) di configurazioni che non ci sono più.
         */
        void PoolInterne(List<SottoWalletPool> DaConfig) {
            Map<String, Set<String>> SottoWallet = new LinkedHashMap<>();
            for (SottoWalletPool x : DaConfig) {
                SottoWallet.merge(x.Exchange().toLowerCase(Locale.ROOT) + "\u0000" + x.SottoWallet().toLowerCase(Locale.ROOT), x.Causali(), (a, b) -> {
                    Set<String> u = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                    u.addAll(a);
                    u.addAll(b);
                    return u;
                });
            }
            for (String[] v : Righe.values()) {
                if (v.length <= Derivati.CAMPO_DATI) continue;
                Map<String, String> d = Derivati.Dati(v);
                if (d.containsKey(PoolInterne.CHIAVE_RITIRO) || d.containsKey(PoolInterne.CHIAVE_SCAMBIO)) {
                    SottoWallet.putIfAbsent(T(v[3]).toLowerCase(Locale.ROOT) + "\u0000" + T(v[4]).toLowerCase(Locale.ROOT), null);
                }
            }
            for (Map.Entry<String, Set<String>> sw : SottoWallet.entrySet()) {
                String[] k = sw.getKey().split("\u0000", -1);
                Interna(k[0], k[1], sw.getValue());
            }
        }

        private void Interna(String Exchange, String SottoWallet, Set<String> Causali) {
            //Le operazioni: le gambe del sotto-wallet dello stesso secondo e dello stesso verso (come PoolInterne.Calcola)
            TreeMap<String, List<String[]>> PerOp = new TreeMap<>();
            List<String[]> Scambi = new ArrayList<>();
            for (String[] v : Righe.values()) {
                if (v.length <= Derivati.CAMPO_DATI || !T(v[3]).equalsIgnoreCase(Exchange) || !T(v[4]).equalsIgnoreCase(SottoWallet)) continue;
                if (Derivati.Dati(v).containsKey(PoolInterne.CHIAVE_RITIRO)) {
                    Scambi.add(v);
                    continue;
                }
                if (!Categoria(v).equalsIgnoreCase("TI")) continue;
                if (Causali != null && !Causali.contains(T(v[7]))) continue;
                boolean Entrata = !Funzioni.noData(v[11]) && Funzioni.noData(v[8]);
                boolean Uscita = !Funzioni.noData(v[8]) && Funzioni.noData(v[11]);
                if (Entrata == Uscita) continue;
                PerOp.computeIfAbsent(v[0].split("_")[0] + (Entrata ? "0" : "1"), k -> new ArrayList<>()).add(v);
            }
            Map<String, Posizione> Cor = new HashMap<>();
            Map<String, BigDecimal> Liq = new HashMap<>();
            Map<String, Integer> Ep = new HashMap<>();
            for (Map.Entry<String, List<String[]>> e : PerOp.entrySet()) {
                boolean Versamento = e.getKey().endsWith("0");
                TreeMap<String, BigDecimal> Q = new TreeMap<>();
                for (String[] v : e.getValue()) Q.merge(T(Versamento ? v[11] : v[8]), Abs(Versamento ? v[13] : v[10]), BigDecimal::add);
                String[] v0 = e.getValue().get(0);
                if (Q.size() != 2) {
                    Problemi.add(new Problema(v0[0], v0[1], SottoWallet, true, "Operazione della pool interna con " + Q.size()
                            + (Q.size() == 1 ? " moneta" : " monete") + ": non si attribuisce a una pool (servono due monete nello stesso secondo)"));
                    continue;
                }
                String Coppia = String.join("/", Q.keySet());
                String Id = "INT|" + Exchange + "|" + SottoWallet + "|" + Coppia;
                String Nome = T(v0[3]) + " " + T(v0[4]);
                Posizione p = Cor.get(Id);
                if (p == null || !p.Aperta) {
                    if (!Versamento) {
                        Problemi.add(new Problema(v0[0], v0[1], Coppia, false, "Ritiro dalla pool interna senza versamenti noti: manca l'importazione dei versamenti"));
                        continue;
                    }
                    int ep = Ep.merge(Id, 1, Integer::sum);
                    p = new Posizione(Tipo.INTERNA, Id, ep, Coppia, Nome, "", "");
                    p.Gruppo = Gruppo.apply(v0);
                    p.PrimoId = v0[0];
                    p.Apertura = v0[1];
                    Cor.put(Id, p);
                    Tutte.add(p);
                    Liq.put(Id, BigDecimal.ZERO);
                }
                p.Wallet.add(Wallet(v0));
                p.UltimoId = e.getValue().get(e.getValue().size() - 1)[0];
                Operazione op = new Operazione(v0[0], v0[1], Wallet(v0), Versamento && p.Operazioni.isEmpty() ? TipoOperazione.APERTURA
                        : Versamento ? TipoOperazione.VERSAMENTO : TipoOperazione.RITIRO);
                op.Posizione = p;
                p.Operazioni.add(op);
                p.PrezziUltimaOperazione.clear();
                for (String[] v : e.getValue()) {
                    op.Ids.add(v[0]);
                    PerRiga.put(v[0], p);
                    op.Valore = op.Valore.add(Abs(v[15]));
                    SenzaPrezzo(p, op, v);
                    //Versamento: la moneta entra nel sotto-wallet ([11]); ritiro: esce dal sotto-wallet ([8])
                    BigDecimal q = Abs(Versamento ? v[13] : v[10]);
                    Token t = Aggiungi(Versamento ? op.Dati : op.Ricevuti, v, !Versamento, q);
                    Aggiungi(Versamento ? p.TokenVersati : p.TokenRitirati, v, !Versamento, q);
                    Aggiungi(p.Residuo, v, !Versamento, Versamento ? q : q.negate());
                    Prezzo(p, t, v);
                }
                BigDecimal[] ab = Q.values().toArray(new BigDecimal[0]);
                BigDecimal L = ab[0].multiply(ab[1], MC).sqrt(MC);
                if (Versamento) {
                    p.Versato = p.Versato.add(op.Valore);
                    Liq.merge(Id, L, BigDecimal::add);
                } else {
                    p.Ritirato = p.Ritirato.add(op.Valore);
                    BigDecimal Prima = Liq.getOrDefault(Id, BigDecimal.ZERO);
                    if (Prima.signum() > 0 && L.compareTo(Prima.multiply(TOLLERANZA_CHIUSURA_INTERNA)) >= 0) {
                        Liq.put(Id, BigDecimal.ZERO);
                        p.Aperta = false;
                        p.Chiusura = op.Data;
                        p.IdChiusura = op.Id;
                        op.Tipo = TipoOperazione.CHIUSURA;
                    } else {
                        Liq.put(Id, Prima.subtract(L).max(BigDecimal.ZERO));
                    }
                }
            }
            //Gli scambi scritti a fine importazione: plusvalenza e monete scambiate dalla pool, nella posizione della coppia
            for (String[] v : Scambi) {
                String k = Derivati.Dati(v).get(PoolInterne.CHIAVE_RITIRO);
                String Coppia = k == null || !k.contains("@") ? "" : k.substring(0, k.indexOf('@'));
                //Lo scambio è nello stesso secondo del ritiro e ordinato prima di lui: cade dentro la posizione anche se il ritiro la chiude
                Posizione p = null;
                for (Posizione x : Tutte) {
                    if (x.Tipo == Tipo.INTERNA && x.Identita.equals("INT|" + Exchange + "|" + SottoWallet + "|" + Coppia)
                            && x.PrimoId.compareToIgnoreCase(v[0]) <= 0 && (x.Aperta || x.UltimoId.compareToIgnoreCase(v[0]) >= 0)) p = x;
                }
                if (p == null) continue;
                Operazione op = new Operazione(v[0], v[1], Wallet(v), TipoOperazione.SCAMBIO_POOL);
                op.Posizione = p;
                op.Ids.add(v[0]);
                Aggiungi(op.Dati, v, true, Abs(v[10]));
                Aggiungi(op.Ricevuti, v, false, Abs(v[13]));
                op.Valore = Abs(v[15]);
                BigDecimal pl = Num(v[19]);
                if (pl != null) {
                    op.Plusvalenza = pl;
                    p.Plusvalenze = p.Plusvalenze.add(pl);
                }
                Aggiungi(p.Residuo, v, true, Abs(v[10]).negate());
                Aggiungi(p.Residuo, v, false, Abs(v[13]));
                op.Note = "Scambio scritto dal programma al ritiro: la differenza fra le monete versate e quelle ritirate";
                p.Operazioni.add(op);
                p.Operazioni.sort((a, b) -> a.Id.compareToIgnoreCase(b.Id));
                PerRiga.put(v[0], p);
            }
        }

        /** Le commissioni raccolte dalle posizioni NFT: collegate con [20], poi per transazione, poi per pool e wallet. */
        void Commissioni() {
            for (String[] v : Reward) {
                Posizione p = null;
                for (String c : T(v[20]).split(",")) {
                    Posizione x = PerRiga.get(c.trim());
                    if (x != null) {
                        p = x;
                        break;
                    }
                }
                if (p == null && !Funzioni.noData(v[24])) {
                    Set<Posizione> s = PerTransazione.get(Tx(v));
                    if (s != null && s.size() == 1) p = s.iterator().next();
                }
                if (p == null && !T(v[30]).isEmpty()) {
                    String k = T(v[30]).toLowerCase(Locale.ROOT) + "|" + T(v[3]);
                    List<Posizione> Candidate = new ArrayList<>();
                    for (Posizione x : Tutte) {
                        if (x.Pool.contains(k) && x.PrimoId.compareToIgnoreCase(v[0]) <= 0 && (x.Aperta || x.UltimoId.compareToIgnoreCase(v[0]) >= 0)) Candidate.add(x);
                    }
                    if (Candidate.size() == 1) p = Candidate.get(0);
                }
                if (p == null) {
                    Problemi.add(new Problema(v[0], v[1], T(v[11]), true,
                            "Commissioni della pool che non si sanno attribuire a una posizione: più posizioni sulla stessa pool, o nessuna"));
                    continue;
                }
                Operazione op = Op(p, v, TipoOperazione.COMMISSIONI, "C");
                Aggiungi(op.Ricevuti, v, false, Abs(v[13]));
                Aggiungi(p.TokenCommissioni, v, false, Abs(v[13]));
                if (!Funzioni.noData(v[24])) p.TxConCommissioni.add(Tx(v));
                op.Valore = op.Valore.add(Abs(v[15]));
                p.Commissioni = p.Commissioni.add(Abs(v[15]));
                SenzaPrezzo(p, op, v);
                PerRiga.put(v[0], p);
                p.Operazioni.sort((a, b) -> a.Id.compareToIgnoreCase(b.Id));
            }
        }

        /** Le commissioni di rete delle transazioni della posizione, ciascuna una volta sola (alla prima posizione che la tocca). */
        void CostiDiRete() {
            Set<String> Usate = new HashSet<>();
            for (Posizione p : Tutte) {
                for (String tx : p.Transazioni) {
                    List<String[]> l = CommissioniRete.get(tx);
                    if (l == null) continue;
                    for (String[] v : l) if (Usate.add(v[0])) p.CostiRete = p.CostiRete.add(Abs(v[15]));
                }
            }
        }

        /**
         * Depositi e prelievi da classificare sulla pool ({@code [30]}) di una posizione NFT aperta dello stesso wallet: un ritiro, un
         * versamento o una raccolta che l'importazione non ha riconosciuto.
         */
        void DaClassificare() {
            Map<String, List<Posizione>> PerPool = new HashMap<>();
            for (Posizione p : Tutte) if (p.Tipo == Tipo.NFT) for (String k : p.Pool) PerPool.computeIfAbsent(k, x -> new ArrayList<>()).add(p);
            if (PerPool.isEmpty()) return;
            for (String[] v : Righe.values()) {
                String cat = Categoria(v);
                if (!(cat.equalsIgnoreCase("DC") || cat.equalsIgnoreCase("PC")) || !T(v[18]).isEmpty() || !T(v[20]).isEmpty() || Commissione(v)) continue;
                if (PerRiga.containsKey(v[0])) continue;
                List<Posizione> l = PerPool.get(T(v[30]).toLowerCase(Locale.ROOT) + "|" + T(v[3]));
                if (l == null) continue;
                for (Posizione p : l) {
                    if (p.PrimoId.compareToIgnoreCase(v[0]) < 0 && (p.Aperta || p.UltimoId.compareToIgnoreCase(v[0]) >= 0)) {
                        Problemi.add(new Problema(v[0], v[1], NomePosizione(p), false, cat.equalsIgnoreCase("DC")
                                ? "Deposito da classificare sulla pool di una posizione aperta: un ritiro o una raccolta di commissioni (Ritiro da posizione di liquidità)"
                                : "Prelievo da classificare sulla pool di una posizione aperta: un versamento nella posizione (Versamento in posizione di liquidità)"));
                        break;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------ dettaglio della riga scelta

    /**
     * Una riga del dettaglio sotto le tabelle della scheda: un campo (etichetta, valore e una nota breve sotto il valore), il titolo di
     * una parte della colonna o una frase. Valore e nota hanno una frase per riga ({@code \n} fra le frasi).
     */
    record RigaDettaglio(TipoDettaglio Tipo, String Etichetta, String Valore, String Nota) {
        static RigaDettaglio Campo(String Etichetta, String Valore) {
            return new RigaDettaglio(TipoDettaglio.CAMPO, Etichetta, Valore, "");
        }

        static RigaDettaglio Campo(String Etichetta, String Valore, String Nota) {
            return new RigaDettaglio(TipoDettaglio.CAMPO, Etichetta, Valore, Nota == null ? "" : Nota);
        }

        static RigaDettaglio Sezione(String t) {
            return new RigaDettaglio(TipoDettaglio.SEZIONE, "", t, "");
        }
    }

    enum TipoDettaglio {
        SEZIONE, CAMPO
    }

    /** Il dettaglio di una riga, in due colonne: a sinistra i dati, a destra il calcolo (o lo stato del capitale per un prestito). */
    record Dettaglio(String Titolo, List<RigaDettaglio> Sinistra, String TitoloDestra, List<RigaDettaglio> Destra) {
    }

    // ------------------------------------------------------------------------------------------------------ valutazione

    /** Il valore in euro di una moneta a un istante, {@code null} se non c'è un prezzo. */
    @FunctionalInterface
    interface Prezzatore {
        BigDecimal Valore(Moneta m, long Istante);
    }

    /** La strada normale dei prezzi: il personalizzato vince, poi la cache e le fonti (può usare la rete). */
    static final Prezzatore PREZZI = (m, ist) -> {
        String s = Prezzi.DammiPrezzoTransazione(m, null, ist, null, false, 15, m.Rete, "");
        return s == null || !Funzioni.isNumeric(s, false) ? null : new BigDecimal(s);
    };

    /** Il testo con cui {@link #Valuta} elenca le monete senza prezzo: lo riusa {@link #ValutaAdesso} per dire quali non hanno un prezzo di adesso. */
    private static final String SENZA_PREZZO_ALLA_DATA = "Senza prezzo alla data: ";

    /**
     * Le monete da valutare delle posizioni <b>aperte</b>: il token della posizione e tutti i token versati, ritirati, delle commissioni e
     * quelli ancora nel sotto-wallet (le pool interne). Servono a scaricare in un colpo solo i prezzi di adesso ({@link PrezziIstantanei#Ottieni}).
     */
    static List<Moneta> MoneteDelleAperte(Collection<Posizione> posizioni) {
        Map<String, Moneta> monete = new LinkedHashMap<>();
        for (Posizione p : posizioni) {
            if (!p.Aperta) continue;
            if (p.Tipo != Tipo.INTERNA) {
                Token t = new Token(p.Token, p.Tipo == Tipo.NFT ? "NFT" : "Crypto", p.Address, p.Rete);
                monete.putIfAbsent(t.Chiave(), t.Moneta(BigDecimal.ONE));
            }
            for (Map<String, Token> m : List.of(p.TokenVersati, p.TokenRitirati, p.TokenCommissioni, p.Residuo)) {
                for (Token t : m.values()) monete.putIfAbsent(t.Chiave(), t.Moneta(BigDecimal.ONE));
            }
        }
        return new ArrayList<>(monete.values());
    }

    /**
     * I prezzi di adesso, <b>solo quelli</b>: per una moneta il prezzo personalizzato, l'euro, l'E-Money in euro, il cambio del dollaro o
     * il prezzo di adesso dell'istantanea, mai un prezzo di mercato già salvato. {@code null} se la moneta non ne ha uno (un NFT di
     * posizione, un token LP senza spot): in quel caso {@link #ValutaAdesso} valuta la posizione per intero sulla strada normale.
     */
    static Prezzatore PrezziDiAdesso(PrezziIstantanei.Istantanea istantanea, long marcatore) {
        return (m, ist) -> {
            //Solo l'istante di adesso: un istante passato resta storico (non si mescolano)
            if (ist < marcatore || m.Tipo != null && m.Tipo.trim().equalsIgnoreCase("NFT")) return null;
            //Senza rete: lo spot e' gia' scaricato, e un prezzo che non c'e' non si cerca in giro
            Prezzi.InfoPrezzo ip = Funzioni.SenzaRete(() -> PrezziIstantanei.Con(istantanea, marcatore,
                    () -> Prezzi.DammiPrezzoInfoTransazione(m, null, marcatore, m.Rete, "")));
            if (ip == null || !PrezziIstantanei.FonteDiAdesso(ip.Fonte)) return null;
            if (ip.prezzoQta != null) return ip.prezzoQta.abs();
            if (ip.prezzoUnitario == null || ip.Qta == null) return null;
            return ip.prezzoUnitario.multiply(ip.Qta).abs();
        };
    }

    /**
     * Valuta la posizione: se è <b>aperta</b> e c'è un'istantanea, tutti i suoi valori (attuale, tenuti, ritirati, commissioni) con i prezzi di
     * adesso, altrimenti, se anche una sola moneta non ha un prezzo di adesso, <b>tutta</b> la posizione sulla strada normale ({@code normale}),
     * dicendolo in {@link Posizione#PrezziUsati}: i due insiemi di prezzi non si mescolano mai in una stessa posizione. Le chiuse restano
     * valutate alla chiusura.
     */
    static void ValutaAdesso(Posizione p, Prezzatore normale, PrezziIstantanei.Istantanea istantanea, long marcatore, long Adesso) {
        p.PrezziUsati = "";
        if (!p.Aperta || istantanea == null) {
            Valuta(p, normale, Adesso);
            return;
        }
        Valuta(p, PrezziDiAdesso(istantanea, marcatore), Adesso);
        if (p.NotaValutazione.isEmpty()) {
            p.PrezziUsati = "Prezzi di adesso, alle " + istantanea.Ora() + ".";
            return;
        }
        String senza = p.NotaValutazione.startsWith(SENZA_PREZZO_ALLA_DATA) ? p.NotaValutazione.substring(SENZA_PREZZO_ALLA_DATA.length()) : p.NotaValutazione;
        Valuta(p, normale, Adesso);
        p.PrezziUsati = "Senza un prezzo di adesso per " + senza + ": tutta la posizione è valutata con l'ultimo prezzo salvato.";
    }

    /**
     * Orca, posizioni già in archivio: le commissioni raccolte dalla posizione sono dentro l'importo ritirato, perché l'importazione
     * vedeva solo il saldo del wallet. Si leggono dalla blockchain ({@link CommissioniOrca}) e si <b>spostano a video</b> da
     * <i>Ritirato</i> a <i>Commissioni</i>: nessun movimento cambia, il risultato economico e il confronto col tenere restano gli
     * stessi (cambia solo come si dividono). Le transazioni importate da quando il programma divide le commissioni
     * ({@link PosizioniLiquidita#ClassificaOrca}) le hanno già in righe proprie e non si toccano: mai le due cose sulla stessa transazione.
     * Da chiamare <b>prima</b> di {@link #Valuta}, in sottofondo (legge la rete), una volta per posizione.
     *
     * @param Lettura le commissioni di una transazione dalla firma, {@code null} se non si leggono ({@link CommissioniOrca#DaFirma})
     */
    static void CommissioniOrcaDaCatena(Posizione p, Function<String, List<CommissioniOrca.Commissione>> Lettura) {
        if (p.Tipo != Tipo.NFT || p.CommissioniLetteFatto || p.FirmeSolana.isEmpty()) return;
        p.CommissioniLetteFatto = true;
        int NonLette = 0, Saltate = 0;
        for (String Firma : p.FirmeSolana) {
            String Chiave = Firma.toLowerCase(Locale.ROOT);
            boolean Gia = false;
            for (String t : p.TxConCommissioni) if (t.startsWith(Chiave + "|")) Gia = true;
            if (Gia) continue;
            List<CommissioniOrca.Commissione> Fee = Lettura.apply(Firma);
            if (Fee == null) {
                NonLette++;
                continue;
            }
            for (CommissioniOrca.Commissione f : Fee) {
                if (!f.nft().equals(p.Address)) continue;
                Token T = null;
                for (Token x : p.TokenRitirati.values()) {
                    if (f.EOSol() ? x.Simbolo.equalsIgnoreCase("SOL") : x.Address.equals(f.mint())) T = x;
                }
                BigDecimal Qta = f.Qta();
                Map<String, BigDecimal> Prezzi = null;
                for (Map.Entry<String, Map<String, BigDecimal>> e : p.PrezziPerTx.entrySet()) if (e.getKey().startsWith(Chiave + "|")) Prezzi = e.getValue();
                BigDecimal U = T == null ? null : Prezzi != null && Prezzi.get(T.Chiave()) != null ? Prezzi.get(T.Chiave()) : p.PrezziUltimaOperazione.get(T.Chiave());
                //Non torna con i movimenti (quantità più grande di quella ritirata, token o prezzo che mancano): niente, e lo si dice
                if (T == null || U == null || Qta.compareTo(T.Qta) > 0) {
                    Saltate++;
                    continue;
                }
                BigDecimal Valore = U.multiply(Qta, MC);
                T.Qta = T.Qta.subtract(Qta);
                final Token Ritirato = T;
                Token C = p.TokenCommissioni.computeIfAbsent(T.Chiave(), k -> new Token(Ritirato.Simbolo, Ritirato.Tipo, Ritirato.Address, Ritirato.Rete));
                C.Qta = C.Qta.add(Qta);
                p.Ritirato = p.Ritirato.subtract(Valore);
                p.Commissioni = p.Commissioni.add(Valore);
                p.CommissioniLette = p.CommissioniLette.add(Valore);
            }
        }
        StringBuilder N = new StringBuilder();
        if (NonLette > 0) N.append(NonLette).append(NonLette == 1 ? " transazione non si è potuta leggere" : " transazioni non si sono potute leggere")
                .append(" (serve la chiave Helius e la rete): le sue commissioni restano dentro il ritirato.");
        if (Saltate > 0) N.append(N.length() > 0 ? "\n" : "").append("Commissioni lette che non tornano con i movimenti della posizione: restano dentro il ritirato.");
        p.NotaCommissioniLette = N.toString();
    }

    /**
     * Valore attuale (se aperta) e confronto col tenere alla data di fine: la chiusura, o {@code Adesso} se aperta. I prezzi a quella
     * data vengono prima dalle righe dell'ultima operazione (la chiusura li ha già), poi dal prezzatore.
     */
    static void Valuta(Posizione p, Prezzatore P, long Adesso) {
        long Fine = p.Aperta ? Adesso : FunzioniDate.ConvertiDataIDinLong(p.IdChiusura.split("_")[0]);
        p.DataFine = p.Aperta ? "oggi" : p.Chiusura;
        List<String> Mancanti = new ArrayList<>();
        if (p.Aperta) {
            if (p.Tipo == Tipo.INTERNA) {
                p.ValoreAttuale = Somma(p.Residuo, p, P, Fine, Mancanti, true);
            } else {
                Token t = new Token(p.Token, p.Tipo == Tipo.NFT ? "NFT" : "Crypto", p.Address, p.Rete);
                p.ValoreAttuale = p.Quantita.signum() <= 0 ? BigDecimal.ZERO : P.Valore(t.Moneta(p.Quantita), Fine);
                if (p.ValoreAttuale == null) Mancanti.add(p.Token);
            }
        }
        p.ValoreTenuti = Somma(p.TokenVersati, p, P, Fine, Mancanti, false);
        p.ValoreRitiratiFine = Somma(p.TokenRitirati, p, P, Fine, Mancanti, false);
        p.ValoreCommissioniFine = Somma(p.TokenCommissioni, p, P, Fine, Mancanti, false);
        p.NotaValutazione = Mancanti.isEmpty() ? "" : SENZA_PREZZO_ALLA_DATA + String.join(", ", new LinkedHashSet<>(Mancanti));
        p.Valutata = true;
    }

    private static BigDecimal Somma(Map<String, Token> m, Posizione p, Prezzatore P, long Fine, List<String> Mancanti, boolean SoloPositivi) {
        BigDecimal Tot = BigDecimal.ZERO;
        boolean Manca = false;
        for (Token t : m.values()) {
            if (t.Qta.signum() == 0 || (SoloPositivi && t.Qta.signum() < 0)) continue;
            BigDecimal U = p.PrezziUltimaOperazione.get(t.Chiave());
            BigDecimal V = U != null && !p.Aperta ? U.multiply(t.Qta.abs(), MC) : t.Tipo != null && t.Tipo.equalsIgnoreCase("FIAT")
                    && t.Simbolo.equalsIgnoreCase("EUR") ? t.Qta.abs() : P.Valore(t.Moneta(t.Qta), Fine);
            if (V == null) {
                Manca = true;
                Mancanti.add(t.Simbolo);
            } else {
                Tot = Tot.add(V);
            }
        }
        return Manca ? null : Tot;
    }

    // ------------------------------------------------------------------------------------------------------ dettaglio

    static Dettaglio DettaglioPosizione(Posizione p) {
        List<RigaDettaglio> S = new ArrayList<>(), D = new ArrayList<>();
        S.add(RigaDettaglio.Campo("Tipo", p.Tipo.Testo, p.Riconoscimento.isEmpty() ? "" : "Riconosciuto da: " + p.Riconoscimento));
        S.add(RigaDettaglio.Campo("Token della posizione", p.Token, p.NomeEsteso));
        if (!p.Rete.isEmpty()) S.add(RigaDettaglio.Campo("Rete", p.Rete));
        S.add(RigaDettaglio.Campo("Wallet", String.join(", ", p.Wallet), "Gruppo " + p.Gruppo));
        S.add(RigaDettaglio.Campo("Aperta il", p.Apertura));
        S.add(RigaDettaglio.Campo("Stato", p.Aperta ? "Aperta" : "Chiusa il " + p.Chiusura,
                p.Tipo == Tipo.INTERNA ? "" : "Quantità nei libri: " + Q(p.Quantita)));
        S.add(RigaDettaglio.Campo("Operazioni", String.valueOf(p.Operazioni.size())));
        S.add(RigaDettaglio.Sezione("Token"));
        S.add(RigaDettaglio.Campo("Versati", Testo(p.TokenVersati).isEmpty() ? "nessuno" : Testo(p.TokenVersati)));
        S.add(RigaDettaglio.Campo("Ritirati", Testo(p.TokenRitirati).isEmpty() ? "nessuno" : Testo(p.TokenRitirati)));
        if (!p.TokenCommissioni.isEmpty()) S.add(RigaDettaglio.Campo("Commissioni incassate", Testo(p.TokenCommissioni)));

        D.add(RigaDettaglio.Campo("Versato", E(p.Versato), "Valore dei token versati quando sono entrati nella posizione"));
        D.add(RigaDettaglio.Campo("Ritirato", E(p.Ritirato), "Valore dei token ritirati quando sono usciti"));
        D.add(RigaDettaglio.Campo("Commissioni della pool", E(p.Commissioni), "Valore delle commissioni raccolte quando sono arrivate"));
        D.add(RigaDettaglio.Campo("Costi di rete", E(p.CostiRete), "Commissioni pagate alla rete nelle transazioni della posizione"));
        if (p.CommissioniLette.signum() > 0) {
            D.add(RigaDettaglio.Campo("Commissioni lette dalla blockchain", E(p.CommissioniLette),
                    "Alla chiusura Orca restituisce capitale e commissioni insieme e i movimenti importati hanno una quantità sola per token.\n"
                    + "Qui le commissioni sono separate leggendo la transazione, solo a video: nei movimenti sono ancora dentro il ritirato.\n"
                    + "Il risultato economico non cambia, cambia come si divide"));
        }
        if (!p.NotaCommissioniLette.isEmpty()) D.add(RigaDettaglio.Campo("", "", p.NotaCommissioniLette));
        if (p.Ricompense.signum() != 0) {
            D.add(RigaDettaglio.Campo("Ricompense nel token della pool", E(p.Ricompense),
                    "Token della pool ricevuti senza versare niente: il loro valore è già nel ritirato quando escono"));
        }
        if (p.Aperta) {
            D.add(RigaDettaglio.Campo("Valore attuale", p.Valutata ? ND(p.ValoreAttuale) : "in calcolo", p.Tipo == Tipo.INTERNA
                    ? "Stima: le monete versate e non ritirate, senza gli scambi che la pool ha fatto nel frattempo" : "Valore di oggi del token della posizione"));
        }
        BigDecimal r = p.Risultato();
        D.add(RigaDettaglio.Campo("Risultato economico", r == null ? (p.Valutata ? "n.d." : "in calcolo") : E(r),
                "Ritirato più commissioni" + (p.Aperta ? " più valore attuale" : "") + ", meno versato e costi di rete"));
        D.add(RigaDettaglio.Sezione("Confronto col tenere fermi i token, alla data " + (p.Aperta ? "di oggi" : "della chiusura")));
        D.add(RigaDettaglio.Campo("Se tenuti fermi", p.Valutata ? ND(p.ValoreTenuti) : "in calcolo", "Valore alla data dei token versati"));
        D.add(RigaDettaglio.Campo("Ritirati, alla data", p.Valutata ? ND(p.ValoreRitiratiFine) : "in calcolo",
                "Valore alla data dei token ritirati" + (p.Aperta ? ", a cui si aggiunge il valore attuale" : "")));
        D.add(RigaDettaglio.Campo("Pool contro tenere fermi", p.Valutata ? ND(p.PoolControTenere()) : "in calcolo",
                "Ritirati" + (p.Aperta ? " più valore attuale" : "") + " meno tenuti fermi: quanto la pool ha reso rispetto al tenere, senza le commissioni raccolte a parte.\n"
                + "Positivo se la pool ha reso più dei token fermi. Dentro ci sono i rendimenti dei vault e le commissioni già nel token LP, e conta anche l'uscita con token diversi da quelli versati: non è la perdita impermanente"));
        D.add(RigaDettaglio.Campo("Rispetto al tenere", p.Valutata ? ND(p.RispettoAlTenere()) : "in calcolo",
                "Pool contro tenere fermi più le commissioni raccolte a parte, valutate alla stessa data"));
        if (!p.PrezziUsati.isEmpty()) D.add(RigaDettaglio.Campo("Prezzi usati", "", p.PrezziUsati));
        if (!p.NotaValutazione.isEmpty()) D.add(RigaDettaglio.Campo("", "", p.NotaValutazione));
        D.add(RigaDettaglio.Sezione("Fiscale"));
        D.add(RigaDettaglio.Campo("Plusvalenze fiscali", E(p.Plusvalenze),
                "Somma delle plusvalenze scritte dal calcolo sulle righe della posizione.\nÈ un dato a parte: non si somma al risultato economico."));
        if (p.ValoriMancanti) D.add(RigaDettaglio.Campo("", "", "Alcune righe della posizione non hanno un prezzo: i totali le contano a zero."));
        return new Dettaglio(p.Nome + " · " + p.Tipo.Testo + (p.Aperta ? " aperta" : " chiusa"), S, "Calcolo", D);
    }

    static Dettaglio DettaglioOperazione(Operazione o) {
        List<RigaDettaglio> S = new ArrayList<>(), D = new ArrayList<>();
        S.add(RigaDettaglio.Campo("Data", o.Data));
        S.add(RigaDettaglio.Campo("Operazione", o.Tipo.Testo));
        S.add(RigaDettaglio.Campo("Posizione", o.Posizione.Nome, o.Posizione.Tipo.Testo));
        S.add(RigaDettaglio.Campo("Wallet", o.Wallet));
        S.add(RigaDettaglio.Campo("Righe", String.valueOf(o.Ids.size()), "Le righe della stessa transazione sono unite"));
        if (!o.TestoDati().isEmpty()) S.add(RigaDettaglio.Campo("Dati", o.TestoDati()));
        if (!o.TestoRicevuti().isEmpty()) S.add(RigaDettaglio.Campo("Ricevuti", o.TestoRicevuti()));
        D.add(RigaDettaglio.Campo("Valore", E(o.Valore), switch (o.Tipo) {
            case APERTURA, VERSAMENTO, ENTRATA -> "Conta nel versato della posizione";
            case RITIRO, CHIUSURA, USCITA -> "Conta nel ritirato della posizione";
            case COMMISSIONI -> "Conta nelle commissioni della pool";
            case RICOMPENSA -> "Non conta nel versato: il token è arrivato senza versare niente";
            case SCAMBIO_POOL -> "Scambio fra le monete della pool, non è un versamento né un ritiro";
        }));
        D.add(RigaDettaglio.Campo("Plusvalenza fiscale", E(o.Plusvalenza), "Scritta dal calcolo delle plusvalenze sulle righe"));
        if (o.SenzaPrezzo) D.add(RigaDettaglio.Campo("", "", "Una riga dell'operazione non ha un prezzo."));
        if (!o.Note.isEmpty()) D.add(RigaDettaglio.Campo("Nota", o.Note));
        return new Dettaglio(o.Tipo.Testo + " del " + o.Data, S, "Valori", D);
    }

    static Dettaglio DettaglioProblema(Problema x) {
        List<RigaDettaglio> S = new ArrayList<>(), D = new ArrayList<>();
        S.add(RigaDettaglio.Campo("Data", x.Data()));
        S.add(RigaDettaglio.Campo("Pool o token", x.Pool()));
        S.add(RigaDettaglio.Campo("Gravità", x.Avviso() ? "Avviso" : "Da correggere"));
        D.add(RigaDettaglio.Campo("Problema", x.Testo(), x.Avviso() ? "La sezione ha comunque contato la riga" : "La sezione non può contare la riga in modo esatto"));
        return new Dettaglio("Problema del " + x.Data(), S, "Cosa non torna", D);
    }

    // ------------------------------------------------------------------------------------------------------ utilità

    /** Il nome della posizione: la coppia dei token versati, o il token se non ne ha. */
    static String NomePosizione(Posizione p) {
        if (p.Tipo == Tipo.INTERNA) return p.Token;
        Set<String> s = new LinkedHashSet<>();
        for (Token t : p.TokenVersati.values()) s.add(TokenPool.SimboloBase(t.Simbolo));
        if (s.isEmpty()) for (Token t : p.TokenRitirati.values()) s.add(TokenPool.SimboloBase(t.Simbolo));
        String Base = p.Tipo == Tipo.NFT ? "" : TokenPool.SimboloBase(p.Token);
        if (s.isEmpty() || s.size() > 4) return p.Tipo == Tipo.NFT ? p.Token : Base;
        return String.join("/", s) + (Base.isEmpty() ? "" : " (" + Base + ")");
    }

    private static Token Aggiungi(Map<String, Token> m, String[] v, boolean uscita, BigDecimal q) {
        Token t = new Token(T(uscita ? v[8] : v[11]), uscita ? v[9] : v[12], uscita ? v[26] : v[28], Rete(v));
        Token e = m.computeIfAbsent(t.Chiave(), k -> t);
        e.Qta = e.Qta.add(q);
        return e;
    }

    /** Annota il prezzo unitario della moneta ricevuta nella riga (per il confronto col tenere alla chiusura). */
    private static void Prezzo(Posizione p, Token t, String[] v) {
        BigDecimal val = Abs(v[15]), q = Funzioni.noData(v[11]) ? Abs(v[10]) : Abs(v[13]);
        if (!"SI".equalsIgnoreCase(T(v[32])) || q.signum() == 0) return;
        p.PrezziUltimaOperazione.put(t.Chiave(), val.divide(q, MC));
        p.PrezziPerTx.computeIfAbsent(Tx(v), k -> new HashMap<>()).put(t.Chiave(), val.divide(q, MC));
    }

    private static void SenzaPrezzo(Posizione p, Operazione op, String[] v) {
        if (!"SI".equalsIgnoreCase(T(v[32])) && Abs(v[15]).signum() == 0) {
            p.ValoriMancanti = true;
            op.SenzaPrezzo = true;
        }
    }

    private static boolean Ricompensa(String[] v) {
        String c5 = T(v[5]).toUpperCase(Locale.ROOT), c18 = T(v[18]).toUpperCase(Locale.ROOT);
        return c5.contains("REWARD") || c5.contains("AIRDROP") || c18.startsWith("DAI");
    }

    static String Testo(Map<String, Token> m) {
        StringBuilder sb = new StringBuilder();
        for (Token t : m.values()) {
            if (t.Qta.signum() == 0) continue;
            if (sb.length() > 0) sb.append(" + ");
            sb.append(Q(t.Qta)).append(' ').append(t.Simbolo);
        }
        return sb.toString();
    }

    private static String Categoria(String[] v) {
        String[] p = v[0].split("_");
        return p[p.length - 1];
    }

    private static boolean Commissione(String[] v) {
        return Categoria(v).equalsIgnoreCase("CM") || MovimentiCrypto.IsCampo5Commissione(v[5]);
    }

    private static String Tx(String[] v) {
        return T(v[24]).toLowerCase(Locale.ROOT) + "|" + T(v[3]);
    }

    private static String Wallet(String[] v) {
        String w = T(v[3]), s = T(v[4]);
        return s.isEmpty() || s.equalsIgnoreCase("Principale") ? w : w + " (" + s + ")";
    }

    /** La rete della riga senza toccarla: {@code [34]}, o dall'ID dei movimenti DeFi. */
    static String Rete(String[] v) {
        if (!T(v[34]).isEmpty()) return T(v[34]);
        String[] p = v[0].split("_");
        if (p.length > 1) {
            String[] d = p[1].split("\\.");
            if ((d.length == 4 || d.length == 5) && d[0].toUpperCase(Locale.ROOT).endsWith("BC")) return d[1];
            //Movimenti a mano su un wallet DeFi: "0x… (ARB)"
            int a = p[1].lastIndexOf('('), c = p[1].lastIndexOf(')');
            if (a >= 0 && c > a + 1) return p[1].substring(a + 1, c).trim();
        }
        return "";
    }

    private static String Data(String Id, Map<String, String[]> m) {
        String[] v = Id == null ? null : m.get(Id);
        return v == null ? "" : v[1];
    }

    static String T(String s) {
        return s == null ? "" : s.trim();
    }

    static BigDecimal Num(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal Abs(String s) {
        BigDecimal b = Num(s);
        return b == null ? BigDecimal.ZERO : b.abs();
    }

    static String Q(BigDecimal b) {
        if (b == null) return "";
        BigDecimal x = b.abs().compareTo(BigDecimal.ONE) >= 0 ? b.setScale(8, RoundingMode.HALF_UP) : b.round(new MathContext(8, RoundingMode.HALF_UP));
        return x.stripTrailingZeros().toPlainString();
    }

    static String E(BigDecimal b) {
        return b == null ? "" : b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    static String ND(BigDecimal b) {
        return b == null ? "n.d." : E(b);
    }
}
