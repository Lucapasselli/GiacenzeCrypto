package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_CommissioniInRiga.Parte;
import com.giacenzecrypto.giacenze_crypto.Principale_CommissioniInRiga.Quadro;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Quello che la scheda <i>Transazioni Crypto</i> racconta di un movimento e di un gruppo di movimenti (25/12/2026), senza Swing.
 *
 * <p><b>Nessuna regola propria</b>: plusvalenza, costi e realizzo sono quelli che il motore ha scritto nella riga, i totali vengono da
 * {@link Principale_PlusvalenzeAliquote#Totali} e {@link Derivati#TotaleRisultato}, che cosa è un errore da {@link Principale_Errori}, i movimenti
 * della stessa operazione da {@link OperazioniCalcolate}, un movimento sui derivati lo spiega {@link Principale_GiroMovimento#Spiega}.</p>
 */
final class Principale_TransazioniVista {

    /** Che cosa manca a un movimento, il testo della colonna <i>Da sistemare</i>. */
    static final String CLASSIFICARE = "Da classificare", SENZA_PREZZO = "Senza prezzo", MANCA_COSTO = "Manca il costo";

    /** I riquadri in alto. Ogni movimento sta in uno solo, tranne <i>Da sistemare</i>, che li attraversa. */
    enum Famiglia {
        TUTTI("Tutti", "Tutti"), ACQUISTI("Acquisti e vendite", "Acquisti"), SCAMBI("Scambi e commissioni", "Scambi"), PREMI("Premi", "Premi"),
        DEPOSITI("Depositi e prelievi", "Depositi"), DERIVATI("Derivati", "Derivati"), SISTEMARE("Da sistemare", "Da sistemare");

        final String nome, corto;

        Famiglia(String nome, String corto) {
            this.nome = nome;
            this.corto = corto;
        }

        boolean Comprende(String[] v) {
            return this == TUTTI || (this == SISTEMARE ? !DaSistemare(v).isEmpty() : Di(v) == this);
        }

        /** Dalla categoria dell'ID e dal marcatore dei derivati: la descrizione del movimento la può cambiare l'utente. */
        static Famiglia Di(String[] v) {
            if (!Derivati.Tipo(v).isEmpty() && !Derivati.IsDual(v)) return DERIVATI;
            return switch (Categoria(v)) {
                case "AC", "VC" -> ACQUISTI;
                case "SC", "SF", "CM" -> SCAMBI;
                case "RW" -> PREMI;
                default -> DEPOSITI;
            };
        }
    }

    private Principale_TransazioniVista() {
    }

    static String Categoria(String[] v) {
        String[] id = v[0].split("_");
        return id.length > 4 ? id[4].trim().toUpperCase(java.util.Locale.ROOT) : "";
    }

    /** La prima cosa da correggere, nello stesso ordine dell'elenco degli errori, vuoto se non manca niente. */
    static String DaSistemare(String[] v) {
        return Principale_Errori.NonClassificato(v) ? CLASSIFICARE : Principale_Errori.SenzaPrezzo(v) ? SENZA_PREZZO : Principale_Errori.LifoMancante(v) ? MANCA_COSTO : "";
    }

    /** La colonna della tabella su cui {@link JTableConTooltipIcone} spiega quel problema, -1 se non c'è. */
    static int ColonnaDelProblema(String daSistemare) {
        return switch (daSistemare) {
            case CLASSIFICARE -> 5;
            case SENZA_PREZZO -> 15;
            case MANCA_COSTO -> 19;
            default -> -1;
        };
    }

    // ------------------------------------------------------------------------------------------------ riquadri e totali

    /** Quello che scrive un riquadro. */
    record Conteggio(int quanti, BigDecimal plusvalenza, BigDecimal derivati, int trasferimenti, int daClassificare, int senzaPrezzo) {

        String Sotto(Famiglia f) {
            return switch (f) {
                case DEPOSITI -> trasferimenti == 0 ? "plusvalenza " + Euro(plusvalenza) : Numero(trasferimenti) + " fra i tuoi wallet";
                case DERIVATI -> "redditi " + Euro(derivati);
                case SISTEMARE -> quanti == 0 ? "niente da fare" : daClassificare > 0 ? Numero(daClassificare) + " da classificare" : senzaPrezzo > 0 ? Numero(senzaPrezzo) + " senza prezzo" : Numero(quanti) + " senza costo";
                default -> "plusvalenza " + Euro(plusvalenza);
            };
        }
    }

    static Map<Famiglia, Conteggio> Conta(Collection<String[]> movimenti) {
        return Conta(movimenti, Quadro.VUOTO);
    }

    /** @param commissioni quelle che stanno dentro queste righe: contano nel riquadro del loro movimento, e i riquadri contano le righe */
    static Map<Famiglia, Conteggio> Conta(Collection<String[]> movimenti, Quadro commissioni) {
        Map<Famiglia, List<String[]>> gruppi = new EnumMap<>(Famiglia.class);
        for (Famiglia f : Famiglia.values()) gruppi.put(f, new ArrayList<>());
        for (String[] v : movimenti) {
            gruppi.get(Famiglia.TUTTI).add(v);
            gruppi.get(Famiglia.Di(v)).add(v);
            if (!DaSistemare(v).isEmpty()) gruppi.get(Famiglia.SISTEMARE).add(v);
        }
        Map<Famiglia, Conteggio> m = new EnumMap<>(Famiglia.class);
        gruppi.forEach((f, l) -> m.put(f, Conteggio(l, commissioni.Con(l))));
        return m;
    }

    private static Conteggio Conteggio(List<String[]> l, List<String[]> conCommissioni) {
        int trasferimenti = 0, daClassificare = 0, senzaPrezzo = 0;
        for (String[] v : l) {
            if (Trasferimento(v)) trasferimenti++;
            if (Principale_Errori.NonClassificato(v)) daClassificare++;
            else if (Principale_Errori.SenzaPrezzo(v)) senzaPrezzo++;
        }
        return new Conteggio(l.size(), Plusvalenza(conCommissioni), RedditoDerivati(conCommissioni), trasferimenti, daClassificare, senzaPrezzo);
    }

    /**
     * Quanti movimenti mostra la tabella.
     *
     * @param dentro le commissioni che stanno in quelle righe
     * @param archivio quanti ce ne sono in tutto, zero se si vedono tutti quelli del periodo
     */
    static String Quanti(int righe, int dentro, int archivio) {
        int tutti = righe + dentro;
        return Numero(tutti) + (tutti == 1 ? " movimento" : " movimenti") + (dentro == 0 ? "" : " in " + Numero(righe) + (righe == 1 ? " riga" : " righe"))
                + (archivio == 0 ? "" : (dentro == 0 ? " su " : ", su ") + Numero(archivio) + " in archivio");
    }

    static BigDecimal Plusvalenza(Collection<String[]> l) {
        return Principale_PlusvalenzeAliquote.Totali(l).plusvalenza;
    }

    static BigDecimal RedditoDerivati(Collection<String[]> l) {
        Object[] t = Derivati.TotaleRisultato(l);
        return t[0] == null ? BigDecimal.ZERO : (BigDecimal) t[0];
    }

    private static boolean Trasferimento(String[] v) {
        String c18 = v[18] == null ? "" : v[18];
        return Categoria(v).equals("TI") || c18.startsWith("PTW") || c18.startsWith("DTW");
    }

    /** Quanto esce e quanto entra di una moneta, in positivo. */
    record Somma(String moneta, BigDecimal esce, BigDecimal entra) {
    }

    static List<Somma> PerMoneta(Collection<String[]> movimenti) {
        Map<String, BigDecimal[]> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : movimenti) {
            Aggiungi(m, v[8], v[10], 0);
            Aggiungi(m, v[11], v[13], 1);
        }
        List<Somma> l = new ArrayList<>();
        m.forEach((k, s) -> l.add(new Somma(k, s[0], s[1])));
        return l;
    }

    private static void Aggiungi(Map<String, BigDecimal[]> m, String moneta, String qta, int posto) {
        BigDecimal q = NumeroDi(qta);
        if (moneta == null || moneta.isBlank() || q == null) return;
        BigDecimal[] s = m.computeIfAbsent(moneta, k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
        s[posto] = s[posto].add(q.abs());
    }

    static BigDecimal Valore(Collection<String[]> movimenti) {
        BigDecimal t = BigDecimal.ZERO;
        for (String[] v : movimenti) {
            BigDecimal x = NumeroDi(v[15]);
            if (x != null) t = t.add(x);
        }
        return t;
    }

    // ------------------------------------------------------------------------------------------------ come si scrive

    static BigDecimal NumeroDi(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s.trim()) : null;
    }

    static String Numero(long n) {
        return Principale_SituazioneImport.Numero(n);
    }

    static String Euro(BigDecimal b) {
        return b == null ? "" : SezioniUI.ConSimbolo(b);
    }

    /** «STAKING REWARD» diventa «Staking reward». */
    static String Tipo(String campo5) {
        return GUI_LiFoTransazione.TitoloLeggibile(campo5);
    }

    static String Moneta(String moneta) {
        return GUI_LiFoTransazione.MonetaCorta(moneta);
    }

    /** Quantità e moneta di una gamba, vuoto se la gamba non c'è. Una posizione di liquidità a quantità zero dice la quota, come nella tabella. */
    static String Gamba(String[] v, boolean esce, boolean conSegno) {
        return Gamba(v, esce, conSegno, Moneta(v[esce ? 8 : 11]));
    }

    /** Come {@link #Gamba(String[], boolean, boolean)}, con la moneta scritta come si vuole: di un NFT c'è chi ha posto solo per il nome. */
    static String Gamba(String[] v, boolean esce, boolean conSegno, String nome) {
        String moneta = v[esce ? 8 : 11], qta = v[esce ? 10 : 13];
        if (moneta == null || moneta.isBlank()) return "";
        String quota = PosizioniLiquidita.TestoQuantita(v, esce);
        if (quota != null) return quota + " " + nome;
        BigDecimal q = NumeroDi(qta);
        if (q == null) return (qta + " " + nome).trim();
        return Principale_PrestitiVista.Qta(conSegno ? q : q.abs(), nome);
    }

    /**
     * Che cos'è la moneta di una gamba, come la guarda il calcolo in quel giorno: un E-Money token lo è solo dalla sua data.
     *
     * @return vuoto se la gamba non c'è
     */
    static String TipoMoneta(String[] v, boolean esce) {
        String moneta = v[esce ? 8 : 11], tipo = v[esce ? 9 : 12];
        if (moneta == null || moneta.isBlank() || tipo == null || tipo.isBlank()) return "";
        if (tipo.equalsIgnoreCase("FIAT")) return "Valuta";
        if (tipo.equalsIgnoreCase("NFT")) return "NFT";
        if (Derivati.IsTipologiaDerivato(tipo)) return "Derivato";
        return Funzioni.RitornaTipoCrypto(moneta, v[1], tipo).equalsIgnoreCase("EMoney") ? "E-Money token" : "Cripto";
    }

    /** Il nome di una moneta nella tabella: un NFT lo dice davanti, così si legge anche quando il nome non ci sta tutto. */
    static String NomeInTabella(String nome, boolean nft) {
        return nft && !nome.toUpperCase(java.util.Locale.ROOT).matches(".*\\bNFT\\b.*") ? "NFT " + nome : nome;
    }

    /** Una gamba in due pezzi, per la cella con la moneta sotto la quantità. {@code valore} è {@code null} se il numero non si può accorciare. */
    record Quanto(String numero, String moneta, BigDecimal valore) {
    }

    /** Come {@link #Gamba} con il segno, ma l'euro si chiama EUR come le altre monete: il simbolo accanto al numero non serve. */
    static Quanto InDuePezzi(String[] v, boolean esce) {
        String moneta = v[esce ? 8 : 11], qta = v[esce ? 10 : 13];
        if (moneta == null || moneta.isBlank() || qta == null || qta.isBlank()) return null;
        String quota = PosizioniLiquidita.TestoQuantita(v, esce), nome = Moneta(moneta);
        BigDecimal q = NumeroDi(qta);
        if (quota != null || q == null) return new Quanto(quota != null ? quota : qta, nome, null);
        if (nome.equalsIgnoreCase("EUR")) return new Quanto(SezioniUI.Euro(q), nome, null);
        return new Quanto(Principale_RW_Vista.Quantita(q), nome, q);
    }

    /** Gli euro di una quantità: sotto un euro bastano quattro cifre significative, i centesimi direbbero zero. */
    static String Unitario(BigDecimal euro, BigDecimal qta) {
        if (euro == null || qta == null || qta.signum() == 0 || euro.signum() == 0) return "-";
        BigDecimal p = euro.divide(qta, 20, RoundingMode.HALF_UP).abs();
        if (p.compareTo(BigDecimal.ONE) >= 0) return Euro(p);
        String t = FormatoNumeri.Formatta(p.round(new MathContext(4, RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString(), FormatoNumeri.Tipo.QUANTITA);
        return (t == null ? p.toPlainString() : t) + " €";
    }

    /** La moneta di cui si dice il prezzo: quella che entra, tranne che in una vendita, dove è una valuta. */
    private static boolean PrezzoDiChiEsce(String[] v) {
        return v[11].isBlank() || !v[8].isBlank() && "FIAT".equalsIgnoreCase(v[12]);
    }

    /** Un dato del riquadro del movimento: il segno, se conta, dà il colore. */
    record Dato(String nome, String valore, int segno) {
    }

    static List<Dato> Dati(String[] v) {
        List<Dato> l = new ArrayList<>();
        BigDecimal valore = NumeroDi(v[15]), plus = NumeroDi(v[19]), esce = NumeroDi(v[16]), entra = NumeroDi(v[17]);
        boolean senza = DaSistemare(v).equals(SENZA_PREZZO);
        l.add(new Dato("Valore", senza ? "manca" : valore == null ? "-" : Euro(valore), 0));
        BigDecimal derivati = Derivati.Risultato(v);
        if (derivati != null) l.add(new Dato("Reddito da derivati", Euro(derivati), derivati.signum()));
        else l.add(new Dato(plus != null && plus.signum() < 0 ? "Minusvalenza" : "Plusvalenza", plus == null || plus.signum() == 0 ? "nessuna" : Euro(plus), plus == null ? 0 : plus.signum()));
        boolean uscita = PrezzoDiChiEsce(v);
        String moneta = NomiNFT.Uno(uscita ? v[8] : v[11]);
        if (!moneta.isBlank()) l.add(new Dato("Prezzo di 1 " + moneta, Unitario(valore, NumeroDi(v[uscita ? 10 : 13])), 0));
        if (entra != null) l.add(new Dato("Costo di carico", Euro(entra), 0));
        else if (esce != null) l.add(new Dato("Costo che esce", Euro(esce), 0));
        return l;
    }

    /** I dati di una riga che porta anche delle commissioni: la plusvalenza è quella che si legge in tabella. */
    static List<Dato> Dati(String[] v, List<Parte> commissioni) {
        List<Dato> l = Dati(v);
        if (commissioni.isEmpty()) return l;
        BigDecimal plus = Somma(commissioni, 19), derivati = Somma(commissioni, Derivati.CAMPO_RISULTATO), suoi = Derivati.Risultato(v);
        if (suoi != null || derivati.signum() != 0) {
            BigDecimal t = suoi == null ? derivati : suoi.add(derivati);
            l.set(1, new Dato("Reddito da derivati totale", Euro(t), t.signum()));
        } else if (plus.signum() != 0) {
            BigDecimal t = plus.add(OZero(v[19]));
            l.set(1, new Dato(t.signum() < 0 ? "Minusvalenza totale" : "Plusvalenza totale", t.signum() == 0 ? "nessuna" : Euro(t), t.signum()));
        }
        l.add(2, new Dato(commissioni.size() == 1 ? "Commissione" : "Commissioni", Euro(commissioni.stream().map(Parte::Euro).reduce(BigDecimal.ZERO, BigDecimal::add)), 0));
        return l;
    }

    private static BigDecimal Somma(List<Parte> commissioni, int campo) {
        return commissioni.stream().map(p -> p.Di(campo)).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal OZero(String s) {
        BigDecimal n = NumeroDi(s);
        return n == null ? BigDecimal.ZERO : n;
    }

    // ------------------------------------------------------------------------------------------------ da dove viene la plusvalenza

    private static final String COSTO = "Da dove viene il costo";

    /** Una riga del conto. */
    record Riga(String nome, String valore, int segno, boolean totale) {
    }

    /** @param lotti vero se ha senso mostrare i lotti che il LiFo ha scaricato. Chi li mostra guarda prima {@link Principale_ScambiMultipliVista#Costo} */
    record Conto(String titolo, List<Riga> righe, List<Fatto> fatti, boolean lotti) {
    }

    /** Il conto di una riga che porta anche delle commissioni: prima il movimento, poi loro, poi il totale che si legge in tabella. */
    static Conto Conto(String[] v, List<Parte> commissioni) {
        Conto k = Conto(v);
        BigDecimal plus = Somma(commissioni, 19), derivati = Somma(commissioni, Derivati.CAMPO_RISULTATO);
        if (plus.signum() == 0 && derivati.signum() == 0) return k;
        //uno scambio con più monete che non realizza racconta il costo: la plusvalenza delle commissioni è già scritta accanto a loro
        if (k.righe().isEmpty() && k.titolo().equals(COSTO)) return k;
        BigDecimal sua = OZero(v[19]), suoi = Derivati.Risultato(v), tutto = sua.add(plus);
        List<Riga> righe = new ArrayList<>();
        for (Riga r : k.righe()) righe.add(r.totale() ? new Riga(r.nome() + " del movimento", r.valore(), r.segno(), false) : r);
        if (plus.signum() != 0 && k.righe().stream().noneMatch(r -> r.totale() && r.nome().contains("valenza"))) righe.add(new Riga("Plusvalenza del movimento", "nessuna", 0, false));
        String di = commissioni.size() == 1 ? " della commissione" : " delle commissioni";
        if (derivati.signum() != 0) righe.add(new Riga("Reddito da derivati" + di, Euro(derivati), derivati.signum(), false));
        if (plus.signum() != 0) righe.add(new Riga((plus.signum() < 0 ? "Minusvalenza" : "Plusvalenza") + di, Euro(plus), plus.signum(), false));
        if (derivati.signum() != 0) {
            BigDecimal t = suoi == null ? derivati : suoi.add(derivati);
            righe.add(new Riga("In tutto, derivati", Euro(t), t.signum(), true));
        }
        if (plus.signum() != 0) righe.add(new Riga(derivati.signum() != 0 ? "In tutto, cripto" : "In tutto", Euro(tutto), tutto.signum(), true));
        String titolo = k.titolo().startsWith("Perché non c'è") || k.titolo().startsWith("Come nasce") ? tutto.signum() < 0 ? "Come nasce la minusvalenza" : "Come nasce la plusvalenza" : k.titolo();
        return new Conto(titolo, righe, k.fatti(), k.lotti());
    }

    static Conto Conto(String[] v) {
        List<Riga> righe = new ArrayList<>();
        List<Fatto> fatti = new ArrayList<>();
        String manca = DaSistemare(v);
        boolean esceCripto = !v[8].isBlank() && !"FIAT".equalsIgnoreCase(v[9]), entra = !v[11].isBlank();
        BigDecimal plus = NumeroDi(v[19]), derivati = Derivati.Risultato(v);
        int segno = plus == null ? 0 : plus.signum();

        if (Famiglia.Di(v) == Famiglia.DERIVATI) {
            if (derivati != null) righe.add(new Riga("Reddito da derivati", Euro(derivati), derivati.signum(), true));
            if (segno != 0) righe.add(new Riga("Plusvalenza cripto", Euro(plus), segno, true));
            fatti.add(new Fatto("È un movimento sui derivati", Punto(Principale_GiroMovimento.Spiega(v, Principale.MappaCryptoWallet))));
            return new Conto("Che cosa conta", righe, fatti, false);
        }
        if (manca.equals(CLASSIFICARE)) {
            boolean deposito = !esceCripto;
            if (NonClassificatiEsclusi()) {
                fatti.add(new Fatto("Resta fuori dai calcoli", "È l'effetto dell'opzione sui depositi e prelievi non classificati."));
            } else if (deposito) {
                fatti.add(new Fatto("Vale come un deposito a costo zero", "Quando usciranno, la plusvalenza sarà più alta.\nCambia quando dici da dove arrivano."));
            } else {
                Realizzo(v, righe, plus);
                fatti.add(new Fatto("Vale come una cessione", "Conta tutto il valore del movimento.\nCambia quando dici dove sono andati."));
            }
            return new Conto("Finché non lo classifichi", righe, fatti, !deposito && !righe.isEmpty());
        }
        if (manca.equals(SENZA_PREZZO)) {
            fatti.add(new Fatto("Vale zero euro", "Costo di carico, ricavo e plusvalenza si calcolano con quel valore."));
            return new Conto("Finché manca il prezzo", righe, fatti, esceCripto);
        }
        boolean rilevante = "S".equals(v[33]);
        if (esceCripto && (rilevante || segno != 0)) {
            Realizzo(v, righe, plus);
            if (manca.equals(MANCA_COSTO)) fatti.add(CostoMancante(v));
            String insieme = Principale_ScambiMultipliVista.Frase(v);
            if (!insieme.isEmpty()) fatti.add(new Fatto("È uno scambio con più monete", insieme));
            if (Prestiti.CorrispettivoDiverso(v)) {
                List<String> l = new ArrayList<>();
                for (String r : Prestiti.Spiegazione(v[0])) l.add(Punto(FunzioniDate.DataItaliana(r)));
                fatti.add(new Fatto("Il corrispettivo è quello del prestito", String.join("\n", l)));
            }
            return new Conto(segno < 0 ? "Come nasce la minusvalenza" : segno > 0 ? "Come nasce la plusvalenza" : "Il conto", righe, fatti, true);
        }
        if (segno != 0) {
            righe.add(new Riga("Plusvalenza", Euro(plus), segno, true));
            BigDecimal valore = NumeroDi(v[15]), costo = NumeroDi(v[17]);
            if (valore != null && valore.compareTo(plus) == 0)
                fatti.add(new Fatto("Conta per intero il suo valore", costo != null && costo.compareTo(valore) == 0 ? "Lo stesso importo diventa il costo di carico di " + Moneta(v[11]) + "."
                        : costo != null ? "Entra con un costo di carico di " + Euro(costo) + "." : ""));
            return new Conto(segno < 0 ? "Come nasce la minusvalenza" : "Come nasce la plusvalenza", righe, fatti, false);
        }
        fatti.add(Nessuna(v, esceCripto, entra));
        if (manca.equals(MANCA_COSTO)) fatti.add(CostoMancante(v));
        return new Conto(ScambiMultipli.Righe(v[0]) != null ? COSTO : "Perché non c'è plusvalenza", righe, fatti, esceCripto);
    }

    /** Il conto del motore. Se non torna con i soli numeri della riga (un'opzione, un arrotondamento) restano gli importi, senza farne una sottrazione. */
    private static void Realizzo(String[] v, List<Riga> righe, BigDecimal plus) {
        BigDecimal corrispettivo = NumeroDi(Prestiti.CorrispettivoFiscale(v)), costo = NumeroDi(v[16]);
        if (plus == null) return;
        BigDecimal c = costo == null ? BigDecimal.ZERO : costo;
        BigDecimal commissioni = DeduzioneCommissioni.Dedotte(v);
        boolean torna = corrispettivo != null && corrispettivo.subtract(c).subtract(commissioni).subtract(plus).abs().compareTo(new BigDecimal("0.02")) <= 0;
        if (corrispettivo != null) righe.add(new Riga("Corrispettivo", Euro(corrispettivo), 0, false));
        righe.add(new Riga("Costo dei lotti usati", Euro(torna ? c.negate() : c), 0, false));
        if (commissioni.signum() != 0) righe.add(new Riga("Commissioni dedotte", Euro(torna ? commissioni.negate() : commissioni), 0, false));
        righe.add(new Riga(plus.signum() < 0 ? "Minusvalenza" : "Plusvalenza", Euro(plus), plus.signum(), true));
    }

    private static Fatto CostoMancante(String[] v) {
        String qta = JTableConTooltipIcone.RecuperaQtaMancante(v[0]), moneta = v[8].isBlank() ? v[11] : v[8];
        BigDecimal q = NumeroDi(qta);
        String quanto = q == null || q.signum() == 0 ? "Per una parte di " + Moneta(moneta) : "Per " + Principale_PrestitiVista.Qta(q.abs(), Moneta(moneta));
        return new Fatto("Manca una parte del costo", quanto + " il LiFo non trova da dove arriva.\n"
                + (NonClassificatiEsclusi() && JTableConTooltipIcone.EsistonoMovimentiNonClassificatiAMonte(v, moneta)
                        ? "Può dipendere dai movimenti non classificati, che un'opzione tiene fuori dai calcoli." : "Quella parte conta a costo zero."));
    }

    private static Fatto Nessuna(String[] v, boolean esceCripto, boolean entra) {
        String classe = Principale_DepositiPrelievi_Vista.Classificazione(v[18]);
        BigDecimal costoEntra = NumeroDi(v[17]), costoEsce = NumeroDi(v[16]);
        if (Trasferimento(v)) return new Fatto("È un trasferimento", classe.isEmpty() ? "Il costo di carico segue la moneta." : Punto(classe) + "\nIl costo di carico segue la moneta.");
        if (esceCripto && entra) {
            String insieme = Principale_ScambiMultipliVista.Frase(v);
            if (ScambiMultipli.Righe(v[0]) != null) return new Fatto("È uno scambio che non realizza", insieme);
            boolean passa = costoEsce != null && costoEntra != null && costoEsce.compareTo(costoEntra) == 0;
            return new Fatto("È uno scambio che non realizza", (insieme.isEmpty() ? "" : insieme + "\n") + (passa ? "Il costo di carico, " + Euro(costoEsce) + ", passa da " + Moneta(v[8]) + " a " + Moneta(v[11]) + "."
                    : "Il costo di carico passa dalla moneta che esce a quella che entra."));
        }
        if (esceCripto) return new Fatto("Esce senza plusvalenza", classe.isEmpty() ? "" : Punto(classe));
        boolean valuta = "FIAT".equalsIgnoreCase(v[12]);
        if (!v[8].isBlank() && !valuta) return new Fatto("È un acquisto", costoEntra == null ? "Il costo di carico è quello che hai speso." : "Il costo di carico è quello che hai speso, " + Euro(costoEntra) + ".");
        if (valuta || !entra) return new Fatto("È un movimento in valuta", "Non dà plusvalenza.");
        return new Fatto("Entra senza plusvalenza", (classe.isEmpty() ? "" : Punto(classe) + "\n") + (costoEntra == null ? "" : "Il costo di carico è " + Euro(costoEntra) + "."));
    }

    static boolean NonClassificatiEsclusi() {
        return "NO".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PL_CosiderareMovimentiNC", "SI"));
    }

    static String Punto(String s) {
        String t = s == null ? "" : s.trim();
        return t.isEmpty() || t.endsWith(".") ? t : t + ".";
    }

    // ------------------------------------------------------------------------------------------------ i lotti

    /** Un lotto uscito dalla pila. {@code data} vuota se il LiFo non ne trova l'origine. */
    record Lotto(String id, String data, String quantita, String costo) {
    }

    /** Nell'ordine in cui il LiFo li scarica, dal più recente. */
    static List<Lotto> Lotti(String[] v) {
        Calcoli_PlusvalenzeNew.LifoXID lifo = Calcoli_PlusvalenzeNew.getIDLiFo(v[0]);
        List<Lotto> l = new ArrayList<>();
        if (lifo == null) return l;
        for (String[] x : lifo.Get_CryptoStackUscito()) {
            String[] origine = Principale.MappaCryptoWallet.get(x[3]);
            BigDecimal q = NumeroDi(x[1]), c = NumeroDi(x[2]);
            l.add(new Lotto(origine == null ? "" : x[3], origine == null ? "" : origine[1], q == null ? x[1] : Principale_RW_Vista.Quantita(q.abs()), Euro(c == null ? BigDecimal.ZERO : c.abs())));
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ stessa operazione e provenienza

    /** Gli altri movimenti della stessa operazione, nell'ordine della tabella. */
    static List<String[]> StessaOperazione(String[] v, Map<String, String> operazioni) {
        List<String[]> l = new ArrayList<>();
        String chiave = operazioni.getOrDefault(v[0], "");
        if (chiave.isBlank()) return l;
        for (String id : OperazioniCalcolate.Membri(operazioni, chiave)) {
            String[] x = id.equals(v[0]) ? null : Principale.MappaCryptoWallet.get(id);
            if (x != null) l.add(x);
        }
        return l;
    }

    /** {@code Commissioni, 0,00131 ETH} oppure {@code Scambio crypto, 40 LINK con 0,1874 ETH}. */
    static String Titolo(String[] v) {
        String esce = Gamba(v, true, false), entra = Gamba(v, false, false);
        return Tipo(v[5]) + (esce.isEmpty() && entra.isEmpty() ? "" : ", " + (esce.isEmpty() ? entra : entra.isEmpty() ? esce : esce + " con " + entra));
    }

    /** @param documento il registro di un documento dal suo id, {@code null} se non c'è */
    static List<Fatto> Provenienza(String[] v, Function<Integer, DocumentiFonte.Documento> documento) {
        List<Fatto> l = new ArrayList<>();
        int id = DocumentiFonte.IdDaCampo41(v[41]);
        DocumentiFonte.Documento d = id > 0 ? documento.apply(id) : null;
        String causale = v[7] == null || v[7].isBlank() ? "" : "Causale originale: " + v[7].trim();
        if (d != null) l.add(new Fatto(Principale_GestioneDocumentale.Nome(d), causale));
        else if ("AU".equalsIgnoreCase(v[22])) l.add(new Fatto("Lo ha creato il programma", "Nasce dalla classificazione di un altro movimento."));
        else if ("M".equalsIgnoreCase(v[22]) && causale.isEmpty()) l.add(new Fatto("È stato scritto o cambiato a mano", ""));
        else l.add(new Fatto("Non ha un documento di origine", causale));
        int altri = DocumentiFonte.Supporti(v[41]).size();
        if (altri > 0) l.add(new Fatto(altri == 1 ? "Un altro documento lo spiega" : "Altri " + altri + " documenti lo spiegano", "L'elenco è in Tutti i dati."));
        if (v[18] != null && !v[18].isBlank()) l.add(new Fatto("Classificazione", Punto(Principale_DepositiPrelievi_Vista.Classificazione(v[18]))));
        Fatto prezzo = Prezzo(v);
        if (prezzo != null) l.add(prezzo);
        if (v[21] != null && !v[21].isBlank()) l.add(new Fatto("Note", SenzaHtml(v[21])));
        return l;
    }

    private static Fatto Prezzo(String[] v) {
        if (DaSistemare(v).equals(SENZA_PREZZO)) return new Fatto("Prezzo non trovato", "Nessuna fonte lo conosce a quella data.");
        if (v[40] == null || v[40].isBlank()) return null;
        Prezzi.InfoPrezzo p = new Prezzi.InfoPrezzo(v[40]);
        //in euro il valore è quello del movimento, non c'è un prezzo da raccontare
        if (p.Fonte == null || p.Fonte.isBlank() || p.prezzoUnitario == null || "EUR".equalsIgnoreCase(p.Moneta)) return null;
        String quando = p.timestamp > 0 ? FunzioniDate.DataItaliana(FunzioniDate.ConvertiDatadaLongAlSecondo(p.timestamp)) : "";
        return new Fatto("Prezzo da " + p.Fonte, "1 " + p.Moneta + " a " + Unitario(p.prezzoUnitario, BigDecimal.ONE) + (quando.isEmpty() ? "." : ", quotazione del " + quando + "."));
    }

    /** Le note hanno {@code <br>} al posto degli a capo. Il testo viene dai dati: si mostra, non si interpreta. */
    static String SenzaHtml(String s) {
        return s.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("<[^>]{1,40}>", "").trim();
    }
}
