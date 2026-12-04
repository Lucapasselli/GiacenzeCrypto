package com.giacenzecrypto.giacenze_crypto;

import java.math.BigInteger;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Il nome di un NFT su una rete EVM: <b>unica copia della regola</b>, sia per costruirlo sia per rileggerlo.
 *
 * <p>Il nome della moneta è la chiave della pila LIFO (gruppo wallet + nome) e delle sue copie, quindi deve identificare l'NFT
 * in modo stabile. Su EVM un NFT è rete + contratto + tokenId: il simbolo non entra nel nome, perché è proprio la parte che
 * cambia (vuoto negli import vecchi, diverso fra explorer e Moralis, cambiato il 28/07/2026). Forme:
 * <ul>
 * <li>{@code #1234 (ARB:0xabc…)}: un NFT per id;</li>
 * <li>{@code (ARB:0xabc…)}: un contratto <b>per contratto</b>, quando l'archivio ha già righe di quel contratto senza id
 * (ERC1155 importati prima che l'id venisse letto). Tutte le sue righe, vecchie e nuove, stanno in una pila sola;</li>
 * <li>davanti un'etichetta scelta con <i>Rinomina token</i> ({@code Spada #5 (ARB:0x…)}), in fondo {@code " **"} se SCAM.
 * L'etichetta vale per tutto il contratto, id e indirizzo restano di ogni riga.</li>
 * </ul>
 * L'id ha il {@code #} davanti perché un'etichetta può finire con un numero. Fuori da EVM (Solana, Algorand, XRP) ogni NFT ha
 * già un indirizzo suo e il nome resta {@code simbolo (indirizzo)}: questa classe non lo tocca.
 *
 * <p>Piano e decisioni: {@code nocommit/Documentazione/Analisi_NFT_Identita.md}.
 */
final class IdentitaNFT {

    static final String SUFFISSO_SCAM = " **";

    private static final Pattern NUOVO_ID = Pattern.compile("^(?:(.*?) )?#(\\d+) \\(([A-Z0-9]+):(0x[0-9a-f]{40})\\)$");
    private static final Pattern NUOVO_CONTRATTO = Pattern.compile("^(?:(.*?) )?\\(([A-Z0-9]+):(0x[0-9a-f]{40})\\)$");
    /** Etherscan/Blockscout/nodi fino al 02/12/2026: l'id come simbolo (ERC721, ERC1155 senza simbolo dal 28/07). */
    private static final Pattern VECCHIO_ID = Pattern.compile("^(\\d+) \\((0x[0-9a-fA-F]{40})\\)$");
    /** Moralis fino al 02/12/2026: {@code SIMBOLO-id (indirizzo)}. */
    private static final Pattern VECCHIO_MORALIS = Pattern.compile("^.+-(\\d+) \\((0x[0-9a-fA-F]{40})\\)$");
    private static final Pattern INDIRIZZO_NEL_NOME = Pattern.compile("\\((?:[A-Z0-9]+:)?(0x[0-9a-fA-F]{40})\\)$");
    private static final Pattern ADDRESS_EVM = Pattern.compile("^0x[0-9a-fA-F]{40}$");
    /**
     * La coda di un nome NFT (id e indirizzo, nella forma attuale o in una storica), da togliere per ricavare l'etichetta da un testo di
     * rinomina. Solo una parentesi con un indirizzo: una parentesi scritta dall'utente ("Spada (rara)") resta nell'etichetta.
     */
    private static final Pattern CODA_IDENTITA = Pattern.compile("\\s*(?:#?\\d+\\s*)?\\((?:[A-Z0-9]+:)?0x[0-9a-fA-F]{40}\\)$");

    /**
     * Chiavi dell'id dell'NFT nel campo dei dati informativi ({@link Derivati#CAMPO_DATI}, {@code chiave=valore|…}): una per gamba,
     * perché uno scambio fra NFT ne ha due. Servono quando il nome non porta l'id (forma per contratto): lo conservano per la
     * conversione di un contratto in per id, senza riscaricarlo. Solo informazione: nessun motore le legge, il campo sta fuori
     * dall'impronta del ricalcolo e i lettori dei derivati agiscono solo sulle righe marcate nel campo 44.
     */
    static final String CHIAVE_ID_USCITA = "nftUscita";
    static final String CHIAVE_ID_ENTRATA = "nftEntrata";

    /** Contratti {@code RETE|address} che vanno per contratto: ricalcolati da {@link #NormalizzaArchivio}. */
    private static volatile Set<String> ContrattiPerContratto = Set.of();

    private IdentitaNFT() {
    }

    /** Un nome NFT riletto: {@code tokenId} {@code null} per la forma per contratto, etichetta mai {@code null}. */
    record Identita(String etichetta, String tokenId, String rete, String address, boolean scam) {
        String nome() {
            return Nome(etichetta, tokenId, rete, address, scam);
        }
    }

    /**
     * Esito di {@link #NormalizzaArchivio}. {@code prezziPerNome}: nome vecchio → nome nuovo delle gambe che hanno i prezzi personalizzati
     * salvati per nome (senza indirizzo o senza rete, le righe scritte a mano), da passare a
     * {@link DatabaseH2#PrezziPersonalizzati_RinominaSimboli} perché quei prezzi seguano il nome. I prezzi per indirizzo e rete non
     * dipendono dal nome.
     */
    record Esito(int rinominati, int nonRisolti, int contrattiPerContratto, Map<String, String> prezziPerNome) {
    }

    // ------------------------------------------------------------------
    // Costruzione e lettura
    // ------------------------------------------------------------------

    /**
     * Compone il nome. {@code tokenId} vuoto o {@code null} dà la forma per contratto.
     *
     * @throws IllegalArgumentException se rete o indirizzo non sono validi
     */
    static String Nome(String etichetta, String tokenId, String rete, String address, boolean scam) {
        String r = CodiceRete(rete);
        if (r.isEmpty() || !IsAddressEvm(address)) {
            throw new IllegalArgumentException("Rete o indirizzo non validi per un NFT: " + rete + " " + address);
        }
        String id = TokenIdNormalizzato(tokenId);
        StringBuilder sb = new StringBuilder();
        String e = etichetta == null ? "" : etichetta.trim();
        if (!e.isEmpty()) sb.append(e).append(' ');
        if (id != null) sb.append('#').append(id).append(' ');
        sb.append('(').append(r).append(':').append(address.toLowerCase(Locale.ROOT)).append(')');
        if (scam) sb.append(SUFFISSO_SCAM);
        return sb.toString();
    }

    /** Rilegge un nome nella forma attuale, {@code null} se non lo è. */
    static Identita Leggi(String nome) {
        //Controllo rapido prima delle espressioni regolari: la chiamano anche le righe di Giacenze a data, per ogni movimento
        if (nome == null || !nome.contains(":0x")) return null;
        String n = nome.trim();
        boolean scam = Funzioni.isSCAM(n);
        if (scam) n = n.substring(0, n.length() - SUFFISSO_SCAM.length()).trim();
        Matcher m = NUOVO_ID.matcher(n);
        if (m.matches()) return new Identita(m.group(1) == null ? "" : m.group(1).trim(), m.group(2), m.group(3), m.group(4), scam);
        m = NUOVO_CONTRATTO.matcher(n);
        if (m.matches()) return new Identita(m.group(1) == null ? "" : m.group(1).trim(), null, m.group(2), m.group(3), scam);
        return null;
    }

    /** @return {@code true} se il nome è un NFT EVM nella forma attuale */
    static boolean IsNomeNFT(String nome) {
        return Leggi(nome) != null;
    }

    static boolean IsAddressEvm(String address) {
        return address != null && ADDRESS_EVM.matcher(address.trim()).matches();
    }

    /** Il codice della rete come compare nel nome: maiuscolo, solo lettere e cifre. */
    static String CodiceRete(String rete) {
        if (rete == null) return "";
        return rete.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** L'id in decimale ({@code 0x…} convertito), {@code null} se vuoto o non numerico. */
    static String TokenIdNormalizzato(String tokenId) {
        if (tokenId == null) return null;
        String t = tokenId.trim();
        if (t.isEmpty()) return null;
        if (t.matches("\\d+")) return new BigInteger(t).toString();
        if (t.matches("0[xX][0-9a-fA-F]+")) return new BigInteger(t.substring(2), 16).toString();
        return null;
    }

    /**
     * L'etichetta contenuta in un testo di rinomina o in un nome: senza {@code " **"} e senza la coda id/indirizzo. Così
     * funziona anche con le rinomine salvate prima del 02/12/2026, che contenevano il nome intero ({@code "1089 (0x…) **"}).
     */
    static String Etichetta(String testo) {
        if (testo == null) return "";
        String t = testo.trim();
        if (Funzioni.isSCAM(t)) t = t.substring(0, t.length() - SUFFISSO_SCAM.length()).trim();
        return CODA_IDENTITA.matcher(t).replaceFirst("").trim();
    }

    /**
     * {@code true} se {@code nuovo} è il nome nella forma attuale di un NFT che in {@code vecchio} aveva una forma storica con lo
     * stesso indirizzo: per l'export delle modifiche manuali la migrazione del nome non è una modifica dell'utente.
     */
    static boolean StessoNFTInFormaStorica(String vecchio, String nuovo) {
        Identita n = Leggi(nuovo);
        if (n == null || vecchio == null || Leggi(vecchio) != null) return false;
        Matcher m = INDIRIZZO_NEL_NOME.matcher(vecchio.trim().replace(SUFFISSO_SCAM, "").trim());
        return m.find() && m.group(1).equalsIgnoreCase(n.address());
    }

    // ------------------------------------------------------------------
    // Id conservato nel campo dei dati informativi
    // ------------------------------------------------------------------

    /**
     * Scrive l'id dell'NFT della gamba indicata (campo del nome, 8 o 11). Con {@code sovrascrivi} falso non cambia un id già
     * scritto: quello letto all'importazione vale più di quello ricavato da un nome.
     */
    static void ScriviId(String[] v, int campoNome, String tokenId, boolean sovrascrivi) {
        String id = TokenIdNormalizzato(tokenId);
        if (id == null || v == null || v.length <= Derivati.CAMPO_DATI) return;
        String chiave = campoNome == 8 ? CHIAVE_ID_USCITA : CHIAVE_ID_ENTRATA;
        Map<String, String> d = Derivati.Dati(v);
        if (!sovrascrivi && d.containsKey(chiave)) return;
        if (id.equals(d.get(chiave))) return;
        d.put(chiave, id);
        Derivati.ImpostaDati(v, d);
    }

    /**
     * All'importazione: scrive l'id sulle gambe della riga che portano il nome del token (uscita, entrata o tutte e due, come nel
     * giroconto verso il proprio indirizzo).
     */
    static void ScriviIdDaImport(String[] rt, String nomeToken, String tokenId) {
        if (rt == null || nomeToken == null || TokenIdNormalizzato(tokenId) == null) return;
        if (nomeToken.equals(rt[8])) ScriviId(rt, 8, tokenId, true);
        if (nomeToken.equals(rt[11])) ScriviId(rt, 11, tokenId, true);
    }

    /** L'id conservato per la gamba indicata (8 o 11), {@code null} se non c'è. */
    static String IdConservato(String[] v, int campoNome) {
        if (v == null || v.length <= Derivati.CAMPO_DATI) return null;
        return Derivati.Dati(v).get(campoNome == 8 ? CHIAVE_ID_USCITA : CHIAVE_ID_ENTRATA);
    }

    // ------------------------------------------------------------------
    // Uso da parte degli import e della rinomina
    // ------------------------------------------------------------------

    /** @return {@code true} se il contratto va per contratto (l'archivio ha sue righe senza id) */
    static boolean PerContratto(String rete, String address) {
        if (address == null) return false;
        return ContrattiPerContratto.contains(CodiceRete(rete) + "|" + address.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Il nome di un NFT appena importato, {@code null} se non è un NFT EVM con id (il chiamante usa allora la forma storica).
     * Senza etichetta: la rinomina si applica al caricamento della tabella ({@link #NomeRinominato}).
     */
    static String NomeDaImport(String rete, String address, String tokenId) {
        if (!IsAddressEvm(address) || CodiceRete(rete).isEmpty()) return null;
        if (PerContratto(rete, address)) return Nome("", null, rete, address, false);
        if (TokenIdNormalizzato(tokenId) == null) return Nome("", null, rete, address, false);
        return Nome("", tokenId, rete, address, false);
    }

    /**
     * Il nome da scrivere su una riga per effetto di una rinomina (tabella {@code RINOMINATOKEN}, per indirizzo + rete).
     * Per un NFT nella forma attuale il testo diventa l'etichetta e {@code " **"} il segno SCAM, id e indirizzo restano quelli
     * della riga: prima il testo sostituiva il nome intero e dava lo stesso nome a tutti gli id del contratto, unendone le pile.
     * Per tutto il resto il testo sostituisce il nome, come sempre.
     */
    static String NomeRinominato(String nomeAttuale, String testoRinomina) {
        Identita i = Leggi(nomeAttuale);
        if (i == null || testoRinomina == null) return testoRinomina;
        return Nome(Etichetta(testoRinomina), i.tokenId(), i.rete(), i.address(), Funzioni.isSCAM(testoRinomina.trim()));
    }

    // ------------------------------------------------------------------
    // Normalizzazione dell'archivio
    // ------------------------------------------------------------------

    /**
     * Porta alla forma attuale i nomi degli NFT EVM di tutto l'archivio e ricalcola i contratti per contratto. Deterministica e
     * ripetibile: al caricamento e a inizio ricalcolo. Un contratto va per contratto se ha almeno una riga con rete nota e nome
     * senza id: le forme storiche {@code " (0x…)"}, {@code "SIMBOLO (0x…)"}, un nome sostituito per intero da una rinomina (non
     * se ne può più ricavare l'id), la forma per contratto attuale. Le righe senza rete (scritte a mano) prendono la rete delle
     * altre righe dello stesso indirizzo, se è una sola; altrimenti restano come sono e si contano come non risolte.
     *
     * @param movimenti tutti i movimenti
     * @param rinomine tabella {@code RINOMINATOKEN} (indirizzo_rete → nuovo nome), per riconoscere i nomi sostituiti
     */
    static Esito NormalizzaArchivio(Collection<String[]> movimenti, Map<String, String> rinomine) {
        Map<String, Set<String>> retiPerAddress = new HashMap<>();
        Set<String> perContratto = new TreeSet<>();
        //Prima passata: reti di ogni indirizzo e contratti con righe senza id
        for (String[] v : movimenti) {
            for (int g = 0; g < 2; g++) {
                Gamba gamba = Gamba.Di(v, g);
                if (gamba == null || gamba.rete.isEmpty()) continue;
                retiPerAddress.computeIfAbsent(gamba.address, k -> new HashSet<>()).add(gamba.rete);
                if (TokenIdDelNome(v[gamba.campoNome], gamba, v, rinomine) == null) perContratto.add(gamba.rete + "|" + gamba.address);
            }
        }
        ContrattiPerContratto = Set.copyOf(perContratto);

        int rinominati = 0, nonRisolti = 0;
        Map<String, String> prezziPerNome = new HashMap<>();
        Set<String> nomiAmbigui = new HashSet<>();
        for (String[] v : movimenti) {
            boolean cambiato = false;
            for (int g = 0; g < 2; g++) {
                Gamba gamba = Gamba.Di(v, g);
                if (gamba == null) continue;
                String nome = v[gamba.campoNome];
                //L'id che il nome porta ancora si conserva prima che la forma per contratto lo tolga (mai quello di un nome
                //sostituito da una rinomina vecchia, che è lo stesso per tutti gli id del contratto)
                String idDelNome = gamba.rete.isEmpty() ? IdDaForma(nome) : TokenIdDelNome(nome, gamba, v, rinomine);
                ScriviId(v, gamba.campoNome, idDelNome, false);
                String rete = gamba.rete;
                if (rete.isEmpty()) {
                    Set<String> reti = retiPerAddress.get(gamba.address);
                    if (reti == null || reti.size() != 1) {
                        nonRisolti++;
                        continue;
                    }
                    rete = reti.iterator().next();
                }
                Identita attuale = Leggi(nome);
                String etichetta = attuale == null ? "" : attuale.etichetta();
                boolean scam = Funzioni.isSCAM(nome.trim());
                String nuovo;
                if (perContratto.contains(rete + "|" + gamba.address)) {
                    nuovo = Nome(etichetta, null, rete, gamba.address, scam);
                } else {
                    String id = idDelNome;
                    if (id == null) {
                        //Riga senza rete e senza id di un contratto per id: non si sa in quale pila metterla
                        nonRisolti++;
                        continue;
                    }
                    nuovo = Nome(etichetta, id, rete, gamba.address, scam);
                }
                if (!nuovo.equals(nome)) {
                    //Prezzo personalizzato salvato per nome (DatabaseH2.InserisciPrezzoPresonalizzato: senza indirizzo o senza rete)
                    if (!IsAddressEvm(v[gamba.campoAddress]) || gamba.reteOriginale.isEmpty()) {
                        String vecchioNome = nome.trim();
                        String gia = prezziPerNome.putIfAbsent(vecchioNome, nuovo);
                        if (gia != null && !gia.equals(nuovo)) nomiAmbigui.add(vecchioNome);
                    }
                    v[gamba.campoNome] = nuovo;
                    cambiato = true;
                }
            }
            if (cambiato) rinominati++;
        }
        //Uno stesso nome vecchio diventato due nomi diversi: non si sa a quale vada il prezzo, resta dov'è
        prezziPerNome.keySet().removeAll(nomiAmbigui);
        return new Esito(rinominati, nonRisolti, perContratto.size(), Map.copyOf(prezziPerNome));
    }

    /** L'id contenuto nel nome di una gamba con rete nota, {@code null} se il nome non ne ha uno affidabile. */
    private static String TokenIdDelNome(String nome, Gamba gamba, String[] v, Map<String, String> rinomine) {
        if (rinomine != null && !gamba.rete.isEmpty()) {
            //Un nome sostituito per intero da una rinomina vecchia è uguale per tutti gli id del contratto: non porta l'id
            String rinomina = rinomine.get(v[gamba.campoAddress] + "_" + gamba.reteOriginale);
            if (rinomina != null && rinomina.trim().equals(nome.trim()) && Leggi(nome) == null) return null;
        }
        return IdDaForma(nome);
    }

    /** L'id di un nome nella forma attuale o in una forma storica con l'id, {@code null} altrimenti. */
    private static String IdDaForma(String nome) {
        Identita i = Leggi(nome);
        if (i != null) return i.tokenId();
        String n = nome.trim();
        if (Funzioni.isSCAM(n)) n = n.substring(0, n.length() - SUFFISSO_SCAM.length()).trim();
        Matcher m = VECCHIO_ID.matcher(n);
        if (m.matches()) return TokenIdNormalizzato(m.group(1));
        m = VECCHIO_MORALIS.matcher(n);
        if (m.matches()) return TokenIdNormalizzato(m.group(1));
        return null;
    }

    /** Una gamba NFT EVM di un movimento: indirizzo (dal campo o dal nome), rete nota o vuota. */
    private record Gamba(int campoNome, int campoAddress, String address, String rete, String reteOriginale) {
        static Gamba Di(String[] v, int g) {
            if (v == null || v.length <= 34) return null;
            int campoNome = g == 0 ? 8 : 11;
            int campoTipo = g == 0 ? 9 : 12;
            int campoAddress = g == 0 ? 26 : 28;
            if (!"NFT".equalsIgnoreCase(v[campoTipo] == null ? "" : v[campoTipo].trim())) return null;
            String nome = v[campoNome];
            if (nome == null || nome.isBlank()) return null;
            String address = v[campoAddress];
            if (!IsAddressEvm(address)) {
                Matcher m = INDIRIZZO_NEL_NOME.matcher(nome.trim().replace(SUFFISSO_SCAM, "").trim());
                address = m.find() ? m.group(1) : null;
            }
            if (!IsAddressEvm(address)) return null;
            String reteOriginale = Funzioni.TrovaReteDaIMovimento(v);
            String rete = CodiceRete(reteOriginale);
            //Una riga senza rete (scritta a mano) con il nome nella forma attuale porta la rete nel nome
            if (rete.isEmpty()) {
                Identita i = Leggi(nome);
                if (i != null && i.address().equalsIgnoreCase(address)) rete = i.rete();
            }
            return new Gamba(campoNome, campoAddress, address.trim().toLowerCase(Locale.ROOT), rete,
                    reteOriginale == null ? "" : reteOriginale);
        }
    }

    /** Le reti su cui compare un indirizzo NFT nelle righe con rete nota (per le righe senza rete della conversione). */
    static Set<String> RetiDellIndirizzo(Collection<String[]> movimenti, String address) {
        Set<String> out = new TreeSet<>();
        for (String[] v : movimenti) {
            for (int g = 0; g < 2; g++) {
                Gamba gamba = Gamba.Di(v, g);
                if (gamba != null && !gamba.rete.isEmpty() && gamba.address.equalsIgnoreCase(address)) out.add(gamba.rete);
            }
        }
        return out;
    }

    /** Solo per i test: imposta i contratti per contratto senza passare dall'archivio. */
    static void ImpostaContrattiPerContrattoPerTest(Set<String> contratti) {
        ContrattiPerContratto = contratti == null ? Set.of() : Set.copyOf(contratti);
    }
}
