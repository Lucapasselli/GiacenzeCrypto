package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * La sezione Prestiti di Analisi Crypto (05/12/2026, {@code Analisi_Prestiti_Scelta_Interessi_Sezione.md}, decisione D-P6): i
 * prestiti con il residuo, le restituzioni e le liquidazioni con capitale, interessi e corrispettivo, i problemi (chiusure senza
 * prestito, scelte non valide, avvisi). Tutto ricavato dal registro ({@link Prestiti#Costruisci}) sulle righe di adesso, niente
 * nel database. Informativa: non scrive niente, le correzioni passano dalla finestra della classificazione.
 */
final class Principale_Prestiti {

    private Principale_Prestiti() {
    }

    /** Un prestito: riga dei fondi (a mano o AAVE) o prestito nuovo di un rinnovo. */
    record RigaPrestito(String Id, String Data, String Gruppo, String Piattaforma, String Moneta, BigDecimal Qta, BigDecimal Valore,
            BigDecimal Residuo, String Origine, int Chiusure) {
        boolean Aperto() {
            return Residuo.signum() > 0;
        }
    }

    /** Una restituzione, una liquidazione o un rinnovo, con quello che chiude. */
    record RigaChiusura(String Id, String Data, String Gruppo, String Tipo, String Esce, String Moneta, BigDecimal Debito,
            BigDecimal Capitale, BigDecimal AlMercato, BigDecimal ValorePrestiti, BigDecimal Corrispettivo, BigDecimal Mercato,
            String Note, List<Prestiti.Quota> Quote, Prestiti.Esito Esito, BigDecimal CostoCarico, BigDecimal Plusvalenza) {
    }

    /** Un problema da guardare: chiusura senza prestito, scelta non valida o avviso. */
    record RigaProblema(String Id, String Data, String Gruppo, String Tipo, String Testo, boolean Avviso) {
    }

    /** Tutto quello che la sezione mostra. */
    record Quadro(List<RigaPrestito> Prestiti, List<RigaChiusura> Chiusure, List<RigaProblema> Problemi,
            Map<String, BigDecimal> CapitaleAperto, Map<String, BigDecimal> InteressiAperti) {
    }

    /** Il quadro sulle righe di adesso (una copia della mappa), con le pile dell'opzione delle plusvalenze per wallet. */
    static Quadro Calcola() {
        String PlusXW = DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        return Calcola(new ArrayList<>(Principale.MappaCryptoWallet.values()), Prestiti.Gruppo(PlusXW != null && PlusXW.equalsIgnoreCase("SI")),
                Principale.MappaCryptoWallet);
    }

    /**
     * @param Movimenti le righe in ordine di mappa
     * @param Gruppo il gruppo della pila di una riga
     * @param PerId le righe per ID (date e monete dei prestiti citati dalle chiusure)
     */
    static Quadro Calcola(Collection<String[]> Movimenti, Function<String[], String> Gruppo, Map<String, String[]> PerId) {
        Prestiti.Registro r = Prestiti.Costruisci(Movimenti, Gruppo);
        Map<String, Integer> NumChiusure = new HashMap<>();
        for (Prestiti.Esito e : r.Chiusure.values()) for (Prestiti.Quota q : e.Quote) NumChiusure.merge(q.IdPrestito(), 1, Integer::sum);
        for (Prestiti.Esito e : r.Rinnovi.values()) for (Prestiti.Quota q : e.Quote) NumChiusure.merge(q.IdPrestito(), 1, Integer::sum);

        List<RigaPrestito> LP = new ArrayList<>();
        List<RigaChiusura> LC = new ArrayList<>();
        Map<String, BigDecimal> Cap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : Movimenti) {
            if (v == null || v.length <= 18) continue;
            String Gr = Gruppo.apply(v);
            Map<String, String> d = Derivati.Dati(v);
            if (Prestiti.IsPrestito(v) && r.Residui.containsKey(v[0])) {
                BigDecimal Qta = d.containsKey(Prestiti.CHIAVE_PRESTITO_QTA) ? Num(d.get(Prestiti.CHIAVE_PRESTITO_QTA)).abs() : Num(v[13]).abs();
                BigDecimal Res = r.Residui.get(v[0]);
                LP.add(new RigaPrestito(v[0], v[1], Gr, T(v[3]), T(v[11]), Qta, Num(v[15]), Res,
                        d.containsKey(Prestiti.CHIAVE_PRESTITO_DEBITO) ? "AAVE, token di debito" : "A mano", NumChiusure.getOrDefault(v[0], 0)));
                if (Res.signum() > 0) Cap.merge(Gr + " · " + T(v[11]), Res, BigDecimal::add);
            }
            if (Prestiti.IsRinnovo(v)) {
                Prestiti.Esito e = r.Rinnovi.get(v[0]);
                if (r.Residui.containsKey(v[0])) {
                    BigDecimal Qta = Num(v[13]).abs().subtract(Num(d.get(Prestiti.CHIAVE_DEBITO_INTERESSE)).abs());
                    BigDecimal Res = r.Residui.get(v[0]);
                    String Fondi = d.getOrDefault(Prestiti.CHIAVE_RINNOVO_FONDI, T(v[11]));
                    LP.add(new RigaPrestito(v[0], v[1], Gr, T(v[3]), Fondi, Qta, r.ValoriRinnovo.getOrDefault(v[0], BigDecimal.ZERO), Res,
                            "AAVE, rinnovo (swapDebt)", NumChiusure.getOrDefault(v[0], 0)));
                    if (Res.signum() > 0) Cap.merge(Gr + " · " + Fondi, Res, BigDecimal::add);
                }
                if (e != null) {
                    BigDecimal Val = r.ValoriRinnovo.getOrDefault(v[0], BigDecimal.ZERO);
                    LC.add(new RigaChiusura(v[0], v[1], Gr, "Rinnovo", Num(d.get(Prestiti.CHIAVE_CHIUDE_QTA)).stripTrailingZeros().toPlainString()
                            + " " + d.getOrDefault(Prestiti.CHIAVE_CHIUDE_DEBITO, ""), e.Moneta, e.Base, e.Chiusa, e.Eccedenza(), e.ValorePrestiti,
                            Val, Num(d.get(Prestiti.CHIAVE_RINNOVO_VALORE)), Note(e), e.Quote, e, null, null));
                }
            }
            Prestiti.Esito e = r.Chiusure.get(v[0]);
            if (e != null) {
                BigDecimal M = Num(v[15]);
                //Pagata in euro: nessun corrispettivo, costo e plusvalenza (il motore non scarica niente dal LiFo)
                LC.add(new RigaChiusura(v[0], v[1], Gr, Prestiti.IsLiquidazione(v) ? "Liquidazione" : "Restituzione",
                        Num(v[10]).abs().stripTrailingZeros().toPlainString() + " " + T(v[8]), e.Moneta, e.Base, e.Chiusa,
                        e.Abbinata() ? e.Eccedenza() : e.Base, e.InValuta ? null : e.ValorePrestiti, e.InValuta ? null : e.Abbinata() ? e.Corrispettivo(M) : M,
                        M, Note(e), e.Quote, e,
                        !e.InValuta && v.length > 19 && !T(v[16]).isEmpty() ? Num(v[16]) : null,
                        !e.InValuta && v.length > 19 && !T(v[19]).isEmpty() ? Num(v[19]) : null));
            }
        }

        List<RigaProblema> LPr = new ArrayList<>();
        java.util.Set<String> Senza = new java.util.HashSet<>(Prestiti.SenzaPrestito(r));
        for (String[] v : Movimenti) {
            if (v == null || !Senza.contains(v[0])) continue;
            Prestiti.Esito e = r.Chiusure.get(v[0]);
            boolean InValuta = e != null && e.InValuta;
            LPr.add(new RigaProblema(v[0], v[1], Gruppo.apply(v), Prestiti.IsLiquidazione(v) ? "Liquidazione" : "Restituzione",
                    e != null && e.SenzaDebito ? (InValuta ? "Pagata in euro senza debito estinto: non chiude nessun prestito"
                            : "Debito estinto non indicato: corrispettivo al valore di mercato")
                            : InValuta ? "Nessun prestito aperto da chiudere: la restituzione in euro non chiude niente"
                            : "Nessun prestito aperto da chiudere: corrispettivo al valore di mercato", false));
        }
        for (Prestiti.Incoerenza x : r.Incoerenze) {
            String[] v = PerId.get(x.Id());
            LPr.add(new RigaProblema(x.Id(), v == null ? "" : v[1], v == null ? "" : Gruppo.apply(v),
                    v != null && Prestiti.IsLiquidazione(v) ? "Liquidazione" : "Restituzione", x.Testo(), x.Avviso()));
        }
        LPr.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.Id(), b.Id()));

        Map<String, BigDecimal> Int = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, BigDecimal> x : r.InteressiAperti.entrySet()) Int.put(x.getKey().replace("|", " · "), x.getValue());
        return new Quadro(LP, LC, LPr, Cap, Int);
    }

    /**
     * Una riga del dettaglio sotto le tabelle della sezione: un campo (etichetta, valore e una nota breve sotto il valore), il titolo di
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

    /** Il dettaglio di un prestito: a sinistra piattaforma, origine e fondi ricevuti, a destra capitale aperto e chiusure. */
    static Dettaglio DettaglioPrestito(Quadro q, RigaPrestito p) {
        String m = " " + p.Moneta();
        List<RigaDettaglio> S = new ArrayList<>();
        S.add(RigaDettaglio.Campo("Piattaforma", p.Piattaforma() + ", gruppo " + p.Gruppo(),
                "lo chiudono solo restituzioni e liquidazioni dello stesso gruppo"));
        S.add(switch (p.Origine()) {
            case "A mano" -> RigaDettaglio.Campo("Origine", "classificato a mano come Prestito – ricezione fondi");
            case "AAVE, token di debito" -> RigaDettaglio.Campo("Origine", "giro automatico di AAVE versione 3",
                    "i fondi ricevuti nella transazione che conia il token di debito");
            default -> RigaDettaglio.Campo("Origine", "rinnovo del debito su AAVE (swapDebt)", "prende il valore del capitale chiuso del prestito vecchio");
        });
        S.add(RigaDettaglio.Campo("Fondi ricevuti", Q(p.Qta()) + m + " per " + EU(p.Valore()),
                "valore quando sono arrivati: il capitale restituito vale questo, in proporzione"));
        List<RigaDettaglio> D = new ArrayList<>();
        BigDecimal Chiuso = p.Qta().subtract(p.Residuo());
        D.add(RigaDettaglio.Campo("Capitale aperto", Q(p.Residuo()) + m, p.Aperto() ? "" : "il prestito è chiuso"));
        D.add(RigaDettaglio.Campo("Già restituiti", Q(Chiuso.max(BigDecimal.ZERO)) + m, "restituiti o liquidati"));
        boolean Primo = true;
        for (RigaChiusura c : q.Chiusure()) {
            for (Prestiti.Quota x : c.Quote()) {
                if (!x.IdPrestito().equals(p.Id())) continue;
                D.add(RigaDettaglio.Campo(Primo ? "Chiusure" : "", c.Tipo() + " del " + c.Data() + ": " + Q(x.Qta()) + m + " per " + EU(x.Valore())));
                Primo = false;
            }
        }
        if (Primo) D.add(RigaDettaglio.Campo("Chiusure", "nessuna"));
        return new Dettaglio("Prestito del " + p.Data(), S, "Stato del capitale", D);
    }

    /**
     * Il dettaglio di una restituzione, liquidazione o rinnovo: a sinistra cosa esce, moneta, debito estinto, note e problemi, a destra
     * i passi fino al corrispettivo (interessi, capitale per prestito, parte oltre il capitale).
     *
     * @param v la riga del movimento ({@code null} se non c'è più)
     */
    static Dettaglio DettaglioChiusura(Quadro q, RigaChiusura c, String[] v) {
        Prestiti.Esito e = c.Esito();
        String m = " " + c.Moneta();
        boolean Rinnovo = "Rinnovo".equals(c.Tipo());
        List<RigaDettaglio> S = new ArrayList<>();
        S.add(Rinnovo ? RigaDettaglio.Campo("Debito chiuso", c.Esce()) : RigaDettaglio.Campo("Esce", c.Esce() + ", valore di mercato " + EU(c.Mercato())));
        if (!c.Moneta().isBlank()) S.add(RigaDettaglio.Campo("Moneta del prestito", c.Moneta(), "la moneta dei prestiti che la riga chiude"));
        boolean Abbinata = e != null && !e.SenzaDebito && !e.SenzaAbbinamento();
        if (Abbinata) S.add(RigaDettaglio.Campo("Debito estinto", Q(c.Debito()) + m, "capitale più interessi"));
        if (e != null) {
            List<String> Note = new ArrayList<>();
            if (e.Scelta) Note.add("prestiti scelti");
            if (e.InteressiPrima) Note.add("interessi prima");
            if (!Note.isEmpty()) S.add(RigaDettaglio.Campo("Note", String.join(", ", Note),
                    e.Scelta ? "chiude i prestiti scelti nella finestra di chiusura, non i più vecchi" : "il pagamento va prima agli interessi, poi al capitale"));
            if (e.InteressiRimasti.signum() > 0) S.add(RigaDettaglio.Campo("Interessi aperti", Q(e.InteressiRimasti) + m,
                    "dichiarati e non coperti dal pagamento: la restituzione successiva li propone"));
            if (e.AvvisoMoneta != null) S.add(RigaDettaglio.Campo("Avviso", "prestito aperto in " + e.AvvisoMoneta + " prima del movimento",
                    "resta aperto, la riga chiude il debito in " + c.Moneta() + " scelto a mano"));
        }
        for (RigaProblema x : q.Problemi()) {
            if (x.Id().equals(c.Id())) S.add(RigaDettaglio.Campo(x.Avviso() ? "Avviso" : "Problema", Frase(x.Testo())));
        }
        if (v != null && !Rinnovo && q.Problemi().stream().anyMatch(x -> x.Id().equals(c.Id())))
            S.add(RigaDettaglio.Campo("Correzione", GUI_ChiusuraPrestito.DaChiedere(v) ? "con Correggi la chiusura"
                    : "annullando la classificazione della transazione", GUI_ChiusuraPrestito.DaChiedere(v) ? "" : "la riga è del giro automatico di AAVE"));

        List<RigaDettaglio> D = new ArrayList<>();
        if (e != null && e.InValuta) {
            //Pagata in euro: nessun corrispettivo, si vede solo cosa chiude
            int n = 1;
            BigDecimal Int = e.Interessi.add(e.InteressiNuovi);
            if (Int.signum() > 0) D.add(RigaDettaglio.Campo((n++) + ". Interessi", Q(Int) + m, "pagati per primi"));
            for (Prestiti.Quota x : c.Quote()) {
                String Data = q.Prestiti().stream().filter(p -> p.Id().equals(x.IdPrestito())).map(RigaPrestito::Data).findFirst().orElse(x.IdPrestito());
                D.add(RigaDettaglio.Campo((n++) + ". Capitale", Q(x.Qta()) + m, (e.Scelta ? "prestito scelto del " : "prestito del ") + Data));
            }
            BigDecimal Oltre = e.Eccedenza().subtract(e.InteressiPrima ? Int : e.Interessi).max(BigDecimal.ZERO);
            if (Oltre.signum() > 0) D.add(RigaDettaglio.Campo((n++) + ". Oltre il capitale", Q(Oltre) + m, "oltre i prestiti aperti"));
            D.add(RigaDettaglio.Campo("Corrispettivo", "nessuno", e.SenzaDebito ? "pagata in euro, debito estinto non indicato: non chiude nessun prestito"
                    : "escono euro: il motore non calcola nessuna plusvalenza"));
            return new Dettaglio(c.Tipo() + " del " + c.Data(), S, "Cosa chiude", D);
        }
        if (e == null || e.SenzaDebito || e.SenzaAbbinamento()) {
            D.add(RigaDettaglio.Campo("Corrispettivo", EU(c.Corrispettivo()), e != null && e.SenzaDebito
                    ? "debito estinto non indicato: vale il valore di mercato"
                    : "nessun prestito aperto in " + c.Moneta() + " nel gruppo prima del movimento: vale il valore di mercato"));
            return new Dettaglio(c.Tipo() + " del " + c.Data(), S, "Come si arriva al corrispettivo", D);
        }
        if (Rinnovo) {
            D.add(RigaDettaglio.Campo("Capitale chiuso", Q(e.Chiusa) + m + " = " + EU(e.ValorePrestiti), "al valore dei prestiti chiusi"));
            D.add(RigaDettaglio.Campo("Prestito nuovo", EU(c.Corrispettivo()), "eredita il valore del capitale chiuso"));
            return new Dettaglio(c.Tipo() + " del " + c.Data(), S, "Come passa il valore", D);
        }
        BigDecimal M = c.Mercato();
        int n = 1;
        BigDecimal Int = e.Interessi.add(e.InteressiNuovi);
        if (e.InteressiPrima && Int.signum() > 0) {
            D.add(RigaDettaglio.Campo((n++) + ". Interessi", Q(Int) + m + " = " + EU(Parte(M, Int, e.Base)), "pagati per primi, al valore di mercato"
                    + (e.Interessi.signum() > 0 && e.InteressiNuovi.signum() > 0 ? " (" + Q(e.Interessi) + " già aperti, " + Q(e.InteressiNuovi)
                    + (e.DaTokenDebito ? " maturati alla chiusura)" : " dichiarati)") : "")));
        } else if (!e.InteressiPrima && e.Interessi.signum() > 0) {
            D.add(RigaDettaglio.Campo((n++) + ". Interessi", Q(e.Interessi) + m + " = " + EU(Parte(M, e.Interessi, e.Base)),
                    "maturati sul debito, al valore di mercato"));
        }
        for (Prestiti.Quota x : c.Quote()) {
            String Data = q.Prestiti().stream().filter(p -> p.Id().equals(x.IdPrestito())).map(RigaPrestito::Data).findFirst().orElse(x.IdPrestito());
            D.add(RigaDettaglio.Campo((n++) + ". Capitale", Q(x.Qta()) + m + " = " + EU(x.Valore()),
                    (e.Scelta ? "prestito scelto del " : "prestito del ") + Data + ", al valore del prestito"));
        }
        BigDecimal Oltre = e.Eccedenza().subtract(e.InteressiPrima ? Int : e.Interessi).max(BigDecimal.ZERO);
        if (Oltre.signum() > 0) D.add(RigaDettaglio.Campo((n++) + ". Oltre il capitale", Q(Oltre) + m + " = " + EU(Parte(M, Oltre, e.Base)),
                "oltre i prestiti aperti, al valore di mercato"));
        D.add(RigaDettaglio.Campo("Corrispettivo", EU(c.Corrispettivo()), c.Corrispettivo().compareTo(M.setScale(2, java.math.RoundingMode.HALF_UP)) == 0
                ? "uguale al valore di mercato" : "invece dei " + EU(M) + " di mercato"));
        AggiungiLifo(q, c, D);
        return new Dettaglio(c.Tipo() + " del " + c.Data(), S, "Come si arriva al corrispettivo", D);
    }

    /**
     * Il lato del LiFo di una restituzione o liquidazione: quali lotti ha scaricato il motore (dal più recente), da quale movimento
     * arrivano e con che costo, poi costo di carico e plusvalenza. Il corrispettivo lo dice il registro dei prestiti, il costo lo dice il
     * LiFo, e la differenza fra i due è la plusvalenza: qui si vede da dove nasce. Niente se il motore non ha registrato la riga.
     */
    private static void AggiungiLifo(Quadro q, RigaChiusura c, List<RigaDettaglio> D) {
        Calcoli_PlusvalenzeNew.LifoXID lifo = Calcoli_PlusvalenzeNew.getIDLiFo(c.Id());
        if (lifo == null || lifo.Get_CryptoStackUscito().isEmpty()) return;
        D.add(RigaDettaglio.Sezione("Cosa scarica il LiFo (da qui nasce la plusvalenza)"));
        java.util.Set<String> Chiusi = new java.util.HashSet<>();
        for (Prestiti.Quota x : c.Quote()) Chiusi.add(x.IdPrestito());
        boolean DiversoDaiChiusi = false;
        int i = 1;
        for (String[] l : lifo.Get_CryptoStackUscito()) {
            String Id = l[3] == null ? "" : l[3];
            String Qta = Q(Num(l[1])) + " " + l[0] + " = " + EU(Num(l[2]));
            if (Id.isBlank()) {
                D.add(RigaDettaglio.Campo((i++) + ". Lotto", Qta, "manca nel LiFo: costo zero"));
                DiversoDaiChiusi = true;
                continue;
            }
            String[] o = Principale.MappaCryptoWallet.get(Id);
            String Data = o == null ? "" : T(o[1]);
            String Origine;
            if (Prestiti.IsPrestito(o) || Prestiti.IsRinnovo(o)) {
                boolean Chiuso = Chiusi.contains(Id);
                DiversoDaiChiusi |= !Chiuso;
                Origine = "fondi del prestito del " + Data + (Chiuso ? ", uno di quelli che la riga chiude"
                        : ", non fra quelli che la riga chiude");
            } else {
                DiversoDaiChiusi = true;
                Origine = "caricato il " + Data + " con un movimento che non è un prestito";
            }
            D.add(RigaDettaglio.Campo((i++) + ". Lotto", Qta, Origine));
        }
        if (c.CostoCarico() == null) return;
        D.add(RigaDettaglio.Campo("Costo di carico", EU(c.CostoCarico()), "somma dei lotti scaricati"));
        if (c.Plusvalenza() == null) return;
        String Nota = "corrispettivo meno costo di carico";
        if (c.Plusvalenza().abs().compareTo(new BigDecimal("0.005")) >= 0 && DiversoDaiChiusi)
            Nota += "\nIl LiFo scarica i lotti più recenti della moneta, non quelli del prestito che la riga chiude"
                    + "\nIl costo è quello dei lotti, il corrispettivo è il valore del prestito chiuso";
        D.add(RigaDettaglio.Campo("Plusvalenza", EU(c.Plusvalenza()), Nota));
    }

    /** Il valore di mercato della parte indicata del debito estinto, in proporzione. */
    private static BigDecimal Parte(BigDecimal Mercato, BigDecimal Parte, BigDecimal Base) {
        return Base.signum() <= 0 ? BigDecimal.ZERO : Mercato.multiply(Parte, java.math.MathContext.DECIMAL128).divide(Base, java.math.MathContext.DECIMAL128);
    }

    /** Il dettaglio di un problema: in testa problema e gravità, poi i dati e il calcolo della chiusura. */
    static Dettaglio DettaglioProblema(Quadro q, RigaProblema x, String[] v) {
        List<RigaDettaglio> S = new ArrayList<>();
        S.add(RigaDettaglio.Campo(x.Avviso() ? "Avviso" : "Problema", Frase(x.Testo())));
        S.add(RigaDettaglio.Campo("Gravità", x.Avviso() ? "avviso" : "da correggere", x.Avviso()
                ? "la riga è calcolata come è stata scelta, da controllare" : "la riga non è calcolata come indicato o non trova il prestito"));
        for (RigaChiusura c : q.Chiusure()) {
            if (!c.Id().equals(x.Id())) continue;
            Dettaglio d = DettaglioChiusura(q, c, v);
            //Il problema è già in testa: dalla chiusura non si ripete
            for (RigaDettaglio r : d.Sinistra()) if (!r.Valore().equals(Frase(x.Testo()))) S.add(r);
            return new Dettaglio(d.Titolo(), S, d.TitoloDestra(), d.Destra());
        }
        return new Dettaglio(x.Tipo() + " del " + x.Data(), S, "", List.of());
    }

    /** La frase con la maiuscola in testa, il punto in fondo e ogni frase interna su una riga sua. */
    private static String Frase(String t) {
        if (t == null || t.isBlank()) return "";
        String s = t.trim();
        s = Character.toUpperCase(s.charAt(0)) + s.substring(1);
        //Una frase per riga: il punto dopo una lettera seguito da una maiuscola (mai il punto decimale di un numero)
        s = s.replaceAll("(?<=[\\p{L})])\\. (?=\\p{Lu})", ".\n");
        return s.endsWith(".") ? s : s + ".";
    }

    private static String Q(BigDecimal b) {
        return b == null ? "" : b.stripTrailingZeros().toPlainString();
    }

    /** Importo in euro con il simbolo, per il dettaglio. */
    private static String EU(BigDecimal b) {
        return E(b) + " €";
    }

    private static String E(BigDecimal b) {
        return b == null ? "" : b.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    /** Le note di una chiusura: scelte dell'utente, interessi prima, interessi lasciati aperti, avviso. */
    private static String Note(Prestiti.Esito e) {
        List<String> N = new ArrayList<>();
        if (e.Scelta) N.add("prestiti scelti");
        if (e.InteressiPrima) N.add("interessi prima");
        if (e.InteressiRimasti.signum() > 0) N.add("restano aperti " + e.InteressiRimasti.stripTrailingZeros().toPlainString() + " di interessi");
        if (e.AvvisoMoneta != null) N.add("prestito aperto in " + e.AvvisoMoneta);
        if (e.InValuta) N.add("pagata in euro");
        if (e.SenzaAbbinamento()) N.add(e.SenzaDebito ? "senza debito estinto" : "senza prestito");
        return String.join(", ", N);
    }

    private static String T(String s) {
        return s == null ? "" : s.trim();
    }

    private static BigDecimal Num(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim());
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }
}
