package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Controllo;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.EsitoRipristino;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Gruppo;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Manifest;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Che cosa racconta la pagina <i>Backup e ripristino</i> ({@link GUI_Backup_Pannello}, 27/12/2026): i backup, che cosa è cambiato da allora, che cosa succede a ripristinarne uno e com'è andata.
 * Senza Swing. Il motore è {@link Backup_Restore}.
 */
final class Principale_BackupVista {

    private Principale_BackupVista() {
    }

    static String Numero(long n) {
        return Principale_SituazioneImport.Numero(n);
    }

    /** {@code oggi}, {@code ieri}, {@code 8 giorni fa}. @param iso comincia con {@code yyyy-MM-dd} */
    static String Quando(String iso, LocalDate oggi) {
        try {
            long g = ChronoUnit.DAYS.between(LocalDate.parse(iso.substring(0, 10)), oggi);
            return g == 0 ? "oggi" : g == 1 ? "ieri" : g > 1 ? g + " giorni fa" : Data(iso);
        } catch (RuntimeException e) {
            return "-";
        }
    }

    static String Data(String iso) {
        return iso == null || iso.length() < 10 ? "" : FunzioniDate.DataItaliana(iso.substring(0, 10));
    }

    static String Ora(String iso) {
        return iso == null || iso.length() < 16 ? "" : iso.substring(11, 16);
    }

    /** Il più recente dei movimenti, adesso rispetto ad allora. */
    static String DaAllora(int allora, int adesso) {
        int d = adesso - allora;
        return d == 0 ? "gli stessi movimenti di adesso" : d > 0 ? "da allora " + Principale_OpzioniVista.Movimenti(d) + " in più" : "adesso " + Principale_OpzioniVista.Movimenti(-d) + " in meno";
    }

    /** Quanti movimenti ci sono davvero dentro: lo dice la lettura del file, se è già stata fatta. */
    static int Movimenti(Manifest m, Controllo c) {
        return c != null && c.Integro() && c.Movimenti() >= 0 ? c.Movimenti() : m.MovimentiTotali;
    }

    // ------------------------------------------------------------------------------------------------ che cosa è cambiato da allora

    record DaWallet(String wallet, int allora, int adesso) {
        int Differenza() {
            return adesso - allora;
        }
    }

    /** Prima i wallet cambiati di più. */
    static List<DaWallet> PerWallet(Map<String, Integer> allora, Map<String, Integer> adesso) {
        Set<String> tutti = new TreeSet<>(allora.keySet());
        tutti.addAll(adesso.keySet());
        List<DaWallet> l = new ArrayList<>();
        for (String w : tutti) l.add(new DaWallet(w, allora.getOrDefault(w, 0), adesso.getOrDefault(w, 0)));
        l.sort(Comparator.comparing((DaWallet d) -> -Math.abs(d.Differenza())).thenComparing(d -> -d.adesso));
        return l;
    }

    /**
     * Che cosa succederebbe ai movimenti tornando a quelli di allora.
     *
     * @param n vedi {@link MovimentiDaSalvare#Rispetto}
     */
    static Fatto Movimenti(int[] n, boolean backup) {
        String dove = backup ? "nel backup" : "nella copia";
        List<String> altro = new ArrayList<>();
        if (n[1] > 0) altro.add(n[1] == 1 ? "Ne torna 1 che adesso non c'è." : "Ne tornano " + Numero(n[1]) + " che adesso non ci sono.");
        if (n[2] > 0) altro.add(n[2] == 1 ? "1 torna com'era allora." : Numero(n[2]) + " tornano com'erano allora.");
        if (n[0] > 0) {
            altro.add(0, n[0] == 1 ? "C'è adesso e " + dove + " no." : "Ci sono adesso e " + dove + " no.");
            return new Fatto(n[0] == 1 ? "Sparisce 1 movimento" : "Spariscono " + Numero(n[0]) + " movimenti", String.join("\n", altro));
        }
        if (altro.isEmpty()) return new Fatto("I movimenti sono gli stessi", "Non ne sparisce e non ne torna nessuno.");
        return new Fatto("Non sparisce nessun movimento", String.join("\n", altro));
    }

    // ------------------------------------------------------------------------------------------------ un backup

    /** Che cosa contiene, voce e quantità. Una quantità vuota vuol dire che non c'è. */
    static List<String[]> Contenuto(Manifest m, Controllo c) {
        List<String[]> l = new ArrayList<>();
        l.add(new String[] {"Movimenti", Numero(Movimenti(m, c))});
        l.add(new String[] {"Documenti di origine", m.Documenti == 0 ? "" : Numero(m.Documenti)});
        l.add(new String[] {"Dichiarazioni archiviate", m.Dichiarazioni == 0 ? "" : Numero(m.Dichiarazioni)});
        int cdc = CryptoCom(c);
        l.add(new String[] {"Carta e Fiat Wallet Crypto.com", c == null ? "Sì" : cdc == 0 ? "" : Principale_PulizieVista.Righe(cdc)});
        l.add(new String[] {"Gruppi, opzioni e prezzi a mano", "Sì"});
        l.add(new String[] {"Prezzi di mercato", switch (m.LivelloPrezzi) {
            case "completi" -> "Tutti";
            case "assenti", "" -> "";
            default -> "Quelli dei quadri";
        }});
        l.add(new String[] {"Chiavi API", m.ChiaviApi ? "Sì, in chiaro" : ""});
        return l;
    }

    private static int CryptoCom(Controllo c) {
        if (c == null) return -1;
        return c.righe().getOrDefault(new java.io.File(VarStatiche.getFile_CDCCardWallet()).getName(), 0) + c.righe().getOrDefault(new java.io.File(VarStatiche.getFile_CDCFiatWallet()).getName(), 0);
    }

    /**
     * Che cosa ha detto il controllo del file.
     *
     * @param c {@code null} mentre si legge
     */
    static List<Fatto> Controllo(Manifest m, Controllo c, Backup_Compatibilita.Verdetto v, Dichiarazioni.Dichiarazione d) {
        List<Fatto> l = new ArrayList<>();
        if (c == null) l.add(new Fatto("Sto leggendo il file", ""));
        else if (!c.Integro()) l.add(new Fatto("Il file non si legge tutto", c.errore() + "\nNon si può ripristinare."));
        else l.add(new Fatto("Il file si legge fino in fondo", "Controllato adesso, aprendo ogni sua parte."));
        if (c != null && c.Integro() && c.Movimenti() >= 0 && c.Movimenti() != m.MovimentiTotali) l.add(new Fatto("Dentro ci sono " + Principale_OpzioniVista.Movimenti(c.Movimenti()) + ", non " + Numero(m.MovimentiTotali),
                "Quando è stato fatto ce n'erano di non salvati, e il programma di allora contava anche quelli."));
        if (m.NonSalvati > 0) l.add(new Fatto(m.NonSalvati == 1 ? "1 modifica non era salvata" : Numero(m.NonSalvati) + " modifiche non erano salvate", "Quando è stato fatto. Qui dentro non " + (m.NonSalvati == 1 ? "c'è." : "ci sono.")));
        if (!v.Ripristinabile()) l.add(new Fatto("Questa versione non lo può ripristinare", Pulito(v.Errori)));
        else if (!v.Avvisi.isEmpty()) l.add(new Fatto("Si può ripristinare, ma non tutto torna uguale", Pulito(v.Avvisi)));
        else if (c == null || c.Integro()) l.add(new Fatto("Va bene per questa versione", "Si può ripristinare tutto quello che contiene."));
        if (d != null) l.add(new Fatto("Serve alla dichiarazione " + d.Descrizione(), "È il backup fatto quando l'hai segnata come presentata."));
        return l;
    }

    /** Gli avvisi di compatibilità nascono per un dialogo, con lo spazio prima dei due punti. */
    private static String Pulito(List<String> avvisi) {
        return String.join("\n", avvisi).replace(" : ", ": ");
    }

    // ------------------------------------------------------------------------------------------------ prima di ripristinare

    /**
     * Una riga del confronto fra adesso e il backup.
     *
     * @param presente il backup ha questi dati
     * @param scelto   se all'inizio è accesa: le chiavi API no, quelle in uso di solito sono più recenti
     */
    record Voce(Gruppo gruppo, String nome, String adesso, String nel, boolean presente, boolean scelto) {
        boolean Diversa() {
            return presente && !adesso.equals(nel) && !adesso.equals(SI_AGGIUNGONO) && !nel.equals(UGUALI);
        }
    }

    private static final String SI_AGGIUNGONO = "Si aggiungono", UGUALI = "Uguali";

    static List<Voce> Voci(Manifest m, Controllo c) {
        Set<Gruppo> presenti = m.GruppiPresenti();
        List<Voce> l = new ArrayList<>();
        for (Gruppo g : Gruppo.values()) {
            String nome, adesso, nel;
            switch (g) {
                case MOVIMENTI -> {
                    nome = "Movimenti e documenti";
                    adesso = Numero(Principale.MappaCryptoWallet.size());
                    nel = Numero(Movimenti(m, c));
                }
                case CDC -> {
                    nome = "Carta e Fiat Wallet Crypto.com";
                    adesso = Principale_PulizieVista.Righe(Righe(VarStatiche.getFile_CDCCardWallet()) + Righe(VarStatiche.getFile_CDCFiatWallet()));
                    nel = c == null ? "Ci sono" : Principale_PulizieVista.Righe(CryptoCom(c));
                }
                case OPZIONI_CALCOLO -> {
                    nome = "Opzioni di calcolo";
                    int diverse = OpzioniDiverse(m);
                    adesso = "";
                    nel = diverse == 0 ? UGUALI : diverse == 1 ? "1 diversa" : diverse + " diverse";
                }
                case GRUPPI_WALLET -> {
                    nome = "Gruppi wallet ed E-Money";
                    adesso = Quante("wallet", DatabaseH2.connectionPersonale, "WALLETGRUPPO");
                    nel = Quante("wallet", m, "personale/WALLETGRUPPO");
                }
                case PREZZI_PERSONALIZZATI -> {
                    nome = "Prezzi scritti a mano";
                    adesso = Quante("", DatabaseH2.connectionPersonale, "PrezziNew");
                    nel = Quante("", m, "personale/PrezziNew");
                }
                case PREZZI -> {
                    nome = "Prezzi di mercato";
                    adesso = SI_AGGIUNGONO;
                    nel = Numero(m.RighePrezzi);
                }
                case SCAM_DEFI -> {
                    nome = "Token scam e nomi cambiati";
                    adesso = Quante("", DatabaseH2.connection, "RINOMINATOKEN");
                    nel = Quante("", m, "principale/RINOMINATOKEN");
                }
                case CHIAVI_API -> {
                    nome = "Chiavi API";
                    adesso = "Quelle di adesso";
                    nel = "Quelle di allora";
                }
                default -> {
                    nome = "Token già controllati";
                    adesso = Quante("", DatabaseH2.connection, "GOPLUSSECURITY");
                    nel = Quante("", m, "principale/GOPLUSSECURITY");
                }
            }
            boolean c0 = presenti.contains(g);
            l.add(new Voce(g, nome, adesso, c0 ? nel : "Non ci sono", c0, c0 && g != Gruppo.CHIAVI_API));
        }
        return l;
    }

    private static String Quante(String che, int n) {
        return Numero(n) + (che.isEmpty() ? "" : " " + che);
    }

    private static String Quante(String che, Manifest m, String tabella) {
        Backup_Restore.TabellaSalvata t = m.Tabelle.get(tabella);
        return Quante(che, t == null ? 0 : t.Righe);
    }

    private static String Quante(String che, Connection c, String tabella) {
        if (c == null) return "";
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + tabella)) {
            r.next();
            return Quante(che, r.getInt(1));
        } catch (SQLException e) {
            LoggerGC.ScriviErrore(e);
            return "";
        }
    }

    private static int Righe(String file) {
        try (java.util.stream.Stream<String> s = java.nio.file.Files.lines(java.nio.file.Path.of(file), java.nio.charset.Charset.defaultCharset())) {
            return (int) s.count();
        } catch (java.io.IOException | java.io.UncheckedIOException e) {
            return 0;
        }
    }

    /**
     * Quante scelte delle pagine di <i>Opzioni</i> che cambiano i calcoli sono diverse nel backup. Un'opzione che il backup non ha torna a quella di norma, perché il ripristino svuota la tabella.
     */
    static int OpzioniDiverse(Manifest m) {
        Map<String, String> allora = new java.util.HashMap<>();
        for (String k : DatabaseH2.Pers_Opzioni_Tutte()) allora.put(k, null);
        allora.putAll(m.Impostazioni);
        int n = 0;
        for (Principale_OpzioniVista.Pagina p : Principale_OpzioniVista.Pagina.values()) for (Principale_OpzioniVista.Voce v : Principale_OpzioniVista.Voci(p)) {
            String adesso = Principale_OpzioniVista.Valore(v.id());
            if (!java.util.Objects.equals(adesso, DatabaseH2.ConOpzioni(allora, () -> Principale_OpzioniVista.Valore(v.id())))) n++;
        }
        return n;
    }

    /**
     * Che cosa succede ripristinando.
     *
     * @param movimenti vedi {@link MovimentiDaSalvare#Rispetto}, {@code null} se non si sono potuti leggere
     */
    static List<Fatto> PrimaDiRipristinare(Manifest m, Set<Gruppo> scelti, int[] movimenti, Backup_Compatibilita.Verdetto v) {
        List<Fatto> l = new ArrayList<>();
        l.add(new Fatto("Prima il programma fa un backup di com'è adesso", "Se non ci riesce si ferma, e non cambia niente."));
        if (scelti.contains(Gruppo.MOVIMENTI) && movimenti != null) l.add(Movimenti(movimenti, true));
        l.add(new Fatto("Le dichiarazioni archiviate restano tutte", "Si aggiungono solo quelle che ti mancano."));
        Set<Gruppo> mancano = Backup_Restore.GruppiMancantiPerVerifica(scelti, true);
        if (scelti.contains(Gruppo.MOVIMENTI) && !mancano.isEmpty()) l.add(new Fatto("Dopo non si potrà controllare se i calcoli tornano", "I movimenti sono quelli di allora, ma non rimetti " + Nomi(mancano) + "."));
        if (scelti.contains(Gruppo.MOVIMENTI) && !scelti.contains(Gruppo.OPZIONI_CALCOLO) && DeduzioneCommissioni.TornaSuMai(m.Impostazioni))
            l.add(new Fatto("La deduzione delle commissioni torna su «Mai»", "Era così in questo backup.\n«Fino al 2022» l'aveva scelta il programma, perché l'installazione è nuova."));
        if (scelti.contains(Gruppo.CHIAVI_API)) l.add(new Fatto("Le chiavi API di adesso vengono sostituite", "Se nel frattempo le hai cambiate, quelle del backup possono non funzionare più."));
        if (!v.Avvisi.isEmpty()) l.add(new Fatto("Non tutto torna uguale", Pulito(v.Avvisi)));
        return l;
    }

    private static String Nomi(Collection<Gruppo> gruppi) {
        List<String> l = new ArrayList<>();
        for (Gruppo g : gruppi) l.add(switch (g) {
            case OPZIONI_CALCOLO -> "le opzioni di calcolo";
            case GRUPPI_WALLET -> "i gruppi wallet";
            case PREZZI_PERSONALIZZATI -> "i prezzi scritti a mano";
            default -> "i movimenti";
        });
        return Principale_PulizieVista.Congiungi(l);
    }

    // ------------------------------------------------------------------------------------------------ dopo un ripristino

    record Risultato(Colore colore, String titolo, String testo) {
    }

    /**
     * Com'è andato un ripristino arrivato in fondo. Le parti non riuscite si dicono sempre: fino alla 1.0.67 con una tabella rifiutata il programma diceva «ripristinati correttamente» (B47).
     *
     * @param del      la data del backup
     * @param impronta quella dei movimenti ricalcolati adesso
     */
    static Risultato DopoIlRipristino(EsitoRipristino e, String del, String impronta) {
        String titolo = "Ripristinato il backup del " + del + ".";
        List<String> righe = new ArrayList<>();
        Colore colore = Colore.VERDE;
        if (!e.Avvisi.isEmpty()) {
            titolo = "Il backup del " + del + " non è tornato tutto.";
            colore = Colore.ROSSO;
            righe.addAll(e.Avvisi);
        }
        if (e.MovimentiRipristinati && !e.ImprontaAttesa.isBlank()) {
            if (!e.VerificaMancanti.isEmpty()) {
                righe.add("I calcoli non si possono confrontare con quelli di allora: non hai rimesso " + Nomi(e.VerificaMancanti) + ".");
            } else if (e.ImprontaAttesa.equals(impronta)) {
                righe.add("I calcoli coincidono con quelli di allora.");
            } else {
                if (colore == Colore.VERDE) colore = Colore.ARANCIO;
                righe.add("I calcoli non coincidono con quelli di allora. Di solito è un prezzo trovato da un'altra parte" + (!e.PrezziNellArchivio ? ": questo backup non contiene i prezzi di mercato."
                        : !e.PrezziRipristinati ? ": non hai rimesso i prezzi di mercato." : "."));
                righe.add("Controlla i quadri prima di usarli.");
            }
        }
        if (e.DeduzioneTolta) righe.add("La deduzione delle commissioni è tornata su «Mai», com'era in quel backup. Si cambia in «Opzioni di calcolo».");
        return new Risultato(colore, titolo, String.join("\n", righe));
    }

    /** Le voci che si trovano con <i>Vai a</i>. */
    static Map<String, String> VociVaiA() {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        m.put("Fai un backup", "copia di sicurezza salva archivio esegui");
        m.put("Importa un backup", "carica zip altro computer");
        m.put("Tornare ai movimenti di prima", "copie dei movimenti ultimo salva versione");
        return m;
    }
}
