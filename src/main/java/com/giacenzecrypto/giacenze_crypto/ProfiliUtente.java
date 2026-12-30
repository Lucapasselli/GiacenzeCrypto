package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * I profili utente: più contribuenti nella stessa installazione, uno aperto per volta, con il database dei prezzi in
 * comune (decisioni in {@code nocommit/Documentazione/Analisi_Profili_Utenti.md}).
 *
 * <p>Un profilo è una cartella con i dati del contribuente (movimenti, {@code personale.mv.db}, {@code database.mv.db},
 * documenti di origine, dichiarazioni, backup, log). Il profilo <b>predefinito</b> è la cartella comune stessa, quindi
 * chi non crea profili non ha niente di diverso da prima e il file {@value #FILE_REGISTRO} non esiste nemmeno. I profili
 * aggiunti stanno in {@value #CARTELLA_PROFILI}{@code <id>/}: l'id è generato ({@code p-AAAAMMGG-xxxx}), il nome scritto
 * dall'utente vive solo nel registro, così non finisce mai in un percorso (niente accenti, spazi, {@code ..}, né la
 * parola {@code HOME}, che {@code Giacenze_Crypto.setWorkDir} sostituirebbe).
 *
 * <p>Cambiare profilo vuol dire riavviare il programma ({@link RiavvioProgramma}, argomento {@value #ARGOMENTO}): lo
 * stato dell'applicazione è quasi tutto statico e un cambio a caldo rischierebbe di portare dati di un contribuente nei
 * calcoli di un altro.
 *
 * <p>Logica senza Swing: la pagina è {@link GUI_Profili_Pannello}. Il <b>nome</b> di un profilo può essere quello di una persona:
 * non va mai nel log (che si invia con <i>Invia log</i>), solo l'id.
 */
final class ProfiliUtente {

    private ProfiliUtente() {
    }

    /** Il registro, nella cartella comune. */
    static final String FILE_REGISTRO = "profili.json";
    /** Dove stanno i profili aggiunti, dentro la cartella comune. */
    static final String CARTELLA_PROFILI = "Profili/";
    /** Id del profilo predefinito (la cartella comune). */
    static final String ID_PREDEFINITO = "predefinito";
    /** Nome iniziale del profilo predefinito, rinominabile. */
    static final String NOME_PREDEFINITO = "Profilo principale";
    /** Argomento di avvio che sceglie il profilo (l'id segue). */
    static final String ARGOMENTO = "--profilo";
    /** File di semina nella cartella di un profilo nuovo: le preferenze copiate, applicate alla prima apertura. */
    static final String FILE_SEMINA = "semina.json";
    /** Lunghezza massima del nome. */
    static final int NOME_MAX = 60;
    /** Lunghezza massima di nome e cognome del contribuente. */
    static final int INTESTATARIO_MAX = 60;
    /** Lunghezza massima del codice fiscale (16 in Italia, più larga per i codici esteri). */
    static final int CODICE_FISCALE_MAX = 20;
    /** Lunghezza massima delle note. */
    static final int NOTE_MAX = 2000;

    // =================================================================================================
    // REGISTRO
    // =================================================================================================

    /**
     * Un profilo del registro.
     *
     * @param cartella percorso relativo alla cartella comune, con la barra finale; vuoto per il predefinito
     * @param ultimoUso millisecondi dell'ultima apertura, {@code 0} se mai aperto
     */
    record Profilo(String id, String nome, String cartella, long creato, long ultimoUso, DatiContribuente dati) {

        Profilo(String id, String nome, String cartella, long creato, long ultimoUso) {
            this(id, nome, cartella, creato, ultimoUso, DatiContribuente.VUOTI);
        }

        boolean predefinito() {
            return ID_PREDEFINITO.equals(id);
        }

        Profilo conNome(String nuovoNome) {
            return new Profilo(id, nuovoNome, cartella, creato, ultimoUso, dati);
        }

        Profilo conUltimoUso(long istante) {
            return new Profilo(id, nome, cartella, creato, istante, dati);
        }

        Profilo conDati(DatiContribuente nuovi) {
            return new Profilo(id, nome, cartella, creato, ultimoUso, nuovi);
        }
    }

    /**
     * Dati anagrafici facoltativi del contribuente, quelli che il modello F24 chiede oltre a nome e codice fiscale: data e luogo di
     * nascita, sesso, domicilio fiscale. Stanno nel registro dei profili come il resto dell'anagrafica: <b>nessun calcolo li legge</b>,
     * non entrano nei backup né nelle dichiarazioni, e non vanno mai nel log. Servono solo a precompilare il modello F24.
     * {@code dataNascita} è {@code aaaa-mm-gg} o vuota, {@code sesso} è {@code M}, {@code F} o vuoto, le province hanno due lettere
     * maiuscole (per l'estero {@code EE}).
     */
    record DatiAnagrafici(String dataNascita, String sesso, String comuneNascita, String provinciaNascita,
            String comuneDomicilio, String provinciaDomicilio, String indirizzo) {

        static final DatiAnagrafici VUOTI = new DatiAnagrafici("", "", "", "", "", "", "");

        DatiAnagrafici {
            dataNascita = dataNascita == null ? "" : dataNascita;
            sesso = sesso == null ? "" : sesso;
            comuneNascita = comuneNascita == null ? "" : comuneNascita;
            provinciaNascita = provinciaNascita == null ? "" : provinciaNascita;
            comuneDomicilio = comuneDomicilio == null ? "" : comuneDomicilio;
            provinciaDomicilio = provinciaDomicilio == null ? "" : provinciaDomicilio;
            indirizzo = indirizzo == null ? "" : indirizzo;
        }

        boolean vuoti() {
            return equals(VUOTI);
        }

        /** @return la data di nascita, {@code null} se manca o non è leggibile */
        java.time.LocalDate nascita() {
            try {
                return dataNascita.isEmpty() ? null : java.time.LocalDate.parse(dataNascita);
            } catch (java.time.format.DateTimeParseException e) {
                return null;
            }
        }
    }

    /**
     * Anagrafica facoltativa del contribuente a cui appartiene il profilo. Sta nel registro (cartella comune), non nei
     * database del profilo: <b>nessun calcolo la legge</b> e non entra nei backup. Nome, cognome e codice fiscale finiscono
     * come fotografia nelle dichiarazioni generate (copertina e piede dei PDF, Excel, manifest fuori dall'impronta); le note
     * mai, e mai nei manuali. Mai nel log.
     */
    record DatiContribuente(String nome, String cognome, String codiceFiscale, String note, DatiAnagrafici anagrafica) {

        static final DatiContribuente VUOTI = new DatiContribuente("", "", "", "");

        DatiContribuente {
            nome = nome == null ? "" : nome;
            cognome = cognome == null ? "" : cognome;
            codiceFiscale = codiceFiscale == null ? "" : codiceFiscale;
            note = note == null ? "" : note;
            anagrafica = anagrafica == null ? DatiAnagrafici.VUOTI : anagrafica;
        }

        /** Senza dati anagrafici: come prima che esistessero. */
        DatiContribuente(String nome, String cognome, String codiceFiscale, String note) {
            this(nome, cognome, codiceFiscale, note, DatiAnagrafici.VUOTI);
        }

        /** @return "Cognome Nome", vuoto se mancano entrambi */
        String intestatario() {
            return (cognome + " " + nome).trim();
        }

        /**
         * @return la riga che i documenti stampati riportano: {@code Contribuente: Cognome Nome - Codice fiscale: XXX}, con
         *         solo le parti compilate, vuota se non c'è né intestatario né codice fiscale. Le note non ci sono mai.
         */
        String riga() {
            String i = intestatario();
            if (i.isEmpty() && codiceFiscale.isEmpty()) {
                return "";
            }
            return (i.isEmpty() ? "" : "Contribuente: " + i)
                    + (i.isEmpty() || codiceFiscale.isEmpty() ? "" : " - ")
                    + (codiceFiscale.isEmpty() ? "" : "Codice fiscale: " + codiceFiscale);
        }
    }

    /**
     * Il contenuto di {@value #FILE_REGISTRO}.
     *
     * <p>{@code leggibile == false} vuol dire che il file c'è ma non si è riuscito a leggerlo: l'elenco contiene solo il
     * predefinito e il registro <b>non si riscrive mai</b> (altrimenti ogni profilo aggiunto sparirebbe dall'elenco).
     */
    static final class Registro {

        final List<Profilo> profili = new ArrayList<>();
        String ultimo = ID_PREDEFINITO;
        boolean leggibile = true;
        boolean esisteFile;

        Profilo Trova(String id) {
            for (Profilo p : profili) {
                if (p.id().equals(id)) {
                    return p;
                }
            }
            return null;
        }

        List<Profilo> Elenco() {
            return Collections.unmodifiableList(profili);
        }
    }

    private static Profilo Predefinito() {
        return new Profilo(ID_PREDEFINITO, NOME_PREDEFINITO, "", 0, 0);
    }

    /** Legge il registro della cartella comune. Senza file: il solo profilo predefinito. Non lancia mai. */
    static Registro Leggi(String CartellaComune) {
        Registro r = new Registro();
        Path f = Paths.get(CartellaComune, FILE_REGISTRO);
        if (!Files.isRegularFile(f)) {
            r.profili.add(Predefinito());
            return r;
        }
        r.esisteFile = true;
        try {
            JSONObject o = new JSONObject(Files.readString(f, StandardCharsets.UTF_8));
            JSONArray a = o.getJSONArray("profili");
            for (int i = 0; i < a.length(); i++) {
                JSONObject p = a.getJSONObject(i);
                String id = p.getString("id");
                String cartella = ID_PREDEFINITO.equals(id) ? "" : p.getString("cartella");
                if (!ID_PREDEFINITO.equals(id) && !CartellaValida(cartella)) {
                    throw new JSONException("cartella non valida per il profilo " + id);
                }
                if (r.Trova(id) == null) {
                    r.profili.add(new Profilo(id, p.optString("nome", id), cartella, p.optLong("creato", 0), p.optLong("ultimoUso", 0),
                            new DatiContribuente(p.optString("nomeContribuente", ""), p.optString("cognomeContribuente", ""),
                                    p.optString("codiceFiscale", ""), p.optString("note", ""),
                                    new DatiAnagrafici(p.optString("dataNascita", ""), p.optString("sesso", ""),
                                            p.optString("comuneNascita", ""), p.optString("provinciaNascita", ""),
                                            p.optString("comuneDomicilio", ""), p.optString("provinciaDomicilio", ""),
                                            p.optString("indirizzoDomicilio", "")))));
                }
            }
            if (r.Trova(ID_PREDEFINITO) == null) {
                r.profili.add(0, Predefinito());
            }
            String ultimo = o.optString("ultimo", ID_PREDEFINITO);
            r.ultimo = r.Trova(ultimo) != null ? ultimo : ID_PREDEFINITO;
        } catch (IOException | JSONException ex) {
            LoggerGC.ScriviErrore(ex);
            r.profili.clear();
            r.profili.add(Predefinito());
            r.ultimo = ID_PREDEFINITO;
            r.leggibile = false;
        }
        return r;
    }

    /** Solo cartelle generate da qui: {@code Profili/<id>/} con l'id fatto di lettere minuscole, cifre e trattini. */
    static boolean CartellaValida(String Cartella) {
        return Cartella != null && Cartella.matches("Profili/[a-z0-9-]{1,40}/");
    }

    /**
     * Scrive il registro (file temporaneo e rinomina, così un'interruzione non lascia un file a metà).
     *
     * @return {@code false} se il registro letto non era leggibile (non si riscrive) o in caso di errore (nel log)
     */
    static boolean Scrivi(String CartellaComune, Registro R) {
        if (!R.leggibile) {
            return false;
        }
        JSONObject o = new JSONObject();
        o.put("formato", 1);
        o.put("ultimo", R.ultimo);
        JSONArray a = new JSONArray();
        for (Profilo p : R.profili) {
            JSONObject j = new JSONObject();
            j.put("id", p.id());
            j.put("nome", p.nome());
            j.put("cartella", p.cartella());
            j.put("creato", p.creato());
            j.put("ultimoUso", p.ultimoUso());
            //Le chiavi dell'anagrafica ci sono solo se compilate: un registro senza dati resta identico a quello di prima
            DatiContribuente d = p.dati();
            if (!d.nome().isEmpty()) {
                j.put("nomeContribuente", d.nome());
            }
            if (!d.cognome().isEmpty()) {
                j.put("cognomeContribuente", d.cognome());
            }
            if (!d.codiceFiscale().isEmpty()) {
                j.put("codiceFiscale", d.codiceFiscale());
            }
            if (!d.note().isEmpty()) {
                j.put("note", d.note());
            }
            DatiAnagrafici an = d.anagrafica();
            if (!an.dataNascita().isEmpty()) {
                j.put("dataNascita", an.dataNascita());
            }
            if (!an.sesso().isEmpty()) {
                j.put("sesso", an.sesso());
            }
            if (!an.comuneNascita().isEmpty()) {
                j.put("comuneNascita", an.comuneNascita());
            }
            if (!an.provinciaNascita().isEmpty()) {
                j.put("provinciaNascita", an.provinciaNascita());
            }
            if (!an.comuneDomicilio().isEmpty()) {
                j.put("comuneDomicilio", an.comuneDomicilio());
            }
            if (!an.provinciaDomicilio().isEmpty()) {
                j.put("provinciaDomicilio", an.provinciaDomicilio());
            }
            if (!an.indirizzo().isEmpty()) {
                j.put("indirizzoDomicilio", an.indirizzo());
            }
            a.put(j);
        }
        o.put("profili", a);
        Path f = Paths.get(CartellaComune, FILE_REGISTRO);
        Path tmp = Paths.get(CartellaComune, FILE_REGISTRO + ".tmp");
        try {
            Files.writeString(tmp, o.toString(2), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            }
            R.esisteFile = true;
            return true;
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    /** @return la cartella del profilo, con la barra finale */
    static String CartellaDi(String CartellaComune, Profilo P) {
        return CartellaComune + P.cartella();
    }

    /** @return il nome ripulito (spazi in testa e in coda), o {@code null} se vuoto o troppo lungo */
    static String NomeValido(String Nome) {
        if (Nome == null) {
            return null;
        }
        String n = Nome.trim().replaceAll("\\s+", " ");
        return n.isEmpty() || n.length() > NOME_MAX ? null : n;
    }

    /** @return {@code true} se un altro profilo (diverso da {@code TranneId}) ha già questo nome, senza badare alle maiuscole */
    static boolean NomeGiaUsato(Registro R, String Nome, String TranneId) {
        for (Profilo p : R.profili) {
            if (!p.id().equals(TranneId) && p.nome().equalsIgnoreCase(Nome)) {
                return true;
            }
        }
        return false;
    }

    private static final SecureRandom CASO = new SecureRandom();

    /** Un id nuovo, non presente nel registro né sul disco. */
    static String NuovoId(String CartellaComune, Registro R, LocalDate Oggi) {
        String data = Oggi.format(DateTimeFormatter.BASIC_ISO_DATE);
        for (int tentativo = 0; tentativo < 1000; tentativo++) {
            String id = "p-" + data + "-" + String.format("%04x", CASO.nextInt(0x10000));
            if (R.Trova(id) == null && !Files.exists(Paths.get(CartellaComune, CARTELLA_PROFILI, id))) {
                return id;
            }
        }
        throw new IllegalStateException("impossibile generare un id di profilo libero");
    }

    /**
     * Crea un profilo vuoto: la cartella e la voce nel registro (il predefinito ci entra anche lui se il registro non
     * esisteva). I database del profilo nascono alla prima apertura.
     *
     * @return il profilo creato
     * @throws IOException se il nome non è valido o già usato, se il registro non è leggibile, o se la cartella o il
     *         registro non si possono scrivere (il messaggio è per l'utente)
     */
    static Profilo Crea(String CartellaComune, String Nome) throws IOException {
        return Crea(CartellaComune, Nome, DatiContribuente.VUOTI);
    }

    /** Come {@link #Crea(String, String)}, con l'anagrafica del contribuente già ripulita da {@link #DatiValidi}. */
    static Profilo Crea(String CartellaComune, String Nome, DatiContribuente Dati) throws IOException {
        Registro r = Leggi(CartellaComune);
        if (!r.leggibile) {
            throw new IOException("Il registro dei profili (" + FILE_REGISTRO + ") non è leggibile, quindi non viene modificato.");
        }
        String nome = NomeValido(Nome);
        if (nome == null) {
            throw new IOException("Il nome del profilo è vuoto o più lungo di " + NOME_MAX + " caratteri.");
        }
        if (NomeGiaUsato(r, nome, null)) {
            throw new IOException("Esiste già un profilo con questo nome.");
        }
        String id = NuovoId(CartellaComune, r, LocalDate.now());
        String cartella = CARTELLA_PROFILI + id + "/";
        Files.createDirectories(Paths.get(CartellaComune, cartella));
        Profilo p = new Profilo(id, nome, cartella, System.currentTimeMillis(), 0, Dati == null ? DatiContribuente.VUOTI : Dati);
        r.profili.add(p);
        if (!Scrivi(CartellaComune, r)) {
            throw new IOException("Non è stato possibile scrivere il registro dei profili.");
        }
        System.out.println("Profili: creato il profilo " + id);
        return p;
    }

    /**
     * Disfa una creazione non finita (backup da ripristinare o semina non scritti): toglie il profilo dall'elenco e cancella
     * i soli file che la creazione mette nella cartella, poi la cartella se è rimasta vuota. Senza questo il profilo vuoto
     * restava in elenco e un nuovo tentativo con lo stesso nome era rifiutato. Non lancia: gli errori vanno nel log.
     */
    static void AnnullaCreazione(String CartellaComune, Profilo P) {
        try {
            RimuoviDallElenco(CartellaComune, P.id(), Aperto().id());
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        Path cartella = Paths.get(CartellaDi(CartellaComune, P));
        try {
            Files.deleteIfExists(cartella.resolve(FILE_RIPRISTINO));
            Files.deleteIfExists(cartella.resolve(FILE_SEMINA));
            Files.deleteIfExists(cartella);
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** Rinomina un profilo, compreso il predefinito. @throws IOException con un messaggio per l'utente */
    static void Rinomina(String CartellaComune, String Id, String Nome) throws IOException {
        Registro r = Leggi(CartellaComune);
        if (!r.leggibile) {
            throw new IOException("Il registro dei profili (" + FILE_REGISTRO + ") non è leggibile, quindi non viene modificato.");
        }
        String nome = NomeValido(Nome);
        if (nome == null) {
            throw new IOException("Il nome del profilo è vuoto o più lungo di " + NOME_MAX + " caratteri.");
        }
        if (NomeGiaUsato(r, nome, Id)) {
            throw new IOException("Esiste già un profilo con questo nome.");
        }
        Profilo vecchio = r.Trova(Id);
        if (vecchio == null) {
            throw new IOException("Il profilo non esiste più.");
        }
        r.profili.set(r.profili.indexOf(vecchio), vecchio.conNome(nome));
        if (!Scrivi(CartellaComune, r)) {
            throw new IOException("Non è stato possibile scrivere il registro dei profili.");
        }
    }

    /**
     * Ripulisce l'anagrafica: spazi ripetuti tolti, codice fiscale in maiuscolo senza spazi, a capo delle note
     * normalizzati.
     *
     * @return i dati ripuliti
     * @throws IOException con un messaggio per l'utente se un campo è troppo lungo o il codice fiscale ha caratteri non validi
     */
    static DatiContribuente DatiValidi(String Nome, String Cognome, String CodiceFiscale, String Note) throws IOException {
        return DatiValidi(Nome, Cognome, CodiceFiscale, Note, DatiAnagrafici.VUOTI);
    }

    /** Lunghezze massime dei dati anagrafici: quello che entra nello spazio del modello F24. */
    static final int COMUNE_MAX = 40, INDIRIZZO_MAX = 60;

    /**
     * Come {@link #DatiValidi(String, String, String, String)}, con i dati anagrafici del modello F24.
     * La data di nascita si scrive {@code gg/mm/aaaa} (o {@code aaaa-mm-gg}) e si conserva {@code aaaa-mm-gg}, il sesso è M o F,
     * le province sono due lettere.
     *
     * @throws IOException con un messaggio per l'utente se un campo non è valido
     */
    static DatiContribuente DatiValidi(String Nome, String Cognome, String CodiceFiscale, String Note, DatiAnagrafici Anagrafica)
            throws IOException {
        DatiContribuente base = DatiValidiBase(Nome, Cognome, CodiceFiscale, Note);
        DatiAnagrafici a = Anagrafica == null ? DatiAnagrafici.VUOTI : Anagrafica;
        String data = a.dataNascita().trim();
        if (!data.isEmpty()) {
            java.time.LocalDate d;
            try {
                d = data.matches("\\d{4}-\\d{2}-\\d{2}") ? java.time.LocalDate.parse(data)
                        : java.time.LocalDate.parse(data, java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")
                                .withResolverStyle(java.time.format.ResolverStyle.STRICT));
            } catch (java.time.format.DateTimeParseException e) {
                throw new IOException("La data di nascita si scrive giorno, mese e anno, per esempio 25/04/1980.");
            }
            if (d.isAfter(java.time.LocalDate.now()) || d.getYear() < 1900) {
                throw new IOException("La data di nascita non è plausibile.");
            }
            data = d.toString();
        }
        String sesso = a.sesso().trim().toUpperCase(java.util.Locale.ROOT);
        if (!sesso.isEmpty() && !sesso.equals("M") && !sesso.equals("F")) {
            throw new IOException("Il sesso si indica con M o F.");
        }
        String provNascita = Provincia(a.provinciaNascita(), "di nascita");
        String provDomicilio = Provincia(a.provinciaDomicilio(), "del domicilio fiscale");
        String comuneNascita = Testo(a.comuneNascita(), COMUNE_MAX, "Il comune di nascita");
        String comuneDomicilio = Testo(a.comuneDomicilio(), COMUNE_MAX, "Il comune del domicilio fiscale");
        String indirizzo = Testo(a.indirizzo(), INDIRIZZO_MAX, "L'indirizzo");
        return new DatiContribuente(base.nome(), base.cognome(), base.codiceFiscale(), base.note(),
                new DatiAnagrafici(data, sesso, comuneNascita, provNascita, comuneDomicilio, provDomicilio, indirizzo));
    }

    private static String Provincia(String valore, String di) throws IOException {
        String p = valore == null ? "" : valore.trim().toUpperCase(java.util.Locale.ROOT);
        if (!p.isEmpty() && !p.matches("[A-Z]{2}")) {
            throw new IOException("La provincia " + di + " si scrive con due lettere, per esempio MI (EE per l'estero).");
        }
        return p;
    }

    private static String Testo(String valore, int massimo, String cosa) throws IOException {
        String t = valore == null ? "" : valore.trim().replaceAll("\\s+", " ");
        if (t.length() > massimo) {
            throw new IOException(cosa + " non può superare " + massimo + " caratteri.");
        }
        return t;
    }

    private static DatiContribuente DatiValidiBase(String Nome, String Cognome, String CodiceFiscale, String Note) throws IOException {
        String nome = Nome == null ? "" : Nome.trim().replaceAll("\\s+", " ");
        String cognome = Cognome == null ? "" : Cognome.trim().replaceAll("\\s+", " ");
        String cf = CodiceFiscale == null ? "" : CodiceFiscale.replaceAll("\\s+", "").toUpperCase(java.util.Locale.ROOT);
        String note = Note == null ? "" : Note.replace("\r\n", "\n").replace('\r', '\n').strip();
        if (nome.length() > INTESTATARIO_MAX || cognome.length() > INTESTATARIO_MAX) {
            throw new IOException("Nome e cognome non possono superare " + INTESTATARIO_MAX + " caratteri.");
        }
        if (cf.length() > CODICE_FISCALE_MAX || !cf.matches("[A-Z0-9]*")) {
            throw new IOException("Il codice fiscale ha lettere e cifre, senza spazi o altri segni, fino a "
                    + CODICE_FISCALE_MAX + " caratteri.");
        }
        if (note.length() > NOTE_MAX) {
            throw new IOException("Le note non possono superare " + NOTE_MAX + " caratteri.");
        }
        return new DatiContribuente(nome, cognome, cf, note);
    }

    /**
     * Cambia il nome del profilo e la sua anagrafica in un colpo solo (un solo file scritto). Non cambia la cartella.
     *
     * @throws IOException con un messaggio per l'utente
     */
    static void ModificaDati(String CartellaComune, String Id, String NomeProfilo, DatiContribuente Dati) throws IOException {
        Registro r = Leggi(CartellaComune);
        if (!r.leggibile) {
            throw new IOException("Il registro dei profili (" + FILE_REGISTRO + ") non è leggibile, quindi non viene modificato.");
        }
        String nome = NomeValido(NomeProfilo);
        if (nome == null) {
            throw new IOException("Il nome del profilo è vuoto o più lungo di " + NOME_MAX + " caratteri.");
        }
        if (NomeGiaUsato(r, nome, Id)) {
            throw new IOException("Esiste già un profilo con questo nome.");
        }
        Profilo vecchio = r.Trova(Id);
        if (vecchio == null) {
            throw new IOException("Il profilo non esiste più.");
        }
        r.profili.set(r.profili.indexOf(vecchio), vecchio.conNome(nome).conDati(Dati));
        if (!Scrivi(CartellaComune, r)) {
            throw new IOException("Non è stato possibile scrivere il registro dei profili.");
        }
    }

    /**
     * Toglie un profilo dall'elenco. La cartella <b>resta sul disco</b> con tutti i suoi dati (è un archivio fiscale): la
     * si può cancellare a mano. Il predefinito e il profilo aperto non si tolgono.
     *
     * @throws IOException con un messaggio per l'utente
     */
    static void RimuoviDallElenco(String CartellaComune, String Id, String IdAperto) throws IOException {
        if (ID_PREDEFINITO.equals(Id)) {
            throw new IOException("Il profilo principale non si può togliere dall'elenco.");
        }
        if (Id.equals(IdAperto)) {
            throw new IOException("Il profilo aperto non si può togliere dall'elenco.");
        }
        Registro r = Leggi(CartellaComune);
        if (!r.leggibile) {
            throw new IOException("Il registro dei profili (" + FILE_REGISTRO + ") non è leggibile, quindi non viene modificato.");
        }
        Profilo p = r.Trova(Id);
        if (p == null) {
            return;
        }
        r.profili.remove(p);
        if (Id.equals(r.ultimo)) {
            r.ultimo = ID_PREDEFINITO;
        }
        if (!Scrivi(CartellaComune, r)) {
            throw new IOException("Non è stato possibile scrivere il registro dei profili.");
        }
        System.out.println("Profili: tolto dall'elenco il profilo " + Id + " (la cartella resta sul disco)");
    }

    /**
     * Segna un profilo come ultimo aperto. Si chiama in un punto solo, dopo che i database del profilo si sono aperti
     * (un processo che perde il lock non deve cambiarlo), più l'eccezione di {@link #PreparaRiaperturaAMano}. Senza
     * registro sul disco e con il predefinito non scrive niente: chi non usa i profili non si ritrova un file nuovo.
     */
    static void SegnaAperto(String CartellaComune, String Id) {
        Registro r = Leggi(CartellaComune);
        if (!r.esisteFile || !r.leggibile) {
            return;
        }
        Profilo p = r.Trova(Id);
        if (p == null) {
            return;
        }
        r.profili.set(r.profili.indexOf(p), p.conUltimoUso(System.currentTimeMillis()));
        r.ultimo = Id;
        Scrivi(CartellaComune, r);
    }

    /**
     * Flatpak e Microsoft Store non si riavviano da soli ({@link RiavvioProgramma#Disponibile()}): prima di chiedere
     * all'utente di riaprire il programma a mano si segna come ultimo il profilo scelto, così la riapertura va lì.
     */
    static void PreparaRiaperturaAMano(String CartellaComune, String Id) {
        Registro r = Leggi(CartellaComune);
        if (r.leggibile && r.Trova(Id) != null) {
            r.ultimo = Id;
            Scrivi(CartellaComune, r);
        }
    }

    // =================================================================================================
    // SCELTA DEL PROFILO ALL'AVVIO
    // =================================================================================================

    /**
     * Esito della scelta del profilo all'avvio.
     *
     * @param profilo il profilo da aprire, {@code null} se c'è un errore
     * @param errore testo per l'utente quando il programma non deve partire (profilo chiesto che non esiste)
     * @param avviso testo per l'utente quando si apre un profilo diverso dall'ultimo usato
     */
    record Scelta(Profilo profilo, String errore, String avviso) {
    }

    /**
     * Quale profilo aprire.
     * <ul>
     *   <li>Con {@value #ARGOMENTO}: quel profilo, o nessuno se non esiste o manca la sua cartella. Ripiegare sul
     *       predefinito aprirebbe in silenzio il contribuente sbagliato.</li>
     *   <li>Senza: l'ultimo usato. Se manca la sua cartella si apre il predefinito con un avviso.</li>
     * </ul>
     *
     * @param Richiesto l'id dato con {@value #ARGOMENTO}, o {@code null}
     */
    static Scelta Risolvi(String CartellaComune, String Richiesto) {
        Registro r = Leggi(CartellaComune);
        String avvisoRegistro = r.leggibile ? null
                : "Il registro dei profili (" + FILE_REGISTRO + ") non è leggibile.\nSi apre il profilo principale e il registro non viene modificato.";
        if (Richiesto != null) {
            Profilo p = r.Trova(Richiesto);
            if (p == null) {
                return new Scelta(null, "Il profilo richiesto all'avvio (" + Richiesto + ") non esiste.\nIl programma verrà chiuso.", null);
            }
            if (!Files.isDirectory(Paths.get(CartellaDi(CartellaComune, p)))) {
                return new Scelta(null, "La cartella del profilo \"" + p.nome() + "\" non esiste più (" + p.cartella() + ").\nIl programma verrà chiuso.", null);
            }
            return new Scelta(p, null, avvisoRegistro);
        }
        Profilo p = r.Trova(r.ultimo);
        if (p != null && !Files.isDirectory(Paths.get(CartellaDi(CartellaComune, p)))) {
            return new Scelta(r.Trova(ID_PREDEFINITO), null, "La cartella del profilo \"" + p.nome() + "\" non esiste più (" + p.cartella()
                    + ").\nSi apre il profilo principale.");
        }
        return new Scelta(p != null ? p : r.Trova(ID_PREDEFINITO), null, avvisoRegistro);
    }

    /** @return l'id dato con {@value #ARGOMENTO} negli argomenti di avvio, o {@code null} */
    static String DaArgomenti(String[] Argomenti) {
        for (int i = 0; i + 1 < Argomenti.length; i++) {
            if (ARGOMENTO.equals(Argomenti[i])) {
                return Argomenti[i + 1];
            }
        }
        return null;
    }

    /** Il profilo aperto in questa sessione, impostato all'avvio da {@code Giacenze_Crypto.main}. */
    private static Profilo Aperto = Predefinito();
    /** Avviso da mostrare all'avvio (vedi {@link Scelta#avviso()}), o {@code null}. */
    private static String AvvisoAvvio;

    static void ImpostaAperto(Profilo P, String Avviso) {
        Aperto = P;
        AvvisoAvvio = Avviso;
    }

    static Profilo Aperto() {
        return Aperto;
    }

    /** Aggiunge un testo all'avviso dell'avvio (per esempio l'esito del ripristino iniziale). */
    static void AggiungiAvvisoAvvio(String Testo) {
        if (Testo == null || Testo.isBlank()) {
            return;
        }
        AvvisoAvvio = AvvisoAvvio == null ? Testo : AvvisoAvvio + "\n\n" + Testo;
    }

    /** @return l'avviso dell'avvio, una volta sola (le chiamate successive danno {@code null}) */
    static String PrendiAvvisoAvvio() {
        String a = AvvisoAvvio;
        AvvisoAvvio = null;
        return a;
    }

    /**
     * Il titolo della finestra principale: con un solo profilo quello di sempre, con più profili seguito dal nome di
     * quello aperto (la protezione principale contro lo stampare il quadro di un contribuente credendolo di un altro).
     * Non tocca {@link VarStatiche#Titolo}, che finisce anche nel piede delle stampe.
     */
    static String TitoloFinestra(String Titolo, Registro R, Profilo P) {
        if (R.profili.size() <= 1 || P == null) {
            return Titolo;
        }
        return Titolo + " - " + P.nome();
    }

    // =================================================================================================
    // SEMINA: le preferenze copiate in un profilo nuovo
    // =================================================================================================

    /** Aspetto e finestre (database principale). */
    static final List<String> PRINCIPALE_ASPETTO = List.of(
            Principale_AspettoVista.OPZIONE_TEMA, Principale_AspettoVista.OPZIONE_CARATTERI, "Finestra_Larghezza", "Finestra_Altezza", "Finestra_Massimizzata",
            GUI_DashboardMovimenti.OPZIONE_LARGHEZZA, GUI_DashboardMovimenti.OPZIONE_ALTEZZA);

    /**
     * Personalizzazioni delle tabelle e preferenze dell'installazione (database personale). Il marcatore della migrazione
     * della colonna 44 viaggia con il layout dei movimenti, altrimenti la migrazione ripartirebbe sul layout copiato.
     * Canale degli aggiornamenti e ultima novità vista: senza, chi usa le beta tornerebbe al canale stabile e il dialogo
     * delle novità ricomparirebbe.
     */
    static final List<String> PERSONALE_ASPETTO = List.of(
            LayoutColonneMovimenti.OPZIONE, LayoutColonneMovimenti.OPZIONE_PRECEDENTE, LayoutColonneMovimenti.OPZIONE_MIGRAZIONE_PNL_DERIVATI,
            LayoutColonneMovimenti.OPZIONE_GIACENZE_DETTAGLIO, LayoutColonneMovimenti.OPZIONE_DEPOSITI_PRELIEVI,
            Principale_Transazioni_Maschera.OPZIONE_POSIZIONE, Principale_Transazioni_Maschera.OPZIONE_NASCOSTA,
            Principale_Transazioni_Maschera.OPZIONE_LARGHEZZA, Principale_Transazioni_Maschera.OPZIONE_ALTEZZA,
            Principale_DashboardLayout.OPZIONE_RIQUADRI, Principale_DashboardLayout.OPZIONE_GRAFICI, Principale.CORNICE_OPZIONE_STRETTO,
            Aggiornamenti.OPZIONE_CANALE, Aggiornamenti.OPZIONE_CONTROLLA_ALL_AVVIO, NovitaVersione.OPZIONE_ULTIMA_VERSIONE);

    /**
     * Impostazioni (database personale): le opzioni di calcolo delle plusvalenze, dei rewards, dei quadri RW e RT, e le
     * preferenze delle schede Opzioni e dei dialoghi. È un elenco <b>chiuso</b>, di proposito: le altre opzioni del
     * database personale sono stati legati all'archivio di quel contribuente (punto di ripresa dei movimenti OKX, Safe
     * di ether.fi e MiniPay, gruppi exchange già fatti, avvisi già visti) e copiate in un altro profilo farebbero saltare
     * movimenti o dare per fatte cose mai fatte. Un'opzione nuova che manca qui nasce al suo valore predefinito.
     */
    static final List<String> PERSONALE_IMPOSTAZIONI = List.of(
            //plusvalenze e quadro RT
            "PL_CosiderareMovimentiNC", "PlusXWallet", "PlusManuali", "Plusvalenze_NoPlusvalenzeCommissioni",
            "Plusvalenze_Pre2023EarnCostoZero", "Plusvalenze_Pre2023ScambiRilevanti", "Plusvalenze_ScambiSempreRilevanti",
            "RT_EscludiAnnoCorrente", Calcoli_PlusvalenzeNew.OPZIONE_INCREMENTALE, Principale_RT_Soglia.OPZIONE,
            Principale_RT_Soglia.OPZIONE_CONTO_DERIVATI, ContoDerivati.OPZIONE, FallimentiPiattaforme.OPZIONE_RIMBORSO_PERMUTA,
            PosizioniLiquidita.OPZIONE_COME_CRIPTO, DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.OPZIONE_TRASFERIMENTI,
            DeduzioneCommissioni.OPZIONE_DEL_PROGRAMMA,
            ScambiMultipli.OPZIONE,
            //rewards
            "PDD_Airdrop", "PDD_CashBack", "PDD_Earn", "PDD_Interessi", "PDD_Reward", "PDD_Staking",
            "CashBackComeFIAT", "CashBackComeFIATAnno",
            //quadro W/RW
            "RW_1RigoXOperazione", "RW_ChiudiRWsuTrasferimento", "RW_FiatInRW", "RW_InizioSuWOriginale", "RW_LiFoComplessivo",
            "RW_LiFoSubMovimenti", "RW_MostraGiacenzeSePagaBollo", "RW_Rilevanza", "RW_StakingZero",
            Calcoli_RW_Derivati.OPZIONE_PERIODO_UNICO, Calcoli_RW_Fiat.OPZIONE_LIQUIDITA_SOLO_MONITORAGGIO,
            Calcoli_RW_Fiat.OPZIONE_VALORE_FINALE_MAX_MEDIA, Calcoli_RW_Fiat.OPZIONE_SOGLIA_APPORTI,
            Calcoli_RW_Fiat.OPZIONE_SOGLIA_PRELIEVI, Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_APPORTI,
            Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_PRELIEVI, FallimentiPiattaforme.OPZIONE_VALORE,
            //prezzi, importazioni, schede e dialoghi
            Prezzi.OPZIONE_DEFI_SOLO_DEFILLAMA_COINGECKO, ServizioPrezziClient.OPZIONE_ABILITATO, PrezziPoolDex.OPZIONE,
            OKX_InteressiEarn.OPZIONE_RICOSTRUZIONE, OKX_InteressiEarn.OPZIONE_ANCHE_ANNI_PASSATI,
            GUI_ClassificazioneMovimento.OPZIONE_ESCURSIONE_GIORNI, GUI_ClassificazioneMovimento.OPZIONE_ESCURSIONE_PERCENTUALE,
            Principale_GiacenzeaData_Microsaldi.OPZIONE_ATTIVO, Principale_GiacenzeaData_Microsaldi.OPZIONE_QTA_MAX,
            Principale_GiacenzeaData_Microsaldi.OPZIONE_VALORE_MAX,
            GUI_ChiediIA.OPZ_CHATBOT, GUI_ChiediIA.OPZ_PROFILO, GUI_ChiediIA.OPZ_FISCALE,
            "LogJsonDefi", "LogJsonPrezzi");

    /** Prefisso delle chiavi degli explorer e dei fornitori di dati (database principale). Mai le chiavi degli exchange. */
    static final String PREFISSO_CHIAVI = "ApiKey_";

    /**
     * Le preferenze da copiare. Le cartelle scelte dall'utente (backup esterno, esportazioni, allegati) non ci sono di
     * proposito: una cartella di backup esterna in comune mostrerebbe i backup di un contribuente nel pannello di
     * ripristino di un altro.
     *
     * @param emoney l'elenco degli EMoney token: simbolo → {data di decorrenza, "SI"/"NO" case sensitive}
     */
    record Semina(Map<String, String> principale, Map<String, String> personale, Map<String, String[]> emoney) {

        boolean vuota() {
            return principale.isEmpty() && personale.isEmpty() && emoney.isEmpty();
        }
    }

    /**
     * Raccoglie dal profilo aperto le preferenze scelte. Solo i valori presenti.
     *
     * @param Aspetto tema, finestre, tabelle, Dashboard, aggiornamenti ({@link #PRINCIPALE_ASPETTO}, {@link #PERSONALE_ASPETTO})
     * @param Impostazioni opzioni di calcolo e preferenze ({@link #PERSONALE_IMPOSTAZIONI})
     * @param Emoney l'elenco degli EMoney token
     * @param Chiavi le chiavi degli explorer e dei fornitori di dati ({@link #PREFISSO_CHIAVI})
     */
    static Semina Raccogli(boolean Aspetto, boolean Impostazioni, boolean Emoney, boolean Chiavi) {
        Map<String, String> pri = new LinkedHashMap<>();
        Map<String, String> per = new LinkedHashMap<>();
        Map<String, String[]> emt = new LinkedHashMap<>();
        if (Impostazioni) {
            for (String k : PERSONALE_IMPOSTAZIONI) {
                String v = DatabaseH2.Pers_Opzioni_Leggi(k);
                if (v != null) {
                    per.put(k, v);
                }
            }
            //qui «mai scelta» e «di norma» non sono la stessa cosa: senza dirlo il profilo nuovo partirebbe da un'altra scelta
            per.putIfAbsent(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.Scelta());
        }
        if (Emoney) {
            for (Map.Entry<String, String> e : Principale.Mappa_EMoney.entrySet()) {
                emt.put(e.getKey(), new String[]{e.getValue(), Principale.Mappa_EMoney_CaseSensitive.getOrDefault(e.getKey(), "NO")});
            }
        }
        if (Aspetto) {
            for (String k : PRINCIPALE_ASPETTO) {
                String v = DatabaseH2.Opzioni_Leggi(k);
                if (v != null) {
                    pri.put(k, v);
                }
            }
            for (String k : PERSONALE_ASPETTO) {
                String v = DatabaseH2.Pers_Opzioni_Leggi(k);
                if (v != null) {
                    per.put(k, v);
                }
            }
        }
        if (Chiavi) {
            pri.putAll(DatabaseH2.Opzioni_LeggiConPrefisso(PREFISSO_CHIAVI));
        }
        return new Semina(pri, per, emt);
    }

    /** Scrive il file di semina nella cartella del profilo nuovo (niente file se non c'è niente da copiare). */
    static void ScriviSemina(String CartellaProfilo, Semina S) throws IOException {
        if (S.vuota()) {
            return;
        }
        JSONObject o = new JSONObject();
        o.put("principale", new JSONObject(S.principale()));
        o.put("personale", new JSONObject(S.personale()));
        JSONArray emt = new JSONArray();
        for (Map.Entry<String, String[]> e : S.emoney().entrySet()) {
            emt.put(new JSONObject().put("moneta", e.getKey()).put("data", e.getValue()[0]).put("caseSensitive", e.getValue()[1]));
        }
        o.put("emoney", emt);
        Files.writeString(Paths.get(CartellaProfilo, FILE_SEMINA), o.toString(2), StandardCharsets.UTF_8);
    }

    /**
     * Applica il file di semina, se c'è, ai database appena aperti del profilo, poi lo cancella. Va chiamata subito dopo
     * l'apertura dei database e prima della lettura del tema. Un'opzione che il profilo ha già non viene sovrascritta.
     *
     * @return quante opzioni sono state scritte, {@code 0} se non c'era il file
     */
    static int ApplicaSemina(String CartellaProfilo) {
        Path f = Paths.get(CartellaProfilo, FILE_SEMINA);
        if (!Files.isRegularFile(f)) {
            return 0;
        }
        int scritte = 0;
        try {
            JSONObject o = new JSONObject(Files.readString(f, StandardCharsets.UTF_8));
            JSONObject pri = o.optJSONObject("principale");
            if (pri != null) {
                for (String k : pri.keySet()) {
                    if (DatabaseH2.Opzioni_Leggi(k) == null) {
                        DatabaseH2.Opzioni_Scrivi(k, pri.getString(k));
                        scritte++;
                    }
                }
            }
            JSONObject per = o.optJSONObject("personale");
            if (per != null) {
                for (String k : per.keySet()) {
                    if (DatabaseH2.Pers_Opzioni_Leggi(k) == null) {
                        DatabaseH2.Pers_Opzioni_Scrivi(k, per.getString(k));
                        scritte++;
                    }
                }
            }
            //EMoney token: Pers_Emoney_Scrivi aggiorna anche le mappe in memoria, che il costruttore di Principale ricarica
            //comunque dal database. Un token che il profilo ha già resta com'è
            JSONArray emt = o.optJSONArray("emoney");
            if (emt != null) {
                for (int i = 0; i < emt.length(); i++) {
                    JSONObject e = emt.getJSONObject(i);
                    String moneta = e.getString("moneta");
                    if (DatabaseH2.Pers_Emoney_Leggi(moneta) == null) {
                        DatabaseH2.Pers_Emoney_Scrivi(moneta, e.getString("data"), e.optString("caseSensitive", "NO"));
                        scritte++;
                    }
                }
            }
        } catch (IOException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        try {
            //Si cancella anche se illeggibile: contiene chiavi in chiaro e riprovare a ogni avvio non servirebbe
            Files.deleteIfExists(f);
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        System.out.println("Profili: applicate " + scritte + " preferenze e EMoney token copiati alla creazione del profilo");
        return scritte;
    }
    // =================================================================================================
    // RIPRISTINO INIZIALE: copia del profilo aperto e profilo da un backup
    // =================================================================================================

    /**
     * Il backup che un profilo nuovo ripristina alla sua prima apertura. Copiare un profilo vuol dire farne un backup
     * (con il profilo aperto, i database sono in uso e non si copiano i file) e ripristinarlo nel nuovo: così la copia
     * contiene esattamente quello che contiene un backup, e il profilo da un backup è lo stesso percorso.
     */
    static final String FILE_RIPRISTINO = "ripristino-iniziale.zip";
    /** Nome dato al backup iniziale che non si è riusciti a ripristinare, per non riprovare a ogni avvio. */
    static final String FILE_RIPRISTINO_NON_RIUSCITO = "ripristino-iniziale.non-riuscito.zip";

    /**
     * Mette un backup nella cartella di un profilo nuovo, da ripristinare alla prima apertura.
     *
     * @param Sposta {@code true} per spostarlo (il backup appena fatto della copia), {@code false} per copiarlo (un
     *        backup scelto dall'utente, che resta dov'era)
     */
    static void PreparaRipristino(String CartellaProfilo, java.io.File Zip, boolean Sposta) throws IOException {
        Path destinazione = Paths.get(CartellaProfilo, FILE_RIPRISTINO);
        if (Sposta) {
            Files.move(Zip.toPath(), destinazione, StandardCopyOption.REPLACE_EXISTING);
        } else {
            Files.copy(Zip.toPath(), destinazione, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** @return {@code true} se il profilo ha un backup da ripristinare alla prima apertura */
    static boolean HaRipristinoIniziale(String CartellaProfilo) {
        return Files.isRegularFile(Paths.get(CartellaProfilo, FILE_RIPRISTINO));
    }

    /**
     * Ripristina il backup iniziale, se c'è, nei database appena aperti del profilo, con tutti i gruppi che contiene. Va
     * chiamata prima di {@link #ApplicaSemina}, che poi aggiunge solo quello che il backup non ha (il tema, per esempio,
     * non sta nei backup). Riuscito, il file si cancella. Non riuscito, si rinomina in {@value #FILE_RIPRISTINO_NON_RIUSCITO}
     * (resta ripristinabile a mano dalla scheda dei backup) e non si riprova.
     *
     * @return testo per l'utente (avvisi del ripristino o motivo del fallimento), {@code null} se non c'è niente da dire
     */
    static String ApplicaRipristinoIniziale(String CartellaProfilo) {
        java.io.File zip = Paths.get(CartellaProfilo, FILE_RIPRISTINO).toFile();
        if (!zip.isFile()) {
            return null;
        }
        Backup_Restore.Manifest m = Backup_Restore.LeggiManifest(zip);
        String motivo = null;
        Backup_Restore.EsitoRipristino esito = null;
        if (m == null) {
            motivo = "Il backup non è leggibile.";
        } else {
            Backup_Compatibilita.Verdetto v = Backup_Compatibilita.Verifica(m);
            if (!v.Ripristinabile()) {
                motivo = "Il backup non si può ripristinare su questa versione.\n" + v.Descrizione();
            } else {
                esito = Backup_Restore.Ripristina(zip, m.GruppiPresenti(), null);
                if (!esito.Riuscito) {
                    motivo = "Il ripristino non è riuscito.\n" + String.join("\n", esito.Avvisi);
                }
            }
        }
        if (motivo != null) {
            try {
                Files.move(zip.toPath(), Paths.get(CartellaProfilo, FILE_RIPRISTINO_NON_RIUSCITO), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                LoggerGC.ScriviErrore(ex);
            }
            System.out.println("Profili: ripristino iniziale non riuscito");
            return "Il nuovo profilo non contiene i dati del backup da cui doveva partire.\n" + motivo
                    + "\nIl backup resta nella cartella del profilo come " + FILE_RIPRISTINO_NON_RIUSCITO + ".";
        }
        try {
            Files.delete(zip.toPath());
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        System.out.println("Profili: ripristinato il backup iniziale del profilo");
        return esito.Avvisi.isEmpty() ? null
                : "Il backup è stato ripristinato nel nuovo profilo, con questi avvisi.\n" + String.join("\n", esito.Avvisi);
    }
}
