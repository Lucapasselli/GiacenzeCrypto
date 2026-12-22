package com.giacenzecrypto.giacenze_crypto;

/**
 * Che cosa vuol dire, in parole semplici, un rigo della dichiarazione o un codice tributo del modello F24 che le schede
 * <i>Versamenti</i> e <i>Riporti</i> e le loro finestre citano per nome (20/12/2026). Una sola fonte dei testi per tooltip e
 * caselle informative, così una scheda non spiega un rigo in un modo e un'altra in un altro. I testi seguono la guida
 * {@code docs/documentazione/guida-righi-crediti-f24.md}: una regola che cambia là va cambiata anche qui.
 *
 * <p>Ogni testo è fatto di frasi che finiscono con il punto, una per riga ({@code \n}), perché nelle finestre ogni frase va a
 * capo. Dicono che cosa contiene il rigo e da dove viene, mai che cosa conviene fare. Senza Swing.</p>
 */
public final class SpiegazioniRighi {

    private SpiegazioniRighi() {
    }

    /** I righi, le colonne e i campi che le schede citano. */
    public enum Voce {
        RT57, RT43, RT88, RT89, RT45, RT90, RT112, RT112_COL2,
        RT52, RT71, RT72, RT73, RT15, RT74, RT111_COL1, RT111_COL2,
        RW8_COL1, RW8_COL2, RW8_COL3, RW8_COL4, RW8_COL5, RW8_COL6,
        RX21_COL4, RX27_COL4,
        RISULTATO_CRIPTO, RISULTATO_FINANZIARIO, GRUPPO_CRIPTO, GRUPPO_FINANZIARIO,
        CODICE_TRIBUTO, ANNO_RIFERIMENTO, RATEAZIONE, MAGGIORAZIONE
    }

    /** @return il nome del rigo come si legge nel modulo dell'anno d'imposta, per esempio {@code RT39} per l'RT90 del 2023 */
    public static String Nome(Voce v, int anno) {
        Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
        return switch (v) {
            case RT57 -> n.rt57();
            case RT43 -> n.rt43();
            case RT88 -> n.rt88();
            case RT89 -> n.rt89();
            case RT45 -> n.rt45();
            case RT90 -> n.rt90();
            case RT112 -> anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO ? "Credito d'imposta" : "RT112 colonna 3";
            case RT112_COL2 -> "RT112 colonna 2";
            case RT111_COL1 -> "RT111 colonna 1";
            case RT111_COL2 -> "RT111 colonna 2";
            case RW8_COL1 -> "RW8 colonna 1";
            case RW8_COL2 -> "RW8 colonna 2";
            case RW8_COL3 -> "RW8 colonna 3";
            case RW8_COL4 -> "RW8 colonna 4";
            case RW8_COL5 -> "RW8 colonna 5";
            case RW8_COL6 -> "RW8 colonna 6";
            case RX21_COL4 -> "RX21 colonna 4";
            case RX27_COL4 -> "RX27 colonna 4";
            case GRUPPO_CRIPTO -> Principale_Riporti.Gruppo.CRIPTO.rigo(anno);
            case GRUPPO_FINANZIARIO -> Principale_Riporti.Gruppo.FINANZIARIO.rigo(anno);
            case RISULTATO_CRIPTO -> "Risultato delle cripto-attività";
            case RISULTATO_FINANZIARIO -> "Risultato dei redditi finanziari";
            case CODICE_TRIBUTO -> "Codice tributo";
            case ANNO_RIFERIMENTO -> "Anno di riferimento";
            case RATEAZIONE -> "Rateazione";
            case MAGGIORAZIONE -> "Maggiorazione dello 0,40%";
            default -> v.name();
        };
    }

    /**
     * @param anno l'anno d'imposta della scheda: i nomi dei righi del 2023 sono diversi da quelli del 2024 e del 2025
     * @return la spiegazione, una frase per riga
     */
    public static String Testo(Voce v, int anno) {
        Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
        boolean del2023 = anno <= Principale_Riporti.PRIMO_ANNO_CRIPTO;
        String rt90 = n.rt90(), rt89 = n.rt89(), rt88 = n.rt88(), rt45 = n.rt45(), rt43 = n.rt43(), rt57 = n.rt57();
        return switch (v) {
            case RT57 -> rt57 + " del quadro RT è la plusvalenza delle cripto-attività dell'anno: corrispettivi meno costi, se il risultato è positivo."
                    + (anno <= 2024 ? "\nPer il 2023 e il 2024 conta solo la parte oltre i 2.000 euro." : "")
                    + "\nSe il risultato è negativo è una minusvalenza, che si può riportare negli anni dopo.";
            case RT43 -> rt43 + " sono le minusvalenze delle cripto-attività degli anni prima che si usano quest'anno."
                    + "\nNon superano la plusvalenza dell'anno, e quello che resta si porta avanti fino al quarto anno dopo quello di origine."
                    + (del2023 ? "" : "\nNel modello 730 il rigo è T43.");
            case RT88 -> rt88 + " è la plusvalenza su cui si paga l'imposta: " + rt57 + " meno " + rt43 + ".";
            case RT89 -> rt89 + " è l'imposta sostitutiva del 26% calcolata su " + rt88 + ".";
            case RT45 -> rt45 + " è il credito d'imposta sulle plusvalenze che avanza dalla dichiarazione dell'anno prima e che si usa quest'anno."
                    + "\nViene da RX21 colonna 5 della dichiarazione precedente, cioè dalla parte del credito riportata e non chiesta a rimborso."
                    + "\nNon può superare " + rt89 + ", l'imposta dell'anno, e quello che non si usa resta come credito."
                    + "\nQui si scrive il credito per intero" + (del2023 ? "" : ", cioè l'importo di RT112 colonna 1") + ": il programma mette in " + rt45 + " solo la parte che serve."
                    + (del2023 ? "" : "\nNel modello 730 il rigo è T45.");
            case RT90 -> rt90 + " è l'imposta sostitutiva sulle plusvalenze delle cripto-attività che resta da versare per l'anno."
                    + "\nÈ " + rt89 + ", il 26% della plusvalenza, meno " + rt45 + ", il credito dell'anno prima."
                    + "\nSi versa con il codice tributo 1715, entro il 30 giugno dell'anno dopo."
                    + "\nNel modello 730 non c'è questo rigo: l'imposta è nel prospetto di liquidazione 730-3.";
            case RT112 -> (del2023 ? "Il credito d'imposta" : "RT112 colonna 3") + " è il credito d'imposta sulle plusvalenze che resta dopo " + rt45 + "."
                    + "\nPassa nel quadro RX, rigo RX21 colonna 2, dove si sceglie se chiederlo a rimborso o riportarlo all'anno dopo.";
            case RT112_COL2 -> "RT112 colonna 2 è la parte del credito sulle plusvalenze dell'anno prima già usata con il modello F24 per pagare altre imposte, prima della dichiarazione."
                    + "\nSi toglie dal credito della colonna 1, così non si conta due volte."
                    + "\nLa colonna c'è solo nel modulo dell'anno d'imposta 2024, nel modello 730 è T112 colonna 2."
                    + "\nZero se non l'hai usato.";
            case RT52 -> "RT52 colonna 2 è il risultato positivo dei redditi diversi di natura finanziaria dell'anno, per esempio i derivati.";
            case RT71 -> "RT71 colonna 3 sono le minusvalenze usate contro i redditi finanziari dell'anno, e comprende il rigo RT13 con quelle degli anni prima."
                    + "\nNon superano RT52.";
            case RT72 -> "RT72 è la base dell'imposta dei redditi finanziari: RT52 meno RT71 colonna 3.";
            case RT73 -> "RT73 è l'imposta sostitutiva del 26% calcolata su RT72.";
            case RT15 -> "RT15 è il credito d'imposta dei redditi finanziari dell'anno prima che si usa quest'anno: RT111 colonna 1 meno la colonna 2, fino all'importo di RT73.";
            case RT74 -> "RT74 è l'imposta sostitutiva sui redditi finanziari che resta da versare: RT73 meno RT15."
                    + "\nSi versa con il codice tributo 1100, entro il 30 giugno dell'anno dopo.";
            case RT111_COL1 -> "RT111 colonna 1 è il credito d'imposta dei redditi finanziari, per esempio dei derivati, che avanza dalla dichiarazione dell'anno prima."
                    + "\nViene da RX20 colonna 5 della dichiarazione precedente, cioè dalla parte riportata e non chiesta a rimborso."
                    + "\nAttraverso RT15 riduce l'imposta di quest'anno.";
            case RT111_COL2 -> "RT111 colonna 2 è la parte di quel credito già usata con il modello F24 per pagare altre imposte, prima della dichiarazione."
                    + "\nSi toglie dal credito, così non si conta due volte."
                    + "\nVuoto o zero se non l'hai usato.";
            case RW8_COL1 -> "RW8 colonna 1 è l'imposta sul valore delle cripto-attività dell'anno, il bollo dello 0,2%, sommata su tutti i righi del quadro W/RW."
                    + "\nIl programma la prende dal totale IC del W/RW archiviato."
                    + "\nSu questo importo si calcolano anche gli acconti dell'anno dopo.";
            case RW8_COL2 -> "RW8 colonna 2 è il credito del bollo che avanza dalla dichiarazione dell'anno prima."
                    + "\nNasce quando gli acconti versati superano l'imposta dell'anno: è RW8 colonna 6 della dichiarazione precedente, nel modello 730 il rigo 301 colonna 7 del 730-3."
                    + "\nSi toglie dall'imposta di quest'anno."
                    + "\nLa proposta della scheda toglie la parte chiesta a rimborso in RX27 colonna 4.";
            case RW8_COL3 -> "RW8 colonna 3 è la parte del credito della colonna 2 già usata con il modello F24 per pagare altre imposte."
                    + "\nSi aggiunge di nuovo all'imposta, perché la colonna 2 toglie il credito per intero."
                    + "\nVuoto o zero se non l'hai usato.";
            case RW8_COL4 -> "RW8 colonna 4 sono gli acconti del bollo versati per l'anno, con i codici tributo 1728 e 1729.";
            case RW8_COL5 -> "RW8 colonna 5 è il bollo che resta da versare a saldo: colonna 1 meno colonna 2 più colonna 3 meno colonna 4, se positivo."
                    + "\nSi versa con il codice tributo 1727, e non si versa se non supera 12 euro.";
            case RW8_COL6 -> "RW8 colonna 6 è il credito del bollo, quando la stessa operazione dà un risultato negativo."
                    + "\nPassa nel quadro RX, rigo RX27 colonna 2, e l'anno dopo può diventare RW8 colonna 2.";
            case RX21_COL4 -> "Nel quadro RX della dichiarazione si sceglie che cosa fare di un credito: chiederlo a rimborso (colonna 4) o riportarlo all'anno dopo (colonna 5)."
                    + "\nRX21 è il rigo delle plusvalenze sulle cripto-attività."
                    + "\nSolo la parte riportata passa alla dichiarazione dopo, come " + Principale_Riporti.Nomi(anno + 1).rt45() + "."
                    + "\nSe non hai chiesto niente a rimborso, l'importo è zero.";
            case RX27_COL4 -> "Nel quadro RX della dichiarazione si sceglie che cosa fare di un credito: chiederlo a rimborso (colonna 4) o riportarlo all'anno dopo (colonna 5)."
                    + "\nRX27 è il rigo dell'imposta sul valore delle cripto-attività, il bollo."
                    + "\nSolo la parte riportata passa alla dichiarazione dopo, come RW8 colonna 2."
                    + "\nSe non hai chiesto niente a rimborso, l'importo è zero.";
            case MAGGIORAZIONE -> "Il saldo e il primo acconto si possono versare anche nei 30 giorni dopo la scadenza, aggiungendo lo 0,40%."
                    + "\nLa maggiorazione si versa nello stesso rigo e con lo stesso codice del tributo, quindi è compresa nell'importo scritto sopra."
                    + "\nNon è imposta: il programma la toglie dal versato, così non sembra un versamento in più e non finisce negli acconti di RW8 colonna 4."
                    + "\nLa scheda la propone dalla data e dall'importo, e la puoi correggere."
                    + "\nLa sanzione e gli interessi del ravvedimento non vanno qui, perché nel modello F24 hanno righi propri con i codici 8945 e 1945."
                    + "\nVuoto o zero se non c'è.";
            case GRUPPO_CRIPTO -> Principale_Riporti.Gruppo.CRIPTO.rigo(anno) + " è il rigo in cui si usano le minusvalenze delle cripto-attività degli anni prima."
                    + "\nSi usano solo contro le plusvalenze delle cripto-attività, e valgono quelle nate dal 2023."
                    + "\nLe minusvalenze delle cripto-attività fino al 2022 stanno nel gruppo dei redditi finanziari.";
            case GRUPPO_FINANZIARIO -> del2023
                    ? Principale_Riporti.Gruppo.FINANZIARIO.rigo(anno) + " è il rigo in cui si usano le minusvalenze dei redditi finanziari degli anni prima, per esempio dei derivati e delle cripto-attività fino al 2022."
                    + "\nSi usano solo contro i redditi finanziari, non contro le plusvalenze delle cripto-attività dal 2023."
                    : "RT13 è il rigo in cui si indicano le minusvalenze dei redditi finanziari degli anni prima, per esempio dei derivati e delle cripto-attività fino al 2022."
                    + "\nNel rigo RT71 colonna 3 si sommano alle altre minusvalenze della sezione e si tolgono dal risultato RT52."
                    + "\nSi usano solo contro i redditi finanziari, non contro le plusvalenze delle cripto-attività dal 2023.";
            case RISULTATO_CRIPTO -> "Le plusvalenze meno le minusvalenze delle cripto-attività dell'anno, prima dei riporti degli anni prima."
                    + "\nPositivo se l'anno chiude in guadagno, negativo se chiude in perdita."
                    + "\nIl programma lo prende dal T/RT archiviato, e qui si può cambiare per provare.";
            case RISULTATO_FINANZIARIO -> "Il risultato dei redditi diversi di natura finanziaria dell'anno, per esempio i derivati."
                    + "\nFino al 2022 comprende anche le cripto-attività, che dal 2023 hanno un gruppo a parte."
                    + "\nPositivo se l'anno chiude in guadagno, negativo se chiude in perdita.";
            case CODICE_TRIBUTO -> "Il codice che nel modello F24 dice a quale imposta va la somma."
                    + "\nSi scrive nella sezione Erario, un codice per rigo.";
            case ANNO_RIFERIMENTO -> "L'anno d'imposta a cui si riferisce il versamento, nel formato AAAA."
                    + "\nPer i saldi è l'anno d'imposta della dichiarazione, per gli acconti l'anno dopo."
                    + "\nPer esempio nel 2026 si versano il saldo del 2025, con anno 2025, e il primo acconto del 2026, con anno 2026.";
            case RATEAZIONE -> "Il campo rateazione, regione, provincia o mese di riferimento del modello F24."
                    + "\n0101 vuol dire versamento in un'unica soluzione, senza rate mensili."
                    + "\nPer alcuni codici il campo non si compila."
                    + "\nIl programma non gestisce le rate.";
        };
    }

    /** @return la spiegazione di un codice tributo che le schede usano, {@code null} se il codice non è fra quelli spiegati */
    public static String Codice(String codice) {
        if (codice == null) return null;
        return switch (codice.trim()) {
            case "1715" -> "1715 è il saldo dell'imposta sostitutiva del 26% sulle plusvalenze delle cripto-attività."
                    + "\nL'importo è quello del rigo RT90 (RT39 per il 2023)."
                    + "\nSi versa entro il 30 giugno dell'anno dopo, oppure entro il trentesimo giorno dopo con lo 0,40% in più."
                    + "\nNon ci sono acconti, e il campo rateazione non si compila.";
            case "1100" -> "1100 è il saldo dell'imposta sostitutiva del 26% sui redditi diversi di natura finanziaria, per esempio i derivati."
                    + "\nL'importo è quello del rigo RT74."
                    + "\nSi versa entro il 30 giugno dell'anno dopo, oppure entro il trentesimo giorno dopo con lo 0,40% in più.";
            case "1727" -> "1727 è il saldo dell'imposta sul valore delle cripto-attività, il bollo dello 0,2%."
                    + "\nL'importo è RW8 colonna 5: l'imposta dell'anno meno il credito dell'anno prima e gli acconti già versati."
                    + "\nNon si versa se non supera 12 euro."
                    + "\nSi versa entro il 30 giugno dell'anno dopo, oppure entro il trentesimo giorno dopo con lo 0,40% in più.";
            case "1728" -> "1728 è il primo acconto del bollo, il 40% dell'imposta dell'anno prima (RW8 colonna 1)."
                    + "\nC'è solo se quell'imposta è almeno 257,52 euro."
                    + "\nSi versa entro il 30 giugno insieme al saldo dell'anno prima, con anno di riferimento l'anno in corso.";
            case "1729" -> "1729 è il secondo acconto del bollo, il 60% dell'imposta dell'anno prima (RW8 colonna 1)."
                    + "\nSe quell'imposta è fra 52 e 257,51 euro l'acconto è uno solo, per intero, e la scheda usa lo stesso codice."
                    + "\nLe fonti ufficiali non dicono in modo esplicito quale codice usa l'acconto unico: il 1729 è una lettura."
                    + "\nSotto 52 euro l'acconto non è dovuto."
                    + "\nSi versa entro il 30 novembre, senza la proroga di trenta giorni.";
            case "8945" -> "8945 è la sanzione del ravvedimento, per un versamento fatto dopo la scadenza."
                    + "\nÈ il codice delle altre imposte sui redditi e delle altre imposte sostitutive: nessuna fonte ufficiale lo abbina in modo espresso al bollo sulle cripto-attività né al 1100.";
            case "1945" -> "1945 sono gli interessi del ravvedimento, calcolati giorno per giorno sul ritardo."
                    + "\nÈ il codice delle altre imposte sui redditi e delle altre imposte sostitutive: nessuna fonte ufficiale lo abbina in modo espresso al bollo sulle cripto-attività né al 1100.";
            default -> null;
        };
    }

    /** @return la prima frase del testo, per una riga sola */
    public static String PrimaFrase(String testo) {
        if (testo == null) return "";
        int a = testo.indexOf('\n');
        return a < 0 ? testo : testo.substring(0, a);
    }

    /**
     * La catena dei righi delle plusvalenze per una riga di riepilogo: un rigo per riga, nome e che cosa è.
     *
     * @return testo con una riga per rigo, nell'ordine del modulo
     */
    public static String CatenaCripto(int anno) {
        StringBuilder sb = new StringBuilder();
        for (Voce v : new Voce[]{Voce.RT57, Voce.RT43, Voce.RT88, Voce.RT89, Voce.RT45, Voce.RT90, Voce.RT112}) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(PrimaFrase(Testo(v, anno)));
        }
        return sb.toString();
    }

    /** @return la catena dei righi dei redditi finanziari, un rigo per riga */
    public static String CatenaFinanziaria(int anno) {
        StringBuilder sb = new StringBuilder();
        for (Voce v : new Voce[]{Voce.RT52, Voce.RT71, Voce.RT72, Voce.RT73, Voce.RT15, Voce.RT74}) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(PrimaFrase(Testo(v, anno)));
        }
        return sb.toString();
    }

    /** @return il testo per un tooltip: HTML con i caratteri speciali protetti e un {@code <br>} al posto di ogni a capo */
    public static String Html(String testo) {
        if (testo == null || testo.isEmpty()) return null;
        return "<html>" + Sicuro(testo).replace("\n", "<br>") + "</html>";
    }

    /** @return il testo con {@code &}, {@code <} e {@code >} protetti, gli a capo diventano {@code <br>} */
    public static String HtmlSenzaTag(String testo) {
        return testo == null ? "" : Sicuro(testo).replace("\n", "<br>");
    }

    private static String Sicuro(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
