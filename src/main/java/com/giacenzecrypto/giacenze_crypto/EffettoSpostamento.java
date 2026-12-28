package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.OpzioniUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.AnnoRw;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Effetto;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * Che cosa cambierebbe spostando dei wallet in un gruppo: righi, bollo e plusvalenza, adesso e dopo ({@link Principale_GruppiVista#Prova}). Su un archivio piccolo
 * lo calcola da solo, altrimenti c'è un pulsante con il tempo che ci vuole: durante il calcolo la finestra è ferma.
 */
final class EffettoSpostamento extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient Map<String, Effetto> fatti = new HashMap<>();
    private long passata = -1, cambi = -1;
    private transient List<String> presentati = List.of(), presentatiRt = List.of();
    private final transient Runnable cambiato;
    private final boolean dialogo;

    /**
     * @param cambiato da chiamare quando cambia l'altezza, {@code null} se non serve
     * @param dialogo sta in una finestra di dialogo, dove i caratteri sono più grandi
     */
    EffettoSpostamento(Runnable cambiato, boolean dialogo) {
        super(new BorderLayout());
        setOpaque(false);
        this.cambiato = cambiato;
        this.dialogo = dialogo;
    }

    /**
     * @param gruppo dove andrebbero, {@code null} per svuotare la scheda
     * @param presentati gli anni il cui W/RW è già stato presentato
     * @param presentatiRt gli anni il cui T/RT è già stato presentato
     */
    void Mostra(Collection<String> wallet, String gruppo, List<String> presentati, List<String> presentatiRt) {
        this.presentati = presentati;
        this.presentatiRt = presentatiRt;
        Fai(wallet, gruppo, false);
    }

    /** Butta i numeri tenuti da parte: le opzioni del W/RW e i prezzi li cambiano senza che si veda da {@code Passate} o {@code CambiGruppi}. */
    void Dimentica() {
        fatti.clear();
    }

    private void Fai(Collection<String> wallet, String gruppo, boolean richiesta) {
        if (gruppo == null || wallet.isEmpty()) {
            Metti(List.of());
            return;
        }
        //il bollo e i periodi cambiano i righi senza rifare le plusvalenze
        if (passata != Calcoli_PlusvalenzeNew.Passate() || cambi != DatabaseH2.CambiGruppi()) fatti.clear();
        passata = Calcoli_PlusvalenzeNew.Passate();
        cambi = DatabaseH2.CambiGruppi();
        List<String> anni = Principale_GruppiVista.AnniDaProvare(presentati, LocalDate.now());
        //anche i gruppi di adesso: dopo uno spostamento la stessa prova dà altri numeri
        StringBuilder k = new StringBuilder(gruppo);
        for (String w : wallet) k.append('|').append(w).append('=').append(DatabaseH2.Pers_GruppoWallet_Leggi(w, true));
        String chiave = k.toString();
        long durata = Principale_GruppiVista.Durata(anni.size());
        Effetto e = fatti.get(chiave);
        if (e == null && (richiesta || durata <= Prove.DA_SOLA)) {
            Map<String, String> spostati = new TreeMap<>();
            for (String w : wallet) spostati.put(w, gruppo);
            Cursor prima = getCursor();
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                fatti.put(chiave, e = Principale_GruppiVista.Prova(spostati, anni));
                passata = Calcoli_PlusvalenzeNew.Passate();
            } finally {
                setCursor(prima);
            }
        }
        if (e != null) {
            Metti(Numeri(e, presentati, presentatiRt));
            return;
        }
        long s = Math.max(1, Math.round(durata / 1000.0));
        List<JComponent> l = new ArrayList<>();
        List<String> toccabili = Principale_GruppiVista.Toccabili(presentati, presentatiRt);
        String possono = Principale_GruppiVista.PossonoCambiare();
        if (!toccabili.isEmpty()) l.add(Fatto("Hai già presentato " + Principale_GruppiVista.Elenco(toccabili), Character.toUpperCase(possono.charAt(0)) + possono.substring(1) + "."));
        l.add(Spento("Ci vuole circa " + (s == 1 ? "un secondo" : s + " secondi") + ", e intanto la finestra resta ferma."));
        l.add(Pulsante("Calcola che cosa cambia", "Calcolatrice", false, () -> Fai(wallet, gruppo, true)));
        Metti(l);
    }

    private void Metti(List<JComponent> l) {
        for (JComponent c : l) if (dialogo) ImportUI.Pronto(c);
        SchedaUI.Metti(this, 9, l);
        Icone.AdattaIconeAlTema(this);
        if (cambiato != null) cambiato.run();
    }

    static JComponent Fatto(String titolo, String testo) {
        return MascheraUI.Colonna(1, Titolone(titolo, 0f), GUI_Dashboard.TestoACapo(testo));
    }

    /** I numeri che cambiano in una tabellina, e in una frase quelli che restano uguali. */
    static List<JComponent> Numeri(Effetto e, List<String> presentati, List<String> presentatiRt) {
        List<String[]> r = new ArrayList<>();
        r.add(new String[] {"", "Adesso", "Dopo"});
        List<String> uguali = new ArrayList<>(), diversi = new ArrayList<>(), incerti = new ArrayList<>();
        boolean bolloUguale = true;
        for (AnnoRw a : e.rw()) {
            if (!a.Diverso()) {
                uguali.add(a.anno());
                continue;
            }
            diversi.add(a.anno());
            if (a.prima().righi() != a.dopo().righi()) r.add(new String[] {"Righi W/RW " + a.anno(), String.valueOf(a.prima().righi()), String.valueOf(a.dopo().righi())});
            if (!a.BolloCerto()) incerti.add(a.anno());
            else if (a.prima().bollo().compareTo(a.dopo().bollo()) != 0) {
                bolloUguale = false;
                r.add(new String[] {"Bollo " + a.anno(), SezioniUI.ConSimbolo(a.prima().bollo()), SezioniUI.ConSimbolo(a.dopo().bollo())});
            }
        }
        List<String> fuori = presentati.stream().filter(a -> e.rw().stream().noneMatch(x -> x.anno().equals(a))).toList();
        List<String> plus = e.plusPrima() == null ? List.of() : Principale_OpzioniVista.AnniCambiati(List.of(e.plusPrima(), e.plusDopo()));
        for (String a : plus) r.add(new String[] {"Plusvalenza " + a, SezioniUI.ConSimbolo(e.plusPrima().getOrDefault(a, BigDecimal.ZERO)), SezioniUI.ConSimbolo(e.plusDopo().getOrDefault(a, BigDecimal.ZERO))});
        List<JComponent> l = new ArrayList<>();
        if (r.size() > 1) l.add(Tabellina(r, -1));
        List<String> frasi = new ArrayList<>();
        if (!uguali.isEmpty()) frasi.add("Per " + Principale_GruppiVista.Elenco(uguali) + " il W/RW resta uguale.");
        if (!diversi.isEmpty() && bolloUguale && incerti.size() < diversi.size()) frasi.add(incerti.isEmpty() ? "Il bollo non cambia." : "Dove si può calcolare, il bollo non cambia.");
        if (!incerti.isEmpty()) frasi.add("Il bollo per " + Principale_GruppiVista.Elenco(incerti) + " non si può confrontare: qualche rigo ha un errore o non ha il prezzo.");
        if (e.plusPrima() == null) frasi.add("Le plusvalenze non cambiano: i costi LiFo non sono separati per gruppo.");
        else if (plus.isEmpty()) frasi.add("Le plusvalenze non cambiano.");
        if (!fuori.isEmpty()) frasi.add("Nel confronto non c'è il W/RW per " + Principale_GruppiVista.Elenco(fuori) + ", già presentato.");
        if (!frasi.isEmpty()) l.add(Spento(String.join("\n", frasi)));
        //ogni quadro ha i suoi anni: un W/RW diverso, o una plusvalenza diversa in un T/RT già presentato
        List<String> toccati = java.util.stream.Stream.concat(presentati.stream().filter(diversi::contains), presentatiRt.stream().filter(plus::contains)).distinct().sorted().toList();
        if (!toccati.isEmpty()) {
            l.add(Fatto("Hai già presentato " + Principale_GruppiVista.Elenco(toccati), "Con questo spostamento il calcolo " + (toccati.size() == 1 ? "di quell'anno" : "di quegli anni") + " non è più quello presentato."));
        }
        return l;
    }
}
