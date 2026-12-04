package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Conversione di un contratto NFT da <b>per contratto</b> a <b>per id</b> ({@link IdentitaNFT}): ogni riga prende il nome
 * {@code #id (RETE:indirizzo)}, quindi una pila LIFO per id. Logica senza Swing, il dialogo è {@link GUI_ConversioneNFT}.
 *
 * <p>Tutto o niente: se restasse una riga del contratto senza id, la normalizzazione dell'archivio rimetterebbe il contratto per
 * contratto. L'id di ogni riga viene, in ordine, dal campo dei dati informativi ({@link IdentitaNFT#IdConservato}), dai
 * trasferimenti riscaricati dall'explorer abbinati per hash ({@link #AbbinaExplorer}), o dall'utente nel dialogo (righe scritte a
 * mano). Una riga che conteneva più id (gli import vecchi sommavano per contratto) si divide: una riga per id, con il valore e l'altra
 * moneta dello scambio in proporzione. Decisioni dell'utente: {@code nocommit/Documentazione/Analisi_NFT_Identita.md} §3bis.
 */
final class Principale_ConversioneNFT {

    static final String VOCE_MENU = "Dividi l'NFT per numero del token";
    static final String OP_CONVERSIONE = "ConversioneNFT";

    static final String FONTE_SALVATO = "salvato";
    static final String FONTE_EXPLORER = "explorer";
    static final String FONTE_MANO = "a mano";

    private static final MathContext PRECISIONE = new MathContext(34);

    private Principale_ConversioneNFT() {
    }

    /** Una gamba NFT del contratto da convertire. */
    static final class Gamba {
        final String idMovimento;
        final int campo;
        final BigDecimal qta;
        final String hash;
        final String wallet;
        final long blocco;
        final String data;
        final String descrizione;
        /** Id assegnato (una riga sola), {@code null} se manca o se la riga si divide. */
        String idToken;
        /** Parti della riga, {@code {id, quantità}}, quando l'explorer ha più id per la stessa transazione. */
        List<String[]> parti = List.of();
        String fonte = "";
        /** L'explorer ha già detto la sua su questa gamba (numero trovato, confermato, o nessun trasferimento). */
        boolean verificata;
        /** Perché la riga non si può convertire così com'è, vuoto se non ci sono problemi. */
        String problema = "";

        Gamba(String idMovimento, int campo, BigDecimal qta, String hash, String wallet, long blocco, String data, String descrizione) {
            this.idMovimento = idMovimento;
            this.campo = campo;
            this.qta = qta;
            this.hash = hash;
            this.wallet = wallet;
            this.blocco = blocco;
            this.data = data;
            this.descrizione = descrizione;
        }

        boolean Risolta() {
            return problema.isEmpty() && (idToken != null || !parti.isEmpty());
        }

        boolean SiDivide() {
            return parti.size() > 1;
        }
    }

    // ------------------------------------------------------------------
    // Contratto e righe
    // ------------------------------------------------------------------

    /** Il contratto per contratto di una gamba del movimento, {@code {rete, indirizzo}}, {@code null} se non ce n'è. */
    static String[] ContrattoDelMovimento(String[] v) {
        if (v == null) return null;
        for (int campo : new int[]{8, 11}) {
            if (v.length <= campo + 1 || !"NFT".equalsIgnoreCase(v[campo + 1] == null ? "" : v[campo + 1].trim())) continue;
            IdentitaNFT.Identita i = IdentitaNFT.Leggi(v[campo]);
            if (i != null && i.tokenId() == null) return new String[]{i.rete(), i.address()};
        }
        return null;
    }

    /** La voce del menu: solo su un movimento con un NFT per contratto. */
    static boolean VoceAttiva(String[] v) {
        return ContrattoDelMovimento(v) != null;
    }

    /** Il contratto per contratto indicato da un nome (riga di Giacenze a data), {@code null} se il nome non lo è. */
    static String[] ContrattoDelNome(String nome) {
        IdentitaNFT.Identita i = IdentitaNFT.Leggi(nome);
        return i != null && i.tokenId() == null ? new String[]{i.rete(), i.address()} : null;
    }

    /**
     * Le gambe del contratto: quelle col nome per contratto e quelle rimaste nella forma storica perché senza rete (righe scritte a
     * mano) con lo stesso indirizzo. L'id già conservato nel campo dei dati informativi è subito assegnato.
     */
    static List<Gamba> Gambe(Collection<String[]> movimenti, String rete, String address) {
        String r = IdentitaNFT.CodiceRete(rete);
        String a = address.toLowerCase(Locale.ROOT);
        //Le righe senza rete si prendono solo se l'indirizzo compare su questa rete sola: su due reti non si sa di quale sono
        Set<String> retiIndirizzo = IdentitaNFT.RetiDellIndirizzo(movimenti, a);
        boolean righeSenzaReteAmmesse = retiIndirizzo.isEmpty() || retiIndirizzo.equals(Set.of(r));
        List<Gamba> out = new ArrayList<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= Derivati.CAMPO_DATI) continue;
            for (int campo : new int[]{8, 11}) {
                if (!"NFT".equalsIgnoreCase(v[campo + 1] == null ? "" : v[campo + 1].trim()) || v[campo] == null || v[campo].isBlank()) continue;
                IdentitaNFT.Identita i = IdentitaNFT.Leggi(v[campo]);
                boolean delContratto;
                if (i != null) {
                    delContratto = i.tokenId() == null && i.rete().equals(r) && i.address().equals(a);
                } else {
                    //Forma storica rimasta perché la riga non ha rete: conta se l'indirizzo è quello del contratto
                    String addr = v[campo == 8 ? 26 : 28];
                    delContratto = righeSenzaReteAmmesse && addr != null && addr.trim().equalsIgnoreCase(a)
                            && v[campo].toLowerCase(Locale.ROOT).contains(a);
                }
                if (!delContratto) continue;
                BigDecimal qta = Qta(v[campo == 8 ? 10 : 13]).abs();
                long blocco = -1;
                try {
                    if (v[23] != null && !v[23].isBlank()) blocco = Long.parseLong(v[23].trim());
                } catch (NumberFormatException ignored) {
                }
                String wallet = v[3] == null ? "" : v[3].trim().split(" ")[0];
                Gamba g = new Gamba(v[0], campo, qta, v[24] == null ? "" : v[24].trim(), wallet, blocco, v[1], v[5]);
                String salvato = IdentitaNFT.IdConservato(v, campo);
                if (salvato != null) {
                    g.idToken = salvato;
                    g.fonte = FONTE_SALVATO;
                }
                out.add(g);
            }
        }
        return out;
    }

    /**
     * Le gambe che l'explorer può risolvere o verificare: con hash e wallet EVM, non ancora viste dall'explorer, senza un numero scritto a
     * mano. Comprende quelle col numero conservato, che può venire da un nome vecchio poco affidabile (gli import di prima sommavano gli
     * id dello stesso contratto nella stessa transazione: una riga {@code 10 (0x…)} con quantità 3 conteneva anche l'11 e il 12).
     */
    private static boolean DaVerificare(Gamba g) {
        return !g.verificata && g.parti.isEmpty() && !FONTE_MANO.equals(g.fonte) && !g.hash.isEmpty() && IdentitaNFT.IsAddressEvm(g.wallet);
    }

    /** @return {@code true} se c'è almeno una gamba che l'explorer può risolvere o verificare */
    static boolean ServeExplorer(List<Gamba> gambe) {
        return !WalletDaRiscaricare(gambe).isEmpty();
    }

    /** Wallet da riscaricare, con il primo blocco da leggere per ciascuno. */
    static Map<String, Long> WalletDaRiscaricare(List<Gamba> gambe) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (Gamba g : gambe) {
            if (!DaVerificare(g)) continue;
            long b = g.blocco < 0 ? 0 : g.blocco;
            out.merge(g.wallet.toLowerCase(Locale.ROOT), b, Math::min);
        }
        return out;
    }

    /**
     * Assegna l'id alle gambe con i trasferimenti dell'explorer di quel wallet ({@code {hash, id, quantità con segno}}): stessa
     * transazione, stesso verso, somma delle quantità uguale a quella della riga. Un id solo lo assegna, più id dividono la riga.
     * L'explorer prevale sul numero conservato; se non ha la transazione, un numero conservato resta e la gamba senza numero prende il
     * problema. Una gamba con le quantità che non tornano prende il problema (il numero si può scrivere a mano).
     */
    static void AbbinaExplorer(List<Gamba> gambe, String wallet, List<String[]> trasferimenti) {
        Map<String, Map<String, BigDecimal>> perHashEVerso = new HashMap<>();
        for (String[] t : trasferimenti) {
            BigDecimal q = Qta(t[2]);
            if (q.signum() == 0) continue;
            String chiave = t[0].toLowerCase(Locale.ROOT) + (q.signum() < 0 ? "|U" : "|E");
            perHashEVerso.computeIfAbsent(chiave, k -> new LinkedHashMap<>()).merge(t[1], q.abs(), BigDecimal::add);
        }
        for (Gamba g : gambe) {
            if (!DaVerificare(g) || !g.wallet.equalsIgnoreCase(wallet)) continue;
            g.verificata = true;
            Map<String, BigDecimal> ids = perHashEVerso.get(g.hash.toLowerCase(Locale.ROOT) + (g.campo == 8 ? "|U" : "|E"));
            if (ids == null || ids.isEmpty()) {
                if (g.idToken == null) g.problema = "l'explorer non ha trasferimenti di questo contratto in questa transazione";
                continue;
            }
            BigDecimal somma = ids.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            if (somma.compareTo(g.qta) != 0) {
                g.problema = "l'explorer ha " + somma.stripTrailingZeros().toPlainString() + " pezzi, la riga "
                        + g.qta.stripTrailingZeros().toPlainString();
                continue;
            }
            g.problema = "";
            g.fonte = FONTE_EXPLORER;
            if (ids.size() == 1) {
                g.idToken = ids.keySet().iterator().next();
            } else {
                g.idToken = null;
                List<String[]> parti = new ArrayList<>();
                ids.forEach((id, q) -> parti.add(new String[]{id, q.stripTrailingZeros().toPlainString()}));
                g.parti = parti;
            }
        }
    }

    /** Assegna a mano l'id di una gamba (dialogo). Un testo non numerico lascia la gamba com'era e ritorna {@code false}. */
    static boolean AssegnaAMano(Gamba g, String testo) {
        String id = IdentitaNFT.TokenIdNormalizzato(testo);
        if (id == null) return false;
        g.idToken = id;
        g.parti = List.of();
        g.fonte = FONTE_MANO;
        g.problema = "";
        return true;
    }

    /**
     * Controlli che dipendono dalla riga intera: una riga da dividere non deve essere collegata ad altri movimenti (campo 20, i
     * collegamenti dei trasferimenti e degli scambi classificati non si possono dividere) né avere due gambe dello stesso contratto da
     * dividere. Scrive il problema sulle gambe interessate.
     */
    static void ControllaRighe(Map<String, String[]> mappa, List<Gamba> gambe) {
        for (Map.Entry<String, List<Gamba>> e : PerRiga(gambe).entrySet()) {
            String[] v = mappa.get(e.getKey());
            long daDividere = e.getValue().stream().filter(Gamba::SiDivide).count();
            for (Gamba g : e.getValue()) {
                if (!g.SiDivide()) continue;
                if (v != null && v[20] != null && !v[20].isBlank()) g.problema = "la riga è collegata ad altri movimenti e non si può dividere";
                else if (daDividere > 1) g.problema = "uscita ed entrata dello stesso contratto da dividere insieme";
            }
        }
    }

    /** @return {@code true} se ogni gamba ha il suo id (o le sue parti) e nessun problema */
    static boolean Pronta(List<Gamba> gambe) {
        if (gambe.isEmpty()) return false;
        for (Gamba g : gambe) if (!g.Risolta()) return false;
        return true;
    }

    /** Gli anni dei movimenti toccati che hanno una dichiarazione definitiva ({@code definitive}). */
    static Set<String> AnniDichiaratiToccati(List<Gamba> gambe, Set<String> definitive) {
        Set<String> out = new TreeSet<>();
        for (Gamba g : gambe) {
            if (g.data != null && g.data.length() >= 4 && definitive.contains(g.data.substring(0, 4))) out.add(g.data.substring(0, 4));
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Applicazione
    // ------------------------------------------------------------------

    /**
     * Applica la conversione: rinomina ogni gamba in {@code [etichetta ]#id (RETE:indirizzo)[ **]}, scrive l'id nel campo dei dati
     * informativi, divide le righe con più id. Ogni riga toccata finisce nello storico delle modifiche. Non fa nulla se le gambe non
     * sono pronte ({@link #Pronta}, {@link #ControllaRighe}).
     *
     * @return gli ID dei movimenti modificati o creati, vuoto se non ha fatto nulla
     */
    static List<String> Applica(Map<String, String[]> mappa, List<Gamba> gambe, String rete, String address) {
        ControllaRighe(mappa, gambe);
        if (!Pronta(gambe)) return List.of();
        //Gli ID delle righe nuove si cercano tutti prima di toccare qualunque riga: se uno manca non si cambia nulla
        Map<String, List<String>> idNuovi = new HashMap<>();
        java.util.Set<String> usati = new java.util.HashSet<>();
        for (Gamba g : gambe) {
            if (!g.SiDivide()) continue;
            List<String> ids = NuoviId(mappa, g.idMovimento, g.parti.size() - 1, usati);
            if (ids == null) {
                g.problema = "non si trova un ID libero per le righe nuove";
                return List.of();
            }
            idNuovi.put(g.idMovimento, ids);
        }
        List<String> toccati = new ArrayList<>();
        for (Map.Entry<String, List<Gamba>> e : PerRiga(gambe).entrySet()) {
            String[] v = mappa.get(e.getKey());
            if (v == null) continue;
            String prima = Importazioni.SerializzaRiga(v);
            String lignaggio = MovimentiStorico.AssicuraLignaggio(v);
            String[] originale = v.clone();
            Gamba divisa = null;
            for (Gamba g : e.getValue()) {
                if (g.SiDivide()) divisa = g;
                else Rinomina(v, g.campo, g.idToken != null ? g.idToken : g.parti.get(0)[0], rete, address);
            }
            List<String[]> nuove = divisa == null ? List.of() : Dividi(v, originale, divisa, idNuovi.get(e.getKey()), rete, address);
            MovimentiStorico.AccodaModifica(lignaggio, v[0], originale[0], prima, OP_CONVERSIONE);
            toccati.add(v[0]);
            for (String[] n : nuove) {
                mappa.put(n[0], n);
                MovimentiStorico.AccodaModifica(lignaggio, n[0], originale[0], prima, OP_CONVERSIONE);
                toccati.add(n[0]);
            }
        }
        return toccati;
    }

    private static Map<String, List<Gamba>> PerRiga(List<Gamba> gambe) {
        Map<String, List<Gamba>> out = new LinkedHashMap<>();
        for (Gamba g : gambe) out.computeIfAbsent(g.idMovimento, k -> new ArrayList<>()).add(g);
        return out;
    }

    /** Il nome della gamba nella forma per id, con l'etichetta e il segno SCAM che aveva. */
    private static void Rinomina(String[] v, int campo, String id, String rete, String address) {
        IdentitaNFT.Identita attuale = IdentitaNFT.Leggi(v[campo]);
        String etichetta = attuale == null ? "" : attuale.etichetta();
        boolean scam = Funzioni.isSCAM(v[campo].trim());
        String vecchio = v[campo].trim();
        v[campo] = IdentitaNFT.Nome(etichetta, id, rete, address, scam);
        IdentitaNFT.ScriviId(v, campo, id, true);
        SpostaPrezziPerNome(v, campo, vecchio);
    }

    /**
     * Una riga senza indirizzo o senza rete (scritta a mano) ha i prezzi personalizzati salvati per nome: quelli vicini al suo istante
     * (la lettura accetta un'ora di distanza) passano al nome nuovo. I prezzi per indirizzo e rete non dipendono dal nome.
     */
    private static void SpostaPrezziPerNome(String[] v, int campo, String vecchio) {
        String rete = Funzioni.TrovaReteDaIMovimento(v);
        if (IdentitaNFT.IsAddressEvm(v[campo == 8 ? 26 : 28]) && rete != null && !rete.isBlank()) return;
        long istante = FunzioniDate.ConvertiDatainLongMinuto(v[1]);
        if (istante <= 0) return;
        long margine = 61L * 60 * 1000;
        DatabaseH2.PrezziPersonalizzati_RinominaSimboli(Map.of(vecchio, v[campo]), istante - margine, istante + margine);
    }

    /**
     * Divide la riga {@code v} in una per parte: la riga esistente diventa la prima parte, le altre sono nuove (stesso movimento,
     * ID reso univoco). Quantità della gamba dall'explorer, altra moneta, valore e costo in proporzione; i resti degli
     * arrotondamenti vanno sulla prima parte, così le somme restano quelle di prima.
     *
     * @return le righe nuove (senza la prima, che è {@code v})
     */
    private static List<String[]> Dividi(String[] v, String[] originale, Gamba g, List<String> idNuovi, String rete, String address) {
        int campoQta = g.campo == 8 ? 10 : 13;
        int altraQta = g.campo == 8 ? 13 : 10;
        boolean uscita = Funzioni.isNegativo(originale[campoQta]);
        BigDecimal totale = g.qta;
        List<String[]> righe = new ArrayList<>();
        righe.add(v);
        for (int k = 1; k < g.parti.size(); k++) righe.add(originale.clone());
        //Campi da ripartire: altra moneta (con segno), valore in euro, valore come da CSV, costo di carico in ingresso
        for (int campo : new int[]{altraQta, 15, 14, 17}) {
            if (!Funzioni.isNumeric(originale[campo], false)) continue;
            BigDecimal tot = new BigDecimal(originale[campo].trim());
            boolean euro = campo == 15 || campo == 17;
            int scala = euro ? 2 : Math.max(tot.scale(), 18);
            BigDecimal assegnato = BigDecimal.ZERO;
            for (int k = 1; k < g.parti.size(); k++) {
                BigDecimal q = new BigDecimal(g.parti.get(k)[1]);
                BigDecimal parte = tot.multiply(q).divide(totale, PRECISIONE).setScale(scala, RoundingMode.HALF_UP);
                righe.get(k)[campo] = Testo(parte, euro);
                assegnato = assegnato.add(parte);
            }
            v[campo] = Testo(tot.subtract(assegnato), euro);
        }
        for (int k = 0; k < g.parti.size(); k++) {
            String[] r = righe.get(k);
            String q = g.parti.get(k)[1];
            r[campoQta] = uscita ? "-" + q : q;
            Rinomina(r, g.campo, g.parti.get(k)[0], rete, address);
            if (k > 0) r[0] = idNuovi.get(k - 1);
        }
        return new ArrayList<>(righe.subList(1, righe.size()));
    }

    /**
     * {@code quante} ID liberi a partire da quello del movimento (quarto segmento aumentato, {@link MovimentiCrypto#getIDUnivoco}),
     * diversi anche da quelli già presi in questa conversione ({@code usati}). {@code null} se l'ID non ha il formato atteso.
     */
    static List<String> NuoviId(Map<String, String[]> mappa, String idOriginale, int quante, java.util.Set<String> usati) {
        List<String> out = new ArrayList<>();
        String candidato = idOriginale;
        for (int k = 0; k < quante; k++) {
            String id = MovimentiCrypto.getIDUnivoco(mappa, candidato);
            while (id != null && (usati.contains(id) || id.equals(idOriginale))) {
                String succ = Incrementa(id);
                if (succ.equals(id)) return null;
                id = MovimentiCrypto.getIDUnivoco(mappa, succ);
            }
            if (id == null) return null;
            usati.add(id);
            out.add(id);
            candidato = id;
        }
        return out;
    }

    /** Un ID con il quarto segmento aumentato di uno, per cercare il successivo libero. */
    private static String Incrementa(String id) {
        String[] p = id.split("_");
        if (p.length < 5) return id;
        try {
            p[3] = String.valueOf(Integer.parseInt(p[3]) + 1);
        } catch (NumberFormatException e) {
            return id;
        }
        return String.join("_", p);
    }

    private static String Testo(BigDecimal b, boolean euro) {
        if (euro) return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
        return b.stripTrailingZeros().toPlainString();
    }

    private static BigDecimal Qta(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
