package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Il SOL che il wallet versa ai conti di una posizione di liquidità su Solana (l'«affitto»: conto della posizione, mint dell'NFT, tick
 * array...) e che la chiusura gli restituisce. Sulla blockchain si vede uscire e rientrare, ma è sempre del wallet. Vale per i
 * protocolli riconosciuti da {@link Trans_Solana} ({@code CONTI_RIMBORSABILI}: Orca e, dove verificato su transazioni vere, gli altri).
 * <p>
 * L'importazione lo tiene fuori dalla gamba SOL dello scambio contro l'NFT ({@link Trans_Solana#VariazioneSolContiTokenPropri}) e lo
 * sposta con due giroconti ({@code TI}) dal wallet al sottowallet {@value #SOTTOWALLET}, e indietro alla chiusura: il saldo del
 * wallet resta uguale a quello della blockchain e il SOL parcheggiato si vede, con un nome che dice cos'è. Un giroconto fra
 * sottowallet dello stesso wallet non ha effetti fiscali (stesso gruppo, stessa pila del LiFo).
 * <p>
 * <b>Un libro per conto</b>, come per lo staking ({@link StakingSolana}) e per i conti token ({@link AffittoContiToken}): ogni apertura
 * registra quanto il conto ha avuto, ogni rimborso riporta al massimo altrettanto. Con un libro per wallet una posizione vecchia, il
 * cui affitto stava nella gamba SOL, consumerebbe il deposito di una nuova (e viceversa). Il libro sta nel campo {@code [47]} della
 * prima riga del giroconto ({@value #CHIAVE}) e si ricostruisce dall'archivio.
 * <p>
 * <b>Solo per le importazioni da adesso in poi.</b> Un conto che il libro non ha (posizione aperta da un'importazione precedente, che
 * l'affitto lo contava nello scambio) restituisce il rimborso nella gamba SOL come prima, così apertura e chiusura restano coerenti.
 * Le righe si scrivono dopo la divisione delle commissioni ({@link PosizioniLiquidita#ClassificaOrca}), che non deve vedere righe in
 * più nella transazione. Logica senza Swing.
 */
final class CauzionePosizioni {

    private CauzionePosizioni() {}

    /** Nome del sottowallet in cui sta il SOL dell'affitto delle posizioni, uno per tutti i protocolli (scelta dell'utente, 14/12/2026). */
    static final String SOTTOWALLET = "Deposito cauzionale";

    /** Chiave del campo {@code [47]} con i conti e quanto affitto hanno ancora nel sottowallet (positivo al versamento, negativo al ritorno). */
    static final String CHIAVE = "cauzioneConti";

    /** Nota delle righe: dice cos'è, perché il giro si vede sulla blockchain. */
    static final String NOTA = "Deposito in SOL dei conti di una posizione di liquidità. Resta del wallet e torna alla chiusura. Non è una spesa.";

    /** Primo numero d'ordine delle righe nell'ID: dopo quelle dello scambio della stessa transazione (001, 002...). */
    static final int NUMERO_MOVIMENTO = 900;

    /**
     * Il SOL che ogni conto ha adesso nel sottowallet per quel wallet Solana, ricostruito dalle righe.
     * @param archivio movimenti già in archivio
     * @param indirizzo indirizzo del wallet (le firme e gli indirizzi Solana distinguono maiuscole e minuscole)
     * @return conto → SOL (solo positivi)
     */
    static Map<String, BigDecimal> Libro(Collection<String[]> archivio, String indirizzo) {
        return AffittoContiToken.Libro(archivio, indirizzo, CHIAVE);
    }

    /**
     * Esito di una transazione.
     *
     * @param netto SOL da spostare: positivo se il wallet versa (verso il sottowallet), negativo se gli torna
     * @param segnati per conto, quanto va nel libro
     */
    record Esito(BigDecimal netto, Map<String, BigDecimal> segnati) {}

    /**
     * Quanto dei conti delle posizioni va davvero spostato da o verso il sottowallet, conto per conto, e aggiorna il libro.
     * @param variazioni conto → variazione in SOL nella transazione ({@link Trans_Solana#VariazioniContiPosizione}): positiva se il
     *        wallet versa l'affitto, negativa se gli viene restituito
     * @param libro aggiornato
     * @return se il wallet versa, tutto; se gli viene restituito, per ogni conto la parte che il libro ha (al massimo tutta). Il
     *         resto non è stato versato dalle importazioni di adesso: resta nella gamba SOL dello scambio
     */
    static Esito Applica(Map<String, BigDecimal> variazioni, Map<String, BigDecimal> libro) {
        BigDecimal netto = BigDecimal.ZERO;
        Map<String, BigDecimal> segnati = new java.util.LinkedHashMap<>();
        if (variazioni == null) return new Esito(netto, segnati);
        for (Map.Entry<String, BigDecimal> e : variazioni.entrySet()) {
            BigDecimal d = e.getValue();
            BigDecimal nelLibro = libro.getOrDefault(e.getKey(), BigDecimal.ZERO);
            if (d.signum() > 0) {
                netto = netto.add(d);
                segnati.put(e.getKey(), d);
                libro.put(e.getKey(), nelLibro.add(d));
            } else if (d.signum() < 0 && nelLibro.signum() > 0) {
                BigDecimal reso = d.negate().min(nelLibro);
                netto = netto.subtract(reso);
                segnati.put(e.getKey(), reso.negate());
                libro.put(e.getKey(), nelLibro.subtract(reso));
            }
        }
        libro.values().removeIf(q -> q.signum() <= 0);
        return new Esito(netto, segnati);
    }

    /**
     * Scrive nell'archivio i giroconti delle transazioni importate che versano o restituiscono l'affitto. Da chiamare dopo le
     * classificazioni delle posizioni ({@link PosizioniLiquidita#ClassificaOrca}).
     * @param transazioni transazioni appena importate
     * @param IDScritti ID dell'importazione, a cui si aggiungono quelli delle righe nuove
     * @param mappa archivio
     * @param idDocumento documento di origine delle righe (0 se nessuno)
     * @return le righe scritte
     */
    static int Scrivi(Map<String, TransazioneDefi> transazioni, List<String> IDScritti, Map<String, String[]> mappa, int idDocumento) {
        int scritte = 0;
        for (TransazioneDefi t : transazioni.values()) {
            if (t.Cauzione == null || t.Cauzione.signum() == 0 || t.HashTransazione == null) continue;
            List<String[]> righe = Righe(t, mappa);
            if (righe.isEmpty()) continue;
            //Il libro per conto si ricostruisce da qui: la prima riga porta i conti e quanto hanno ricevuto o reso
            AffittoContiToken.Segna(righe, t.CauzioneSegnati, CHIAVE);
            //Una riga alla volta: l'ID univoco della seconda deve tener conto della prima, già in archivio
            for (String[] st : righe) {
                Principale.Funzione_AggiornaMappaWallets(st);
                st[0] = MovimentiCrypto.getIDUnivoco(mappa, st[0]);
                if (idDocumento > 0 && st.length > 41 && DocumentiFonte.IdDaCampo41(st[41]) <= 0) {
                    st[41] = DocumentiFonte.ConOrigine(st[41], String.valueOf(idDocumento));
                }
                mappa.put(st[0], st);
                IDScritti.add(st[0]);
                scritte++;
            }
            //Collegate fra loro con gli ID definitivi, come ogni giroconto
            righe.get(0)[20] = righe.get(1)[0];
            righe.get(1)[20] = righe.get(0)[0];
            System.out.println("Deposito cauzionale: " + t.Cauzione.stripTrailingZeros().toPlainString() + " SOL "
                    + (t.Cauzione.signum() > 0 ? "versati" : "restituiti") + " (transazione " + t.HashTransazione.substring(0, Math.min(8, t.HashTransazione.length())) + "...)");
        }
        return scritte;
    }

    /**
     * Le due righe del giroconto di una transazione: l'uscita e l'entrata, in quest'ordine. Versando, dal sottowallet
     * {@code Wallet} (l'indirizzo) a {@value #SOTTOWALLET}; restituendo, al contrario.
     * @param t transazione con {@link TransazioneDefi#Cauzione} diversa da zero
     * @param mappa archivio, per il prezzo del SOL dalle righe della stessa transazione e per il suo identificativo
     * @return vuoto se le righe non si possono costruire
     */
    static List<String[]> Righe(TransazioneDefi t, Map<String, String[]> mappa) {
        List<String[]> righe = new ArrayList<>();
        BigDecimal importo = t.Cauzione.abs();
        boolean versa = t.Cauzione.signum() > 0;
        long istante = FunzioniDate.ConvertiDatainLongSecondo(t.DataOra);
        String wallet = t.Wallet + " (" + t.Rete + ")";
        String identificazione = "BC." + t.Rete + "." + t.Wallet + "." + t.HashTransazione;
        String prezzo = PrezzoDalloScambio(mappa, t, importo);
        String da = versa ? "Wallet" : SOTTOWALLET;
        String a = versa ? SOTTOWALLET : "Wallet";
        String[] uscita = MovimentiCrypto.creaMovimento(Sol(importo.negate(), t.Rete), null, wallet, da, istante, prezzo,
                prezzo == null ? null : "Prezzo del SOL nella transazione", NUMERO_MOVIMENTO, 1, null, NOTA, "A", t.HashTransazione,
                "TRASFERIMENTO INTERNO", identificazione);
        String[] entrata = MovimentiCrypto.creaMovimento(null, Sol(importo, t.Rete), wallet, a, istante, prezzo,
                prezzo == null ? null : "Prezzo del SOL nella transazione", NUMERO_MOVIMENTO, 2, null, NOTA, "A", t.HashTransazione,
                "TRASFERIMENTO INTERNO", identificazione);
        if (uscita == null || entrata == null) return righe;
        for (String[] r : new String[][]{uscita, entrata}) {
            r[23] = t.Blocco == null ? "" : t.Blocco;
            righe.add(r);
        }
        return righe;
    }

    private static Moneta Sol(BigDecimal qta, String rete) {
        Moneta m = new Moneta();
        m.SetNome("SOL");
        m.Tipo = "Crypto";
        m.Qta = qta.toPlainString();
        m.MonetaAddress = "SOL";
        m.SetNomeEsteso("SOL");
        m.SetRete(rete);
        return m;
    }

    /**
     * Valore in euro dell'importo, al prezzo del SOL che le righe della stessa transazione già hanno (la gamba SOL dello scambio):
     * evita una nuova ricerca di prezzo per pochi centesimi. {@code null} se nessuna riga ne ha uno, e allora lo cerca
     * {@link MovimentiCrypto#creaMovimento}.
     */
    private static String PrezzoDalloScambio(Map<String, String[]> mappa, TransazioneDefi t, BigDecimal importo) {
        String portafoglio = t.Wallet == null ? "" : t.Wallet.trim();
        for (String[] v : mappa.values()) {
            if (v.length <= 24 || v[24] == null || !v[24].trim().equals(t.HashTransazione.trim())) continue;
            if (v[3] == null || !v[3].split("\\(")[0].trim().equals(portafoglio)) continue;
            for (int g = 0; g < 2; g++) {
                String moneta = g == 0 ? v[8] : v[11];
                BigDecimal qta = Numero(g == 0 ? v[10] : v[13]).abs();
                BigDecimal valore = Numero(v[15]).abs();
                if ("SOL".equalsIgnoreCase(Testo(moneta)) && qta.signum() > 0 && valore.signum() > 0) {
                    return valore.multiply(importo).divide(qta, 2, RoundingMode.HALF_UP).toPlainString();
                }
            }
        }
        return null;
    }

    private static String Testo(String s) {
        return s == null ? "" : s.trim();
    }

    private static BigDecimal Numero(String s) {
        try {
            return s == null || s.isBlank() ? BigDecimal.ZERO : new BigDecimal(s.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
