package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Classificazione automatica del giro AAVE v3 (piano {@code nocommit/Documentazione/Analisi_AAVE_Automazione.md}, decisioni
 * dell'utente del 03/12/2026): il token di debito è il registro dei prestiti ({@link Prestiti}), gli interessi degli aToken
 * diventano reward.
 * <p>
 * Si lavora per transazione (stesso hash {@code [24]}, stesso wallet {@code [3]}), tutta o niente ({@code Esito.atomico}), solo
 * su forme riconosciute per intero: il resto resta com'è. Solo AAVE v3: lì gli importi dei trasferimenti di aToken e token di
 * debito sono già al netto degli interessi (conio = importo + interessi maturati, burn = importo − interessi) e la somma delle
 * righe è il saldo vero. In v2 gli importi sono esatti e gli interessi invisibili: quelle righe restano come oggi. Le transazioni
 * con una data in un anno che ha una dichiarazione definitiva non si toccano.
 * <p>
 * Ogni transazione toccata conserva le sue righe com'erano ({@link #CHIAVE_ORIGINALI}, nel campo dati della prima riga) e le
 * righe nuove sono collegate fra loro in {@code [20]}: annullare la classificazione di una qualunque ({@link #Ripristina}) le
 * rimette tutte com'erano.
 * <p>
 * Forme (righe dell'importazione DeFi, commissioni escluse):
 * <ul>
 *   <li>borrow: DC fondi + conio → fondi {@code DAC - Prestito} con {@link Prestiti#CHIAVE_PRESTITO_DEBITO}, conio meno fondi =
 *       interessi capitalizzati ({@link Prestiti#CHIAVE_DEBITO_INTERESSE})</li>
 *   <li>repay, repayWithATokens: PC pagamento + burn → {@code PCO - Restituzione prestito} con il debito bruciato</li>
 *   <li>liquidazione: PC aToken + burn in una transazione non dell'utente ({@code [7]} vuoto) → {@code PCO - Liquidazione}</li>
 *   <li>repay con interessi maggiori del pagato: SC pagamento → token di debito (scritto così dall'importazione) → restituzione
 *       senza debito bruciato più conio di soli interessi</li>
 *   <li>swapDebt: SC token di debito A → token di debito B, anche diviso in più righe con residui → burn di A e
 *       {@link Prestiti#CAMPO18_RINNOVO} di B (il prestito nuovo eredita il valore), residui {@code DAC - Prestito} di B senza
 *       quantità (decisione D-A3)</li>
 *   <li>rimborso col collaterale fatto da un bot: SC aToken → residuo del sottostante + burn → SC per la sola quantità del residuo
 *       e restituzione per il resto</li>
 *   <li>interessi degli aToken (decisioni D-A2 e D-A4): reward prima della riga, quantità della riga corretta dello stesso
 *       interesse. Dagli eventi letti sul nodo ({@link #CHIAVE_INTERESSE_ATOKEN}, {@link AaveInteressi}) per ogni riga di
 *       aToken, altrimenti dalla differenza di quantità di supply e withdraw (1:1 col sottostante)</li>
 * </ul>
 */
final class AaveAutomatico {

    private AaveAutomatico() {
    }

    /** Righe originali della transazione (codificate), sulla prima riga classificata: servono all'annullamento. */
    static final String CHIAVE_ORIGINALI = "aaveOriginali";
    /** Sulla riga di un aToken: interesse maturato letto dagli eventi Mint/Burn ({@link AaveInteressi}), 0 se nessuno. */
    static final String CHIAVE_INTERESSE_ATOKEN = "interesseAToken";
    /** Sulla riga del burn del token di debito: interesse maturato sul debito fino alla chiusura ({@link AaveInteressi}), 0 se nessuno. */
    static final String CHIAVE_INTERESSE_DEBITO = "interesseDebito";
    /** Campo 18 della reward degli interessi di un aToken. */
    static final String CAMPO18_REWARD = "DAI - Reward da Piattaforma Defi";
    /** Campo 5 della reward degli interessi di un aToken. */
    static final String CAMPO5_INTERESSI = "INTERESSI ATOKEN AAVE";

    /** Nome di un token di debito AAVE v3: «Aave Arbitrum Variable Debt USDCn» (v2 dice «variable debt bearing»). */
    private static final Pattern NOME_DEBITO_V3 = Pattern.compile("(?i)^aave \\S+ (variable|stable) debt \\S+$");
    /** Nome di un aToken AAVE v3: «Aave Arbitrum USDCn» (v2 «Aave interest bearing USDC», Polygon v2 «Aave Matic Market USDC»). */
    private static final Pattern NOME_ATOKEN_V3 = Pattern.compile("(?i)^aave \\S+ \\S+$");
    /** Metodi del Pool (e del gateway per ETH) che scambiano 1:1 sottostante e aToken. */
    private static final Set<String> METODI_UNO_A_UNO = Set.of("supply", "deposit", "supplywithpermit", "withdraw", "depositeth",
            "withdraweth");
    private static final MathContext MC = MathContext.DECIMAL128;

    /** Anni con una dichiarazione definitiva: le loro transazioni non si classificano. Sostituibile nei test. */
    static Supplier<Set<String>> AnniConDefinitiva = () -> Principale_Derivati.AnniConDefinitiva.get();

    /** Valore in euro di una quantità di una moneta a un istante, {@code null} se non si trova. Sostituibile nei test (rete). */
    interface Valutatore {
        BigDecimal Valore(String simbolo, String indirizzo, String rete, BigDecimal qta, long istante);
    }

    static Valutatore Prezzo = (simbolo, indirizzo, rete, qta, istante) -> {
        Moneta m = new Moneta();
        m.Moneta = simbolo;
        m.MonetaAddress = indirizzo;
        m.Qta = qta.toPlainString();
        m.Tipo = "Crypto";
        BigDecimal b = Numero(Prezzi.DammiPrezzoTransazione(m, null, istante, "0", true, 2, rete, ""));
        return b.signum() > 0 ? b : null;
    };

    /** @return vero per un token di debito AAVE v3 */
    static boolean IsDebitoV3(String simbolo, String nome) {
        return Principale_DepositiPrelievi.IsTokenDebitoAave(simbolo, nome) && NOME_DEBITO_V3.matcher(nome.trim()).matches();
    }

    /** @return vero per un aToken AAVE v3 */
    static boolean IsATokenV3(String simbolo, String nome) {
        if (simbolo == null || nome == null) return false;
        String s = simbolo.trim(), n = nome.trim();
        return s.length() > 1 && s.charAt(0) == 'a' && !n.toLowerCase(Locale.ROOT).contains("debt") && NOME_ATOKEN_V3.matcher(n).matches();
    }

    /** Risultato di una passata. */
    static final class Esito {
        /** Transazioni classificate. */
        int Transazioni;
        /** Righe della mappa dopo la classificazione, nelle transazioni toccate. */
        int Righe;
        /** Transazioni AAVE lasciate perché in un anno con una dichiarazione definitiva. */
        int InAnniDichiarati;
    }

    // ------------------------------------------------------------------------------------------------------ letture di riga

    static boolean Debito(String[] v, boolean uscita) {
        return uscita ? IsDebitoV3(v[8], v.length > 25 ? v[25] : "") : IsDebitoV3(v[11], v.length > 27 ? v[27] : "");
    }

    static boolean AToken(String[] v, boolean uscita) {
        return uscita ? IsATokenV3(v[8], v.length > 25 ? v[25] : "") : IsATokenV3(v[11], v.length > 27 ? v[27] : "");
    }

    static boolean Aave(String[] v) {
        if (ReteEsclusa(v)) return false;
        return Debito(v, true) || Debito(v, false) || AToken(v, true) || AToken(v, false);
    }

    /**
     * Reti con un importatore che tratta già AAVE da sé: X Layer ({@link Trans_XLayer}) scrive le reward degli interessi degli
     * aToken della carta OKX ({@code Interessi Aave}), e una seconda reward li conterebbe due volte.
     */
    static boolean ReteEsclusa(String[] v) {
        return v != null && v.length > 34 && v[34] != null && v[34].trim().equalsIgnoreCase(Trans_XLayer.RETE);
    }

    private static String Categoria(String[] v) {
        String[] p = v[0].split("_");
        return p.length > 4 ? p[4] : "";
    }

    private static boolean Commissione(String[] v) {
        return Categoria(v).equalsIgnoreCase("CM") || MovimentiCrypto.IsCampo5Commissione(v[5]);
    }

    private static boolean Vuoto(String s) {
        return s == null || s.isBlank();
    }

    static BigDecimal Numero(String s) {
        if (Vuoto(s)) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private static BigDecimal Qta(String s) {
        return Numero(s).abs();
    }

    private static String Testo(BigDecimal b) {
        return b.stripTrailingZeros().toPlainString();
    }

    private static String Euro(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    static String ChiaveTransazione(String[] v) {
        if (v == null || v.length <= 24 || Vuoto(v[24]) || Vuoto(v[3])) return null;
        return v[24].trim().toLowerCase(Locale.ROOT) + "|" + v[3].trim();
    }

    private static boolean Metodo1a1(String[] v) {
        return v.length > 7 && v[7] != null && METODI_UNO_A_UNO.contains(v[7].trim().toLowerCase(Locale.ROOT));
    }

    private static long Istante(String[] v) {
        try {
            return FunzioniDate.ConvertiDataIDinLong(v[0].split("_")[0]);
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    // ------------------------------------------------------------------------------------------------------ contesto

    /** Quello che si sa dall'archivio: il sottostante di un token di debito (dai borrow) e di un aToken (da supply e withdraw). */
    static final class Contesto {
        /** token di debito o aToken → {simbolo, indirizzo, rete} del sottostante */
        final Map<String, String[]> Sottostante = new HashMap<>();

        static Contesto Da(Collection<String[]> righe) {
            Contesto c = new Contesto();
            Map<String, String> Conii = null;
            for (String[] v : righe) {
                if (v == null || v.length <= Derivati.CAMPO_DATI) continue;
                if (Prestiti.IsPrestito(v)) {
                    String d = Derivati.Dati(v).get(Prestiti.CHIAVE_PRESTITO_DEBITO);
                    if (d == null) {
                        //Prestito classificato a mano: il token di debito è quello coniato nella stessa transazione
                        if (Conii == null) Conii = Prestiti.ConiiPerTransazione(righe);
                        d = Conii.get(Prestiti.Hash(v));
                    }
                    if (d != null && Qta(v[13]).signum() > 0) c.Sottostante.putIfAbsent(d.trim(), new String[]{v[11].trim(), v[28], v[34]});
                } else if (Categoria(v).equalsIgnoreCase("SC") && Metodo1a1(v)) {
                    if (AToken(v, false) && !AToken(v, true)) c.Sottostante.putIfAbsent(v[11].trim(), new String[]{v[8].trim(), v[26], v[34]});
                    if (AToken(v, true) && !AToken(v, false)) c.Sottostante.putIfAbsent(v[8].trim(), new String[]{v[11].trim(), v[28], v[34]});
                }
            }
            return c;
        }

        /** @return vero se la moneta è il sottostante dell'aToken (1:1): dall'archivio, o dall'ultima parola del nome dell'aToken */
        boolean UnoAUno(String aToken, String nomeAToken, String moneta) {
            String[] s = Sottostante.get(aToken.trim());
            if (s != null) return s[0].equalsIgnoreCase(moneta.trim());
            String[] parole = nomeAToken == null ? new String[0] : nomeAToken.trim().split("\\s+");
            return parole.length > 0 && parole[parole.length - 1].equalsIgnoreCase(moneta.trim());
        }
    }

    // ------------------------------------------------------------------------------------------------------ passata

    /**
     * Classifica le transazioni AAVE v3 che contengono almeno uno dei movimenti indicati.
     *
     * @param id i movimenti da cui partire (importati ora, o tutti per l'assegnazione automatica)
     * @param mappa la mappa dei movimenti
     * @param esito il contenitore della classificazione automatica (tutto o niente per transazione)
     */
    static Esito Classifica(Collection<String> id, Map<String, String[]> mappa, Principale_DepositiPrelievi.Esito esito) {
        Esito r = new Esito();
        Set<String> Chiavi = new LinkedHashSet<>();
        for (String x : id) {
            String[] v = mappa.get(x);
            if (v != null && v.length > Derivati.CAMPO_DATI && Aave(v)) {
                String k = ChiaveTransazione(v);
                if (k != null) Chiavi.add(k);
            }
        }
        if (Chiavi.isEmpty()) return r;
        //Tutte le righe delle transazioni interessate, anche quelle non fra gli ID (i fondi di un borrow già importato)
        Map<String, List<String[]>> Gruppi = new LinkedHashMap<>();
        for (String[] v : mappa.values()) {
            String k = ChiaveTransazione(v);
            if (k != null && Chiavi.contains(k)) Gruppi.computeIfAbsent(k, c -> new ArrayList<>()).add(v);
        }
        Contesto ctx = Contesto.Da(mappa.values());
        Set<String> Dichiarati = AnniConDefinitiva.get();
        for (List<String[]> Gruppo : Gruppi.values()) {
            boolean Dichiarato = false;
            for (String[] v : Gruppo) {
                if (v[1] != null && v[1].length() >= 4 && Dichiarati.contains(v[1].substring(0, 4))) Dichiarato = true;
            }
            if (Dichiarato) {
                if (Trasforma(Gruppo, ctx) != null) r.InAnniDichiarati++;
                continue;
            }
            Contesto c = ctx;
            Integer Righe = esito.atomico("AAVE, transazione del " + Gruppo.get(0)[1], () -> Applica(Gruppo, c, mappa), 0);
            if (Righe != null && Righe > 0) {
                r.Transazioni++;
                r.Righe += Righe;
                //I prestiti appena riconosciuti servono alle transazioni successive (sottostante dei rinnovi)
                ctx = Contesto.Da(mappa.values());
            }
        }
        return r;
    }

    /** Trasforma la transazione e scrive il risultato nella mappa. @return righe scritte, 0 se nessuna forma riconosciuta */
    private static int Applica(List<String[]> Gruppo, Contesto ctx, Map<String, String[]> mappa) {
        List<String[]> Originali = new ArrayList<>();
        for (String[] v : Gruppo) {
            if (!Commissione(v)) Originali.add(v);
        }
        List<String[]> Nuove = Trasforma(Gruppo, ctx);
        if (Nuove == null) return 0;
        String Codifica = Codifica(Originali);
        for (String[] o : Originali) mappa.remove(o[0]);
        for (String[] v : Nuove) {
            String id = MovimentiCrypto.getIDUnivoco(mappa, v[0]);
            if (id == null) throw new IllegalStateException("ID non disponibile per " + v[0]);
            v[0] = id;
            mappa.put(v[0], v);
        }
        for (String[] v : Nuove) {
            StringBuilder sb = new StringBuilder();
            for (String[] a : Nuove) {
                if (a == v) continue;
                if (sb.length() > 0) sb.append(',');
                sb.append(a[0]);
            }
            v[20] = sb.toString();
        }
        ImpostaDati(Nuove.get(0), Map.of(CHIAVE_ORIGINALI, Codifica));
        return Nuove.size();
    }

    /**
     * Le righe della transazione dopo la classificazione, su copie (gli originali non si toccano).
     *
     * @return le righe nuove (la prima porta poi gli originali), {@code null} se la transazione non ha una forma riconosciuta
     */
    static List<String[]> Trasforma(List<String[]> Gruppo, Contesto ctx) {
        List<String[]> Righe = new ArrayList<>();
        boolean ConDebito = false;
        for (String[] v : Gruppo) {
            if (Commissione(v)) continue;
            //Già classificata (da qui o a mano): la transazione resta com'è
            if (!Vuoto(v[20])) return null;
            if (!Vuoto(v[18]) && !IsMarcaDebito(v)) return null;
            Righe.add(v.clone());
            if (Debito(v, true) || Debito(v, false)) ConDebito = true;
        }
        if (Righe.isEmpty()) return null;
        List<String[]> Reward = Interessi(Righe, ctx);
        if (Reward == null) return null;
        List<String[]> Forma = Righe;
        if (ConDebito) {
            Forma = Forme(Righe, ctx);
            if (Forma == null) return null;
        } else if (Reward.isEmpty()) {
            return null;
        }
        List<String[]> Nuove = new ArrayList<>(Forma);
        Nuove.addAll(Reward);
        return Nuove;
    }

    private static boolean IsMarcaDebito(String[] v) {
        String c = v[18].trim();
        return c.equalsIgnoreCase("DCZ - MINT TOKEN DI DEBITO") || c.equalsIgnoreCase("PWN - BURN TOKEN DI DEBITO");
    }

    // ------------------------------------------------------------------------------------------------------ interessi aToken

    /**
     * Reward degli interessi degli aToken: per ogni riga di aToken l'interesse maturato (dagli eventi, o dalla differenza di
     * quantità di supply e withdraw), la quantità della riga diminuisce dell'interesse (con segno: un'uscita esce di più, un'entrata
     * entra di meno) e una reward lo fa entrare subito prima.
     *
     * @return le reward (vuota se nessuna), {@code null} se un interesse non si può applicare
     */
    private static List<String[]> Interessi(List<String[]> Righe, Contesto ctx) {
        List<String[]> Reward = new ArrayList<>();
        int k = 0;
        for (String[] v : Righe) {
            for (boolean Uscita : new boolean[]{true, false}) {
                if (!AToken(v, Uscita)) continue;
                int Q = Uscita ? 10 : 13;
                BigDecimal Interesse = InteresseDellaRiga(v, Uscita, Righe.size(), ctx);
                if (Interesse == null || Interesse.signum() <= 0) continue;
                BigDecimal Qta = Numero(v[Q]);
                BigDecimal Nuova = Qta.subtract(Interesse);
                //Un'entrata che diventerebbe negativa (o un'uscita positiva) vuol dire dati che non tornano: si lascia tutto
                if (Uscita ? Nuova.signum() >= 0 : Nuova.signum() < 0) return null;
                //Il valore della riga è quello di questa gamba se la riga è un deposito o un prelievo, o se l'altra gamba è un
                //token di debito (senza prezzo): allora segue la quantità
                boolean ValoreDellaGamba = !Categoria(v).equalsIgnoreCase("SC") || Debito(v, !Uscita);
                BigDecimal Unitario = PrezzoUnitario(v, ValoreDellaGamba ? Qta.abs() : Nuova.abs());
                k++;
                Reward.add(RigaReward(v, Uscita, Interesse, Unitario == null ? BigDecimal.ZERO : Unitario.multiply(Interesse, MC), k));
                v[Q] = Testo(Nuova);
                if (ValoreDellaGamba && Unitario != null) v[15] = Euro(Unitario.multiply(Nuova.abs(), MC));
                Map<String, String> d = Derivati.Dati(v);
                if (d.containsKey(CHIAVE_INTERESSE_ATOKEN)) {
                    d.remove(CHIAVE_INTERESSE_ATOKEN);
                    Derivati.ImpostaDati(v, d);
                }
            }
        }
        return Reward;
    }

    /** L'interesse di una gamba di aToken: dagli eventi se letti, altrimenti dalla differenza di quantità di supply e withdraw. */
    private static BigDecimal InteresseDellaRiga(String[] v, boolean Uscita, int RigheTransazione, Contesto ctx) {
        Map<String, String> d = Derivati.Dati(v);
        //Supply e withdraw (una riga, scambio 1:1 col sottostante): la differenza di quantità è esatta, gli eventi arrotondano
        if (RigheTransazione == 1 && Categoria(v).equalsIgnoreCase("SC") && !AToken(v, !Uscita) && !Debito(v, !Uscita)
                && Metodo1a1(v)) {
            BigDecimal QA = Qta(Uscita ? v[10] : v[13]), QS = Qta(Uscita ? v[13] : v[10]);
            //Supply: entra più aToken del sottostante dato. Withdraw: esce meno aToken del sottostante ricevuto
            BigDecimal Diff = Uscita ? QS.subtract(QA) : QA.subtract(QS);
            return Diff.signum() > 0 ? Diff : BigDecimal.ZERO;
        }
        if (d.containsKey(CHIAVE_INTERESSE_ATOKEN)) return Qta(d.get(CHIAVE_INTERESSE_ATOKEN));
        return BigDecimal.ZERO;
    }

    /** Prezzo unitario della gamba di aToken dalla riga: valore diviso quantità della gamba prezzata (l'aToken o il sottostante 1:1). */
    private static BigDecimal PrezzoUnitario(String[] v, BigDecimal QtaAToken) {
        BigDecimal Valore = Numero(v[15]);
        if (Valore.signum() <= 0) return null;
        String Cat = Categoria(v);
        if (Cat.equalsIgnoreCase("SC")) {
            //Supply/withdraw: il valore è quello del sottostante, 1:1 con l'aToken. Scambio fra aToken: il valore è dello scambio
            BigDecimal Altra = AToken(v, true) && !AToken(v, false) ? Qta(v[13]) : !AToken(v, true) && AToken(v, false) ? Qta(v[10]) : QtaAToken;
            if (Metodo1a1(v) && Altra.signum() > 0) return Valore.divide(Altra, MC);
        }
        return QtaAToken.signum() > 0 ? Valore.divide(QtaAToken, MC) : null;
    }

    private static String[] RigaReward(String[] v, boolean Uscita, BigDecimal Interesse, BigDecimal Valore, int k) {
        String[] r = v.clone();
        String[] p = v[0].split("_");
        //Prima della riga dell'aToken (e delle righe nuove della transazione, "_0001"...): la reward entra prima dell'uscita
        r[0] = p[0] + "_" + p[1] + "_" + p[2] + "_0000" + k + "_DC";
        r[5] = CAMPO5_INTERESSI;
        r[6] = "";
        r[8] = "";
        r[9] = "";
        r[10] = "";
        r[11] = Uscita ? v[8] : v[11];
        r[12] = Uscita ? v[9] : v[12];
        r[13] = Testo(Interesse);
        r[15] = Euro(Valore);
        r[16] = "";
        r[17] = "";
        r[18] = CAMPO18_REWARD;
        r[19] = "";
        r[20] = "";
        r[21] = "Interessi maturati sull'aToken fino a questa operazione";
        r[25] = "";
        r[26] = "";
        r[27] = Uscita ? v[25] : v[27];
        r[28] = Uscita ? v[26] : v[28];
        r[32] = "SI";
        Map<String, String> d = Derivati.Dati(v);
        d.remove(CHIAVE_INTERESSE_ATOKEN);
        for (String c : Prestiti.CHIAVI_REGISTRO) d.remove(c);
        Derivati.ImpostaDati(r, d);
        return r;
    }

    // ------------------------------------------------------------------------------------------------------ forme col debito

    private static List<String[]> Forme(List<String[]> Righe, Contesto ctx) {
        if (Righe.size() == 2) {
            String[] a = Righe.get(0), b = Righe.get(1);
            if (Borrow(a, b) || Borrow(b, a) || Chiusura(a, b) || Chiusura(b, a)) return Righe;
            List<String[]> x = BotCollaterale(a, b, ctx);
            if (x == null) x = BotCollaterale(b, a, ctx);
            if (x != null) return x;
        }
        if (Righe.size() == 1) {
            List<String[]> x = RepayConConio(Righe.get(0));
            if (x != null) return x;
        }
        return SwapDebt(Righe, ctx);
    }

    /** Il conio del token di debito, marcato come fa l'importazione. */
    private static boolean Conio(String[] v) {
        if (!Categoria(v).equalsIgnoreCase("DC") || !Debito(v, false)) return false;
        MarcaConio(v);
        return true;
    }

    private static void MarcaConio(String[] v) {
        v[15] = "0.00";
        v[32] = "SI";
        v[5] = "MINT TOKEN DI DEBITO";
        v[18] = "DCZ - MINT TOKEN DI DEBITO";
    }

    /** Il burn del token di debito, marcato come fa l'importazione. */
    private static boolean Burn(String[] v) {
        if (!Categoria(v).equalsIgnoreCase("PC") || !Debito(v, true)) return false;
        MarcaBurn(v);
        return true;
    }

    private static void MarcaBurn(String[] v) {
        v[15] = "0.00";
        v[32] = "SI";
        v[5] = "BURN TOKEN DI DEBITO";
        v[18] = "PWN - BURN TOKEN DI DEBITO";
    }

    private static boolean ValorePositivo(String s) {
        return Numero(s).signum() > 0;
    }

    /** borrow: fondi ricevuti più conio del debito. */
    private static boolean Borrow(String[] Fondi, String[] Mint) {
        if (!Categoria(Fondi).equalsIgnoreCase("DC") || !Vuoto(Fondi[18]) || Debito(Fondi, false) || AToken(Fondi, false)) return false;
        if (!Categoria(Mint).equalsIgnoreCase("DC") || !Debito(Mint, false)) return false;
        BigDecimal QtaFondi = Qta(Fondi[13]), QtaConio = Qta(Mint[13]);
        if (QtaFondi.signum() <= 0 || QtaConio.compareTo(QtaFondi) < 0 || !ValorePositivo(Fondi[15])) return false;
        Conio(Mint);
        Fondi[5] = "PRESTITO";
        Fondi[18] = GUI_ClassificazioneMovimento.CAMPO18_PRESTITO;
        ImpostaDati(Fondi, Map.of(Prestiti.CHIAVE_PRESTITO_DEBITO, Mint[11].trim()));
        BigDecimal Interesse = QtaConio.subtract(QtaFondi);
        if (Interesse.signum() > 0) ImpostaDati(Mint, Map.of(Prestiti.CHIAVE_DEBITO_INTERESSE, Testo(Interesse)));
        return true;
    }

    /** repay, repayWithATokens, liquidazione: pagamento più burn del debito. */
    private static boolean Chiusura(String[] Pagamento, String[] Bruciato) {
        if (!Categoria(Pagamento).equalsIgnoreCase("PC") || !Vuoto(Pagamento[18]) || Debito(Pagamento, true)) return false;
        if (!Categoria(Bruciato).equalsIgnoreCase("PC") || !Debito(Bruciato, true)) return false;
        BigDecimal QtaBurn = Qta(Bruciato[10]);
        if (QtaBurn.signum() <= 0 || Qta(Pagamento[10]).signum() <= 0) return false;
        boolean Liquidazione = Vuoto(Pagamento[7]);
        //Una transazione di terzi che toglie al wallet qualcosa che non è collaterale non è una liquidazione riconoscibile
        if (Liquidazione && !AToken(Pagamento, true)) return false;
        Burn(Bruciato);
        ClassificaChiusura(Pagamento, Liquidazione, Bruciato[8].trim(), QtaBurn);
        //Interessi maturati alla chiusura, letti dall'evento del burn: il pagamento li salda per primi (D-P5)
        String Ic = Derivati.Dati(Bruciato).get(CHIAVE_INTERESSE_DEBITO);
        if (Ic != null) ImpostaDati(Pagamento, Map.of(Prestiti.CHIAVE_INTERESSE_CHIUSURA, Ic));
        return true;
    }

    private static void ClassificaChiusura(String[] Pagamento, boolean Liquidazione, String Debito, BigDecimal QtaBurn) {
        Pagamento[5] = Liquidazione ? "LIQUIDAZIONE PRESTITO" : GUI_ClassificazioneMovimento.CAMPO5_RESTITUZIONE_PRESTITO;
        Pagamento[18] = Liquidazione ? GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO
                : GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO;
        Map<String, String> d = new LinkedHashMap<>();
        d.put(Prestiti.CHIAVE_CHIUDE_DEBITO, Debito);
        d.put(Prestiti.CHIAVE_CHIUDE_QTA, Testo(QtaBurn));
        //Il pagamento va prima agli interessi (art. 1194 c.c., decisione D-P5 del 05/12/2026): il marcatore sta nella riga
        d.put(Prestiti.CHIAVE_IMPUTAZIONE, Prestiti.IMPUTAZIONE_INTERESSI);
        ImpostaDati(Pagamento, d);
    }

    /**
     * repay con interessi maggiori del pagato: il debito non si brucia, si conia la differenza. L'importazione lo scrive come
     * scambio pagamento → token di debito (il token di debito prendeva un costo).
     */
    private static List<String[]> RepayConConio(String[] v) {
        if (!Categoria(v).equalsIgnoreCase("SC") || Vuoto(v[7]) || Debito(v, true) || !Debito(v, false)) return null;
        if (Qta(v[10]).signum() <= 0 || Qta(v[13]).signum() <= 0) return null;
        String[] p = v[0].split("_");
        String[] Pag = Gamba(v, true, p[0] + "_" + p[1] + "_" + p[2] + "_0001_PC");
        Pag[15] = v[15];
        ClassificaChiusura(Pag, false, v[11].trim(), BigDecimal.ZERO);
        String[] Mint = Gamba(v, false, p[0] + "_" + p[1] + "_" + p[2] + "_0002_DC");
        MarcaConio(Mint);
        ImpostaDati(Mint, Map.of(Prestiti.CHIAVE_DEBITO_INTERESSE, Testo(Qta(v[13]))));
        return new ArrayList<>(List.of(Pag, Mint));
    }

    /**
     * swapDebt: tutte le righe sono scambi che fanno uscire lo stesso token di debito A; entrano un token di debito B e
     * eventualmente residui (l'importazione divide l'uscita fra le entrate). Diventano burn di A, rinnovo di B, residui.
     */
    private static List<String[]> SwapDebt(List<String[]> Righe, Contesto ctx) {
        String A = null;
        BigDecimal Bruciato = BigDecimal.ZERO;
        String[] ConB = null;
        List<String[]> Residui = new ArrayList<>();
        for (String[] v : Righe) {
            if (!Categoria(v).equalsIgnoreCase("SC") || !Debito(v, true)) return null;
            if (A == null) A = v[8].trim();
            else if (!A.equalsIgnoreCase(v[8].trim())) return null;
            Bruciato = Bruciato.add(Qta(v[10]));
            if (Debito(v, false)) {
                if (ConB != null || v[11].trim().equalsIgnoreCase(A)) return null;
                ConB = v;
            } else if (AToken(v, false) || Qta(v[13]).signum() <= 0) {
                return null;
            } else {
                Residui.add(v);
            }
        }
        if (ConB == null || Bruciato.signum() <= 0) return null;
        String B = ConB[11].trim();
        BigDecimal QtaB = Qta(ConB[13]);
        //Valore di mercato del debito chiuso: dal sottostante di A, altrimenti da quello di B
        BigDecimal Valore = null;
        String[] SA = ctx.Sottostante.get(A), SB = ctx.Sottostante.get(B);
        long t = Istante(ConB);
        if (SA != null) Valore = Prezzo.Valore(SA[0], SA[1], SA[2], Bruciato, t);
        if (Valore == null && SB != null) Valore = Prezzo.Valore(SB[0], SB[1], SB[2], QtaB, t);
        if (Valore == null) return null;
        String[] p = Righe.get(0)[0].split("_");
        String Base = p[0] + "_" + p[1] + "_" + p[2] + "_000";
        String[] Rinnovo = Gamba(ConB, false, Base + "1_DC");
        MarcaConio(Rinnovo);
        Rinnovo[5] = "RINNOVO PRESTITO";
        Rinnovo[18] = Prestiti.CAMPO18_RINNOVO;
        Map<String, String> d = new LinkedHashMap<>();
        d.put(Prestiti.CHIAVE_CHIUDE_DEBITO, A);
        d.put(Prestiti.CHIAVE_CHIUDE_QTA, Testo(Bruciato));
        d.put(Prestiti.CHIAVE_RINNOVO_VALORE, Euro(Valore));
        if (SB != null) d.put(Prestiti.CHIAVE_RINNOVO_FONDI, SB[0]);
        d.put(Prestiti.CHIAVE_IMPUTAZIONE, Prestiti.IMPUTAZIONE_INTERESSI);
        ImpostaDati(Rinnovo, d);
        String[] Burn = Gamba(Righe.get(0), true, Base + "2_PC");
        Burn[10] = "-" + Testo(Bruciato);
        MarcaBurn(Burn);
        List<String[]> Nuove = new ArrayList<>(List.of(Rinnovo, Burn));
        int k = 3;
        for (String[] r : Residui) {
            String[] Res = Gamba(r, false, Base + k++ + "_DC");
            Res[5] = "PRESTITO";
            Res[18] = GUI_ClassificazioneMovimento.CAMPO18_PRESTITO;
            Res[15] = r[15];
            Map<String, String> dr = new LinkedHashMap<>();
            dr.put(Prestiti.CHIAVE_PRESTITO_DEBITO, B);
            dr.put(Prestiti.CHIAVE_PRESTITO_QTA, "0");
            ImpostaDati(Res, dr);
            Res[21] = "Residuo dello swapDebt: fondi in più del prestito rinnovato";
            Nuove.add(Res);
        }
        return Nuove;
    }

    /**
     * Rimborso col collaterale fatto da un bot: l'aToken esce, una parte torna come sottostante (residuo dello scambio), il resto
     * paga il debito. Lo scambio resta per la sola quantità del residuo (1:1), il resto diventa la restituzione.
     */
    private static List<String[]> BotCollaterale(String[] Sc, String[] Bruciato, Contesto ctx) {
        if (!Categoria(Sc).equalsIgnoreCase("SC") || !Vuoto(Sc[7]) || !AToken(Sc, true) || AToken(Sc, false) || Debito(Sc, false)) return null;
        if (!Categoria(Bruciato).equalsIgnoreCase("PC") || !Debito(Bruciato, true)) return null;
        if (!ctx.UnoAUno(Sc[8], Sc[25], Sc[11])) return null;
        BigDecimal QA = Qta(Sc[10]), QR = Qta(Sc[13]), QtaBurn = Qta(Bruciato[10]);
        BigDecimal Resto = QA.subtract(QR);
        if (QR.signum() <= 0 || Resto.signum() <= 0 || QtaBurn.signum() <= 0) return null;
        //Valore della parte che paga: prezzo dell'aToken, altrimenti quello del residuo (1:1, dal valore della riga)
        BigDecimal Valore = Prezzo.Valore(Sc[8], Sc[26], Sc[34], Resto, Istante(Sc));
        if (Valore == null && Numero(Sc[15]).signum() > 0) Valore = Numero(Sc[15]).multiply(Resto, MC).divide(QR, MC);
        if (Valore == null) return null;
        String[] p = Sc[0].split("_");
        String[] Pag = Gamba(Sc, true, p[0] + "_" + p[1] + "_" + p[2] + "_0001_PC");
        Pag[10] = "-" + Testo(Resto);
        Pag[15] = Euro(Valore);
        ClassificaChiusura(Pag, false, Bruciato[8].trim(), QtaBurn);
        String[] Scambio = Sc.clone();
        Scambio[10] = "-" + Testo(QR);
        Burn(Bruciato);
        return new ArrayList<>(List.of(Pag, Scambio, Bruciato));
    }

    /** Una riga nuova con una sola gamba dello scambio (uscita o entrata), stesso istante, stessa transazione. */
    private static String[] Gamba(String[] v, boolean Uscita, String ID) {
        String[] r = v.clone();
        r[0] = ID;
        if (Uscita) {
            r[11] = "";
            r[12] = "";
            r[13] = "";
            r[27] = "";
            r[28] = "";
            r[5] = "PRELIEVO CRYPTO";
        } else {
            r[8] = "";
            r[9] = "";
            r[10] = "";
            r[25] = "";
            r[26] = "";
            r[5] = "DEPOSITO CRYPTO";
        }
        r[15] = "0.00";
        r[16] = "";
        r[17] = "";
        r[19] = "";
        r[20] = "";
        return r;
    }

    /** Aggiunge le chiavi al campo dati della riga, lasciando le altre. */
    private static void ImpostaDati(String[] v, Map<String, String> chiavi) {
        Map<String, String> d = Derivati.Dati(v);
        d.putAll(chiavi);
        Derivati.ImpostaDati(v, d);
    }

    // ------------------------------------------------------------------------------------------------------ annullamento

    static String Codifica(List<String[]> Righe) {
        StringBuilder sb = new StringBuilder();
        for (String[] v : Righe) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(Importazioni.SerializzaRiga(v));
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    static List<String[]> Decodifica(String Testo) {
        List<String[]> Righe = new ArrayList<>();
        String s = new String(Base64.getUrlDecoder().decode(Testo), StandardCharsets.UTF_8);
        for (String l : s.split("\n")) {
            if (!l.isEmpty()) Righe.add(Importazioni.DeserializzaRiga(l));
        }
        return Righe;
    }

    /**
     * Annulla una classificazione fatta qui: se fra le righe indicate (una riga e il suo {@code [20]}) c'è quella con gli
     * originali, toglie tutte le righe della transazione classificata e rimette gli originali.
     *
     * @return l'ID su cui il chiamante prosegue (quello indicato, che può non esistere più), {@code null} se non è una
     *         classificazione AAVE
     */
    static String Ripristina(String[] IDParti, String IDOri, Map<String, String[]> mappa) {
        return Ripristina(CHIAVE_ORIGINALI, IDParti, IDOri, mappa);
    }

    /** Come {@link #Ripristina(String[], String, Map)} per le righe nate da una classificazione che scrive gli originali sotto {@code chiave} (anche {@link PosizioniLiquidita}). */
    static String Ripristina(String chiave, String[] IDParti, String IDOri, Map<String, String[]> mappa) {
        String[] Prima = null;
        for (String id : IDParti) {
            String[] v = id == null || id.isBlank() ? null : mappa.get(id.trim());
            if (v != null && v.length > Derivati.CAMPO_DATI && v[Derivati.CAMPO_DATI] != null
                    && v[Derivati.CAMPO_DATI].contains(chiave)) {
                Prima = v;
                break;
            }
        }
        if (Prima == null) return null;
        String Cod = Derivati.Dati(Prima).get(chiave);
        if (Cod == null || Cod.isBlank()) return null;
        List<String[]> Originali = Decodifica(Cod);
        Set<String> Gruppo = new HashSet<>();
        Gruppo.add(Prima[0]);
        for (String id : Prima[20].split(",")) {
            if (!id.isBlank()) Gruppo.add(id.trim());
        }
        //Una riga con lo stesso ID di un originale riprende il contenuto sullo stesso oggetto: chi ne tiene un riferimento (la
        //cancellazione segue le righe, non gli ID) la ritrova valida
        Map<String, String[]> Vecchie = new HashMap<>();
        for (String id : Gruppo) {
            String[] v = mappa.remove(id);
            if (v != null) Vecchie.put(id.toLowerCase(Locale.ROOT), v);
        }
        for (String[] o : Originali) {
            String[] v = Vecchie.get(o[0].toLowerCase(Locale.ROOT));
            if (v != null && v.length == o.length) {
                System.arraycopy(o, 0, v, 0, o.length);
                mappa.put(v[0], v);
            } else {
                mappa.put(o[0], o);
            }
        }
        return IDOri;
    }

    /**
     * Le righe della transazione classificata qui a cui appartiene la riga (la riga con gli originali e quelle che cita), {@code null}
     * se la riga non viene da questa classificazione.
     */
    static List<String> Gruppo(String[] v, Map<String, String[]> mappa) {
        return Gruppo(CHIAVE_ORIGINALI, v, mappa);
    }

    /** Come {@link #Gruppo(String[], Map)} con la chiave degli originali indicata. */
    static List<String> Gruppo(String chiave, String[] v, Map<String, String[]> mappa) {
        if (v == null || v.length <= Derivati.CAMPO_DATI) return null;
        String[] Prima = null;
        if (v[Derivati.CAMPO_DATI] != null && v[Derivati.CAMPO_DATI].contains(chiave)) {
            Prima = v;
        } else if (!Vuoto(v[20])) {
            for (String id : v[20].split(",")) {
                String[] a = id.isBlank() ? null : mappa.get(id.trim());
                if (a != null && a.length > Derivati.CAMPO_DATI && a[Derivati.CAMPO_DATI] != null
                        && a[Derivati.CAMPO_DATI].contains(chiave)) {
                    Prima = a;
                    break;
                }
            }
        }
        if (Prima == null) return null;
        List<String> g = new ArrayList<>();
        g.add(Prima[0]);
        for (String id : Prima[20].split(",")) {
            if (!id.isBlank()) g.add(id.trim());
        }
        return g;
    }

    /**
     * Vero per una riga nata da questa classificazione che non c'era all'importazione (reward, parte divisa, rinnovo): annullando la
     * classificazione sparisce, quindi non la si può riclassificare a mano.
     */
    static boolean RigaNuova(String[] v, Map<String, String[]> mappa) {
        return RigaNuova(CHIAVE_ORIGINALI, v, mappa);
    }

    /** Come {@link #RigaNuova(String[], Map)} con la chiave degli originali indicata. */
    static boolean RigaNuova(String chiave, String[] v, Map<String, String[]> mappa) {
        List<String> g = Gruppo(chiave, v, mappa);
        if (g == null) return false;
        String[] Prima = mappa.get(g.get(0));
        if (Prima == null) return false;
        String Cod = Derivati.Dati(Prima).get(chiave);
        if (Cod == null || Cod.isBlank()) return false;
        for (String[] o : Decodifica(Cod)) {
            if (o[0].equalsIgnoreCase(v[0])) return false;
        }
        return true;
    }
}
