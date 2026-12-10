package com.giacenzecrypto.giacenze_crypto;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Classificazione automatica dei prestiti presi dalla Credit Line di Nexo (10/12/2026). Il fido è un debito in dollari che Nexo tiene
 * in unità proprie (USDX, poi xUSD dal 25/11/2025, senza una riga di passaggio): le configurazioni Nexo non ne fanno movimenti, ma un
 * prestito in cripto (per esempio USDC presi dal fido) arriva come deposito e il saldo del debito in euro come prelievo FIAT.
 * <p>
 * Decisione dell'utente: <b>un solo debito in dollari, il più vecchio prima</b>. Spese della carta, commissioni della carta, interessi
 * e prestiti si mettono in fila per data, e ogni rimborso salda prima il debito più vecchio. La parte che tocca a un prestito è il suo
 * debito estinto, nella moneta ricevuta in proporzione ai fondi. Il debito di inizio periodo che il file non mostra si stima come il
 * minimo che non fa mai scendere il saldo sotto zero, e sta in testa alla fila.
 * <p>
 * Cosa scrive, solo su righe non classificate ({@code [18]} vuoto) e fuori dagli anni con una dichiarazione definitiva: il deposito dei
 * fondi diventa <i>PRESTITO - RICEZIONE FONDI</i>, il prelievo di euro (o di cripto) che salda il debito diventa una restituzione con il
 * debito estinto in {@code [47]} ({@link Prestiti#ImpostaChiusura}). Un rimborso che non tocca nessun prestito resta un prelievo:
 * paga le spese della carta. Le righe si riconoscono dal {@code [24]}, l'id della transazione nel CSV. Come le altre classificazioni
 * automatiche dell'importazione (giroconti FIAT, AAVE, derivati) non scrive nello storico delle modifiche manuali.
 * <p>
 * Il calcolo legge tutte le righe dei CSV Nexo conservati fra i documenti di origine, non solo il file appena importato: il debito di
 * un anno dipende da quello degli anni prima. Calcolo ({@link #Calcola}) e scrittura ({@link #Applica}) non usano Swing né il database.
 */
final class NexoCreditLine {

    /** Il {@code nomeExchange} delle due configurazioni Nexo, campo {@code [3]} dei movimenti. */
    static final String EXCHANGE = "Nexo";
    /** Prefisso del nome delle configurazioni Nexo: l'origine dei documenti conservati. */
    static final String PREFISSO_CONFIG = "Nexo CSV";

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final Set<String> VALUTE_DEBITO = Set.of("USDX", "XUSD");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("yyyy-MM-dd H:mm:ss", Locale.ROOT);

    /** Prestiti e restituzioni classificati dall'ultima importazione (resoconto), azzerati con i contatori dell'importazione. */
    static int PrestitiImportazione = 0, RestituzioniImportazione = 0, TolteImportazione = 0;

    private NexoCreditLine() {
    }

    /** Una riga del CSV di Nexo, con i campi che servono. */
    record Riga(String Id, String Tipo, String MonetaIn, BigDecimal QtaIn, String MonetaOut, BigDecimal QtaOut, String Dettagli, long Istante) {
    }

    /** Un prestito preso dal fido: debito in dollari e fondi ricevuti (riga «Exchange xUSD to …»). */
    static final class Prestito {
        String IdFondi;
        long Istante;
        BigDecimal Debito;
        String Moneta;
        BigDecimal Fondi;
    }

    /** Un saldo del debito: dollari del Manual Repayment, riga che fa uscire gli euro (Manual Sell Order), debito estinto per prestito. */
    static final class Rimborso {
        String IdUscita;
        long Istante;
        BigDecimal Dollari;
        /** Prestito → debito estinto nella moneta del prestito. */
        final Map<Prestito, BigDecimal> Chiusi = new LinkedHashMap<>();
    }

    /** Il risultato del calcolo. */
    record Piano(List<Prestito> Prestiti, List<Rimborso> Rimborsi, BigDecimal DebitoIniziale, BigDecimal DebitoFinale) {
    }

    // ------------------------------------------------------------------------------------------------------- lettura del CSV

    /** Legge un CSV di Nexo, a 9 o a 11 colonne, con l'intestazione. Righe illeggibili saltate. */
    static List<Riga> LeggiCsv(Reader r) throws IOException {
        List<Riga> Righe = new ArrayList<>();
        BufferedReader b = new BufferedReader(r);
        String Intestazione = b.readLine();
        if (Intestazione == null) return Righe;
        List<String> H = Campi(Intestazione.replace("﻿", ""));
        int cId = Indice(H, "Transaction", 0), cTipo = Indice(H, "Type", 1), cMi = Indice(H, "Input Currency", 2),
                cQi = Indice(H, "Input Amount", 3), cMo = Indice(H, "Output Currency", 4), cQo = Indice(H, "Output Amount", 5);
        int cDet = Indice(H, "Details", H.size() - 2), cData = Indice(H, "Date / Time (UTC)", H.size() - 1);
        String l;
        while ((l = b.readLine()) != null) {
            if (l.isBlank()) continue;
            List<String> c = Campi(l);
            try {
                long t = LocalDateTime.parse(c.get(cData).trim(), DATA).toEpochSecond(ZoneOffset.UTC);
                Righe.add(new Riga(c.get(cId).trim(), c.get(cTipo).trim(), c.get(cMi).trim(), Numero(c.get(cQi)), c.get(cMo).trim(),
                        Numero(c.get(cQo)), c.get(cDet).trim(), t));
            } catch (RuntimeException ex) {
                //riga non di dati o in una forma che non conosco: non entra nel calcolo
            }
        }
        return Righe;
    }

    private static int Indice(List<String> H, String Nome, int Ripiego) {
        for (int i = 0; i < H.size(); i++) if (H.get(i).trim().equalsIgnoreCase(Nome)) return i;
        return Ripiego;
    }

    /** Divide una riga CSV con la virgola, rispettando i campi fra virgolette. */
    private static List<String> Campi(String l) {
        List<String> c = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean Virgolette = false;
        for (int i = 0; i < l.length(); i++) {
            char ch = l.charAt(i);
            if (ch == '"') {
                if (Virgolette && i + 1 < l.length() && l.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else Virgolette = !Virgolette;
            } else if (ch == ',' && !Virgolette) {
                c.add(sb.toString());
                sb.setLength(0);
            } else sb.append(ch);
        }
        c.add(sb.toString());
        return c;
    }

    private static BigDecimal Numero(String s) {
        if (s == null) return BigDecimal.ZERO;
        String t = s.trim().replace("$", "").replace(",", "");
        if (t.isEmpty() || t.equals("-")) return BigDecimal.ZERO;
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private static boolean Debito(String Moneta) {
        return Moneta != null && VALUTE_DEBITO.contains(Moneta.trim().toUpperCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------------------------------------------- calcolo

    /** Una voce della fila del debito: quanto resta da saldare e, per un prestito, quale. */
    private static final class Voce {
        BigDecimal Resta;
        final Prestito P;

        Voce(BigDecimal resta, Prestito p) {
            Resta = resta;
            P = p;
        }
    }

    /**
     * Mette in fila il debito in dollari e lo salda dal più vecchio. Righe ripetute (stesso id) contano una volta, le righe rifiutate
     * non contano.
     */
    static Piano Calcola(List<Riga> Tutte) {
        Map<String, Riga> PerId = new LinkedHashMap<>();
        for (Riga r : Tutte) if (!r.Dettagli().toLowerCase(Locale.ROOT).contains("rejected")) PerId.putIfAbsent(r.Id(), r);
        List<Riga> Righe = new ArrayList<>(PerId.values());
        Righe.sort(Comparator.comparingLong(Riga::Istante));

        //Eventi del debito: +debito (carta, commissioni della carta, interessi, prestiti) e -debito (rimborsi)
        record Evento(long Istante, int Ordine, BigDecimal Qta, Prestito P, Rimborso R) {
        }
        List<Evento> Eventi = new ArrayList<>();
        List<Prestito> Prestiti = new ArrayList<>();
        List<Rimborso> Rimborsi = new ArrayList<>();
        for (Riga r : Righe) {
            String t = r.Tipo();
            if (Debito(r.MonetaIn()) && (t.equalsIgnoreCase("Credit Card Withdrawal Credit") || t.equalsIgnoreCase("Nexo Card Transaction Fee")
                    || t.equalsIgnoreCase("Interest Additional"))) {
                Eventi.add(new Evento(r.Istante(), 0, r.QtaIn().abs(), null, null));
            } else if (Debito(r.MonetaIn()) && !Debito(r.MonetaOut()) && t.equalsIgnoreCase("Exchange Credit")
                    && r.Dettagli().toLowerCase(Locale.ROOT).contains("exchange " + r.MonetaIn().toLowerCase(Locale.ROOT) + " to")
                    && !r.MonetaOut().equalsIgnoreCase("EURX") && !r.MonetaOut().equalsIgnoreCase("EUR") && r.QtaOut().signum() > 0) {
                //I fondi di un prestito: il debito è la quantità in dollari, i fondi la moneta ricevuta. La riga gemella "Loan Withdrawal"
                //racconta lo stesso debito e non si conta
                Prestito p = new Prestito();
                p.IdFondi = r.Id();
                p.Istante = r.Istante();
                p.Debito = r.QtaIn().abs();
                p.Moneta = r.MonetaOut();
                p.Fondi = r.QtaOut().abs();
                Prestiti.add(p);
                Eventi.add(new Evento(r.Istante(), 0, p.Debito, p, null));
            } else if (Debito(r.MonetaIn()) && t.equalsIgnoreCase("Manual Repayment") && r.QtaIn().signum() != 0) {
                Rimborso x = new Rimborso();
                x.Istante = r.Istante();
                x.Dollari = r.QtaIn().abs();
                x.IdUscita = Uscita(Righe, r);
                Rimborsi.add(x);
                Eventi.add(new Evento(r.Istante(), 1, x.Dollari, null, x));
            }
        }
        Eventi.sort(Comparator.comparingLong(Evento::Istante).thenComparingInt(Evento::Ordine));

        //Debito di inizio periodo non nel file: il minimo che non fa scendere il saldo sotto zero
        BigDecimal Saldo = BigDecimal.ZERO, Minimo = BigDecimal.ZERO;
        for (Evento e : Eventi) {
            Saldo = e.R() != null ? Saldo.subtract(e.Qta()) : Saldo.add(e.Qta());
            if (Saldo.compareTo(Minimo) < 0) Minimo = Saldo;
        }
        BigDecimal Iniziale = Minimo.negate();

        Deque<Voce> Fila = new ArrayDeque<>();
        if (Iniziale.signum() > 0) Fila.add(new Voce(Iniziale, null));
        for (Evento e : Eventi) {
            if (e.R() == null) {
                Fila.add(new Voce(e.Qta(), e.P()));
                continue;
            }
            BigDecimal Resta = e.Qta();
            while (Resta.signum() > 0 && !Fila.isEmpty()) {
                Voce v = Fila.peekFirst();
                BigDecimal Paga = Resta.min(v.Resta);
                v.Resta = v.Resta.subtract(Paga);
                Resta = Resta.subtract(Paga);
                if (v.P != null && Paga.signum() > 0) {
                    BigDecimal InMoneta = Paga.multiply(v.P.Fondi, MC).divide(v.P.Debito, MC);
                    e.R().Chiusi.merge(v.P, InMoneta, BigDecimal::add);
                }
                if (v.Resta.signum() <= 0) Fila.pollFirst();
            }
        }
        return new Piano(Prestiti, Rimborsi, Iniziale, Iniziale.add(Saldo));
    }

    /**
     * La riga che fa uscire il pagamento di un rimborso: il «Manual Sell Order» della stessa moneta e quantità della «Exchange
     * Liquidation» che ha comprato i dollari del rimborso, entro due minuti prima. @return il suo id, {@code null} se non c'è
     */
    private static String Uscita(List<Riga> Righe, Riga Rimborso) {
        Riga Liq = null;
        for (Riga r : Righe) {
            if (r.Tipo().equalsIgnoreCase("Exchange Liquidation") && r.MonetaOut().equalsIgnoreCase(Rimborso.MonetaIn())
                    && r.QtaOut().abs().compareTo(Rimborso.QtaIn().abs()) == 0 && Math.abs(r.Istante() - Rimborso.Istante()) <= 10) {
                Liq = r;
                break;
            }
        }
        if (Liq == null) return null;
        Riga Migliore = null;
        for (Riga r : Righe) {
            long d = Liq.Istante() - r.Istante();
            if (r.Tipo().equalsIgnoreCase("Manual Sell Order") && r.MonetaIn().equalsIgnoreCase(Liq.MonetaIn())
                    && r.QtaIn().abs().compareTo(Liq.QtaIn().abs()) == 0 && d >= -10 && d <= 120
                    && (Migliore == null || Math.abs(d) < Math.abs(Liq.Istante() - Migliore.Istante()))) Migliore = r;
        }
        return Migliore == null ? null : Migliore.Id();
    }

    // ------------------------------------------------------------------------------------------------------- scrittura

    /** Quante righe ha classificato {@link #Applica}, e quante restituzioni automatiche ha tolto perché non toccano più nessun prestito. */
    record Esito(int Prestiti, int Restituzioni, int Tolte) {
    }

    /**
     * Scrive il piano sulle righe Nexo dei movimenti, fuori dagli anni con una definitiva. I fondi si classificano solo su righe libere.
     * Una restituzione si scrive su una riga libera o su una già scritta da qui ({@link Prestiti#CHIAVE_AUTOMATICA_NEXO}), che si
     * riscrive se il piano è cambiato (per esempio è arrivato un file più vecchio) e torna da classificare se non tocca più nessun
     * prestito. Serve che tutti i prestiti che chiude siano classificati come prestito, e in una moneta sola (la riga ha un debito
     * estinto solo): altrimenti resta come è.
     */
    static Esito Applica(Piano Piano, Map<String, String[]> Movimenti, Set<String> AnniDefinitivi) {
        Map<String, String[]> PerId = new HashMap<>();
        for (String[] v : Movimenti.values()) {
            if (v == null || v.length <= 24 || v[24] == null || v[24].isBlank() || !EXCHANGE.equalsIgnoreCase(v[3] == null ? "" : v[3].trim())) continue;
            PerId.putIfAbsent(v[24].trim(), v);
        }
        int NumPrestiti = 0, NumRestituzioni = 0, NumTolte = 0;
        for (Prestito p : Piano.Prestiti()) {
            String[] v = PerId.get(p.IdFondi);
            if (!Libera(v, AnniDefinitivi) || !Categoria(v).equals("DC") || !p.Moneta.equalsIgnoreCase(v[11].trim())) continue;
            BigDecimal Valore = NumeroRiga(v[15]);
            if (Valore.signum() <= 0) continue;
            String Arrotondato = Valore.setScale(2, RoundingMode.HALF_UP).toPlainString();
            v[5] = "PRESTITO";
            v[17] = "";
            v[18] = GUI_ClassificazioneMovimento.CAMPO18_PRESTITO;
            v[19] = "";
            v[20] = "";
            v[35] = v[15];
            v[15] = Arrotondato;
            NumPrestiti++;
        }
        for (Rimborso r : Piano.Rimborsi()) {
            String[] v = r.IdUscita == null ? null : PerId.get(r.IdUscita);
            if (v == null || v.length <= Derivati.CAMPO_DATI || NelleDefinitive(v, AnniDefinitivi)) continue;
            String Cat = Categoria(v);
            if (!Cat.equals("PF") && !Cat.equals("PC")) continue;
            boolean Automatica = Prestiti.IsRestituzione(v) && Derivati.Dati(v).containsKey(Prestiti.CHIAVE_AUTOMATICA_NEXO);
            if (!Automatica && !Libera(v, AnniDefinitivi)) continue;
            //Il debito estinto voluto: una moneta sola, diversa da quella che esce, e ogni prestito chiuso classificato come prestito
            String Moneta = null, Qta = null;
            Map<String, BigDecimal> PerMoneta = new LinkedHashMap<>();
            boolean TuttiPrestiti = true;
            for (Map.Entry<Prestito, BigDecimal> x : r.Chiusi.entrySet()) {
                PerMoneta.merge(x.getKey().Moneta.toUpperCase(Locale.ROOT), x.getValue(), BigDecimal::add);
                if (!Prestiti.IsPrestito(PerId.get(x.getKey().IdFondi))) TuttiPrestiti = false;
            }
            if (PerMoneta.size() == 1 && TuttiPrestiti) {
                Prestito Primo = r.Chiusi.keySet().iterator().next();
                if (!Primo.Moneta.equalsIgnoreCase(v[8].trim())) {
                    Moneta = Primo.Moneta;
                    Qta = PerMoneta.values().iterator().next().setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
                }
            }
            if (Moneta == null) {
                if (Automatica) {
                    //Non tocca più nessun prestito (o non si può più scrivere): torna un prelievo da classificare
                    v[5] = Cat.equals("PF") ? "PRELIEVO FIAT" : "PRELIEVO CRYPTO";
                    v[18] = "";
                    Prestiti.TogliDatiRegistro(v);
                    NumTolte++;
                }
                continue;
            }
            String[] Gia = Automatica ? Prestiti.DebitoRestituzione(v) : null;
            if (Gia != null && Gia[0].equalsIgnoreCase(Moneta) && new BigDecimal(Gia[1]).compareTo(new BigDecimal(Qta)) == 0) continue;
            v[5] = GUI_ClassificazioneMovimento.CAMPO5_RESTITUZIONE_PRESTITO;
            v[17] = "";
            v[18] = GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO;
            v[19] = "";
            v[20] = "";
            Prestiti.ImpostaChiusura(v, Moneta, Qta, null, null);
            Map<String, String> d = Derivati.Dati(v);
            d.put(Prestiti.CHIAVE_AUTOMATICA_NEXO, "1");
            Derivati.ImpostaDati(v, d);
            NumRestituzioni++;
        }
        return new Esito(NumPrestiti, NumRestituzioni, NumTolte);
    }

    /** Vero per una riga che c'è, non è classificata e non è in un anno con una dichiarazione definitiva. */
    private static boolean Libera(String[] v, Set<String> AnniDefinitivi) {
        if (v == null || v.length <= 35 || (v[18] != null && !v[18].isBlank())) return false;
        return !NelleDefinitive(v, AnniDefinitivi);
    }

    private static boolean NelleDefinitive(String[] v, Set<String> AnniDefinitivi) {
        String Anno = v[1] != null && v[1].length() >= 4 ? v[1].substring(0, 4) : "";
        return AnniDefinitivi != null && AnniDefinitivi.contains(Anno);
    }

    private static String Categoria(String[] v) {
        String id = v[0] == null ? "" : v[0];
        return id.substring(id.lastIndexOf('_') + 1).trim().toUpperCase(Locale.ROOT);
    }

    private static BigDecimal NumeroRiga(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim()).abs();
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    // ------------------------------------------------------------------------------------------------------- dopo l'importazione

    /**
     * Dopo un'importazione Nexo: legge le righe di tutti i CSV Nexo conservati più il file appena importato, calcola il piano e
     * classifica le righe libere dell'archivio. Gira anche con zero movimenti aggiunti, così reimportare il file classifica i movimenti
     * importati prima. @return quante righe ha classificato
     */
    static int ClassificaDopoImport(String FileImportato) {
        Piano p = Calcola(RigheConservate(FileImportato));
        if (p.Prestiti().isEmpty()) return 0;
        Esito e = Applica(p, Principale.MappaCryptoWallet, Principale_Derivati.AnniConDefinitiva.get());
        PrestitiImportazione += e.Prestiti();
        RestituzioniImportazione += e.Restituzioni();
        TolteImportazione += e.Tolte();
        System.out.println("NexoCreditLine: " + p.Prestiti().size() + " prestiti dal fido, debito iniziale stimato " + p.DebitoIniziale().toPlainString()
                + ", debito finale " + p.DebitoFinale().toPlainString() + ", classificati " + e.Prestiti() + " prestiti e " + e.Restituzioni()
                + " restituzioni, tolte " + e.Tolte());
        return e.Prestiti() + e.Restituzioni() + e.Tolte();
    }

    /**
     * Proposta del debito estinto per un prelievo Nexo classificato a mano come restituzione: la parte del rimborso che la regola dà ai
     * prestiti, dai CSV conservati. @return {moneta, quantità}, {@code null} se la riga non è un rimborso del fido che il calcolo conosce
     */
    static String[] PropostaDebito(String[] v) {
        if (v == null || v.length <= 24 || v[24] == null || v[24].isBlank() || !EXCHANGE.equalsIgnoreCase(v[3] == null ? "" : v[3].trim())) return null;
        Piano p = Calcola(RigheConservate(null));
        for (Rimborso r : p.Rimborsi()) {
            if (!v[24].trim().equals(r.IdUscita)) continue;
            if (r.Chiusi.isEmpty()) return new String[]{"", ""};
            Map<String, BigDecimal> PerMoneta = new LinkedHashMap<>();
            for (Map.Entry<Prestito, BigDecimal> x : r.Chiusi.entrySet()) PerMoneta.merge(x.getKey().Moneta, x.getValue(), BigDecimal::add);
            Map.Entry<String, BigDecimal> m = PerMoneta.entrySet().iterator().next();
            return new String[]{m.getKey(), m.getValue().setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()};
        }
        return null;
    }

    /** Righe già lette per documento conservato: un documento non cambia mai (il registro lo riconosce dall'impronta). */
    private static final Map<Integer, List<Riga>> LETTI = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Le righe di tutti i CSV Nexo conservati fra i documenti di origine, più quelle del file indicato (può essere {@code null}). Le
     * usano anche la scheda Carte ({@link Principale_Carte#DaNexo}) e la finestra di chiusura: ogni documento si legge una volta sola.
     */
    static List<Riga> RigheConservate(String FileImportato) {
        List<Riga> Righe = new ArrayList<>();
        try {
            for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) {
                if (d.Origine == null || !d.Origine.startsWith(PREFISSO_CONFIG)) continue;
                List<Riga> Gia = LETTI.get(d.Id);
                if (Gia == null) {
                    File f = DocumentiFonte.FileConservato(d.Id);
                    if (f == null || !f.isFile()) continue;
                    try (InputStream in = new GZIPInputStream(new FileInputStream(f));
                         Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                        Gia = List.copyOf(LeggiCsv(r));
                    }
                    LETTI.put(d.Id, Gia);
                }
                Righe.addAll(Gia);
            }
        } catch (IOException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        if (FileImportato != null) {
            try (Reader r = new InputStreamReader(new FileInputStream(FileImportato), StandardCharsets.UTF_8)) {
                Righe.addAll(LeggiCsv(r));
            } catch (IOException ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }
        return Righe;
    }

    /** Paragrafo del resoconto dell'importazione, vuoto se non ha classificato niente. */
    static String TestoResoconto() {
        if (PrestitiImportazione + RestituzioniImportazione + TolteImportazione <= 0) return "";
        String Tolte = TolteImportazione <= 0 ? "" : "<br><center>" + TolteImportazione + (TolteImportazione == 1 ? " restituzione classificata in"
                + " un'importazione precedente non tocca più nessun prestito ed è tornata un prelievo da classificare."
                : " restituzioni classificate in importazioni precedenti non toccano più nessun prestito e sono tornate prelievi da classificare.");
        return "<b><center>CREDIT LINE NEXO : " + PrestitiImportazione + " PRESTITI E " + RestituzioniImportazione + " RESTITUZIONI CLASSIFICATI</b><br><br>"
                + "<center>I fondi presi dal fido sono classificati come prestito, gli euro che saldano il debito come restituzione.<br>"
                + "<center>Ogni rimborso salda prima il debito più vecchio, spese della carta comprese: la parte che tocca a un prestito"
                + " è il suo debito estinto.<br>"
                + "<center>Il conteggio comprende anche i movimenti che erano già in archivio." + Tolte;
    }
}
