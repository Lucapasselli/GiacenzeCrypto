package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Importazioni_Gestione.*;

import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Dati;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Numero;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Uscita;
import java.awt.Cursor;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Importa i file scelti in {@link GUI_CaricaFile}: smista ogni file al suo importatore, con l'avanzamento, i messaggi e il resoconto.
 *
 * <p>I file che aggiungono movimenti vanno tutti insieme, con un avanzamento e un resoconto solo. Dopo, uno alla volta, quelli che completano i movimenti già importati
 * (Dual Investment, Auto-Invest, depositi Bybit, spese delle carte): hanno bisogno che ci siano già, e ognuno ha la sua conferma o il suo resoconto.</p>
 *
 * <p>Fino al 26/12/2026 questi rami stavano nel gestore del pulsante di {@link Importazioni_Gestione}.</p>
 */
final class EsecuzioneImport {

    /**
     * Un file da importare.
     *
     * @param wallet     il nome per il campo {@code [3]}, solo per i formati che non lo dicono
     * @param blockchain il wallet sta su una blockchain: gli importatori interni non ne cercano il prezzo
     * @param fuso       il fuso degli orari, vuoto se il formato lo sa da solo
     */
    record Da(File file, VoceImport voce, String wallet, boolean blockchain, String fuso) {
    }

    private final Window finestra;
    private Uscita uscita = Uscita.CHIUDI;
    private Dati ultimi;
    private boolean fatto = false;

    private EsecuzioneImport(Window finestra) {
        this.finestra = finestra;
    }

    /**
     * Com'è andata.
     *
     * @param fatto  almeno un file è stato importato: la finestra si può chiudere. {@code false} se l'utente ha rinunciato a tutto
     * @param uscita dove l'utente ha scelto di andare dal resoconto
     */
    record Esito(boolean fatto, Uscita uscita, Dati dati) {
    }

    /** Da chiamare sull'EDT. Ritorna quando l'ultimo resoconto è stato chiuso. */
    static Esito Esegui(Window finestra, List<Da> file, boolean sovrascrivi) {
        EsecuzioneImport e = new EsecuzioneImport(finestra);
        List<Da> principali = file.stream().filter(f -> !Principale_CaricaFile.Accessorio(f.voce())).sorted((a, b) -> Principale_CaricaFile.DiVoce(a.voce()).ordine() - Principale_CaricaFile.DiVoce(b.voce()).ordine()).toList();
        if (!principali.isEmpty()) e.Movimenti(principali, sovrascrivi);
        //un'importazione fermata non prosegue con i file che vengono dopo
        if (e.ultimi == null || !e.ultimi.interrotto && !e.ultimi.errore) {
            Map<String, List<File>> accessori = new LinkedHashMap<>();
            for (Da f : file) if (Principale_CaricaFile.Accessorio(f.voce())) accessori.computeIfAbsent(f.voce().idNativo, k -> new ArrayList<>()).add(f.file());
            accessori.forEach((id, l) -> {
                if (e.Accessori(id, l.toArray(new File[0]))) e.fatto = true;
            });
        }
        return new Esito(e.fatto, e.uscita, e.ultimi);
    }

    private void Resoconto(Dati d) {
        Uscita u = GUI_ResocontoImport.Mostra(finestra, d);
        if (u != Uscita.CHIUDI) uscita = u;
        ultimi = d;
    }

    // ------------------------------------------------------------------------------------------------ i file che aggiungono movimenti

    private void Movimenti(List<Da> file, boolean sovrascrivi) {
        Dati dati = new Dati(Principale_ResocontoImport.Fotografa(), sovrascrivi);
        List<String> tipi = file.stream().map(f -> Principale_CaricaFile.NomeCompleto(f.voce())).distinct().toList();
        dati.origine = tipi.size() == 1 ? tipi.get(0) : "";
        Download avanzamento = new Download();
        //l'importazione si ferma solo con Interrompi, che aspetta la fine del file in corso
        avanzamento.setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        avanzamento.setLocationRelativeTo(finestra);
        finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Throwable errore = avanzamento.EseguiBloccante(() -> {
                for (int i = 0; i < file.size() && !dati.interrotto && !avanzamento.FineThread; i++) {
                    Da f = file.get(i);
                    if (file.size() > 1) avanzamento.setTitle("File " + (i + 1) + " di " + file.size() + " - " + f.file().getName());
                    Importazioni.AzzeraContatori();
                    boolean ok = false;
                    try {
                        ok = DocumentiFonte.EseguiImportDaFile(f.file(), DocumentiFonte.TIPO_CSV, Principale_CaricaFile.Origine(f.voce()), avanzamento, () -> Importa(f, sovrascrivi, avanzamento));
                    } finally {
                        dati.interrotto = DocumentiFonte.UltimoImportInterrotto;
                        dati.Aggiungi(f.file().getName());
                    }
                    if (ok && Importazioni.TransazioniAggiunte > 0) Principale.TabellaCryptodaAggiornare = true;
                }
            }, "l'importazione", finestra);
            dati.errore = errore != null;
        } finally {
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
        if (dati.scritti > 0) Principale.TabellaCryptodaAggiornare = true;
        fatto = true;
        Resoconto(dati.Chiudi());
    }

    private boolean Importa(Da f, boolean sovrascrivi, Download avanzamento) {
        String percorso = f.file().getAbsolutePath();
        if (f.voce().isJson()) return ImportazioneGenerica.importa(percorso, f.voce().fileJson.getAbsolutePath(), sovrascrivi, avanzamento, f.wallet(), f.fuso());
        return switch (f.voce().idNativo) {
            case NAT_CDC_APP -> Importazioni.Ex_CDCAPP_Importa(percorso, sovrascrivi, avanzamento);
            case NAT_CDC_EXCHANGE -> Importazioni.Ex_CryptoComExchange_Importa(percorso, sovrascrivi, finestra, false, avanzamento);
            case NAT_COINTRACKING -> Importazioni.Ex_CoinTracking_Importa(percorso, sovrascrivi, f.wallet(), finestra, f.blockchain(), avanzamento);
            case NAT_TATAX_OLD -> Importazioni.Ex_Tatax_Importa(percorso, sovrascrivi, f.wallet(), finestra, f.blockchain(), avanzamento);
            case NAT_BINANCE_OLD -> Importazioni.Ex_Binance_Importa(percorso, sovrascrivi, finestra, avanzamento);
            case NAT_BINANCE_REPORT -> Importazioni.Ex_BinanceTaxReport_Importa(percorso, sovrascrivi, finestra, avanzamento);
            case NAT_OKX_OLD -> Importazioni.Ex_OKX_Importa(percorso, sovrascrivi, finestra, avanzamento);
            default -> throw new IllegalArgumentException(f.voce().idNativo);
        };
    }

    // ------------------------------------------------------------------------------------------------ i file che completano movimenti già importati

    /** @return {@code false} se l'utente ha rinunciato o il file non andava bene */
    private boolean Accessori(String id, File[] files) {
        return switch (id) {
            case NAT_BINANCE_DUAL_INVESTMENT -> {
                boolean uno = false;
                for (File f : files) uno |= DualInvestment(f);
                yield uno;
            }
            case NAT_BINANCE_AUTO_INVEST -> AvvisoAutoInvest() && ControllaSelezioneAutoInvest(files) == SceltaAutoInvest.ABBINA && AbbinaAutoInvest(files);
            case NAT_BYBIT_DEPOSITI_PRELIEVI -> DepositiBybit(files, Bybit_DepositiPrelievi.EXCHANGE);
            case NAT_BYBIT_EU_DEPOSITI_PRELIEVI -> DepositiBybit(files, Bybit_DepositiPrelievi.EXCHANGE_EU);
            case NAT_CDC_FIAT_WALLET -> ContoCryptoComDaFile(files, ContoCryptoCom.Quale.FIAT);
            case NAT_CDC_CARTA -> ContoCryptoComDaFile(files, ContoCryptoCom.Quale.CARTA);
            case NAT_MINIPAY_CARTA -> {
                boolean uno = false;
                for (File f : files) uno |= ImportaSpeseCartaMiniPay(new File[] {f});
                yield uno;
            }
            case NAT_ETHERFI_CARTA -> {
                boolean uno = false;
                for (File f : files) uno |= ImportaSpeseCartaEtherFi(new File[] {f});
                yield uno;
            }
            case NAT_OKX_CARTA -> ImportaSpeseCartaOKX(files);
            default -> throw new IllegalArgumentException(id);
        };
    }

    /** Il Fiat Wallet e la carta Crypto.com non sono movimenti: vanno nelle loro pagine, senza documento di origine e senza ricalcolo. */
    private boolean ContoCryptoComDaFile(File[] files, ContoCryptoCom.Quale quale) {
        File[] buoni = CaricaCsvCryptoCom.Controlla(finestra, files, CaricaCsvCryptoCom.Atteso(quale));
        return buoni != null && CaricaCsvCryptoCom.Carica(finestra, buoni, quale, false);
    }

    /** Il resoconto di un file che completa movimenti: i numeri hanno un nome loro, e i derivati si annunciano come nelle altre importazioni. */
    private void ResocontoSpeciale(String titolo, String origine, List<Numero> numeri, List<String> nonAbbinati, String spiegazione) {
        Dati d = new Dati(Principale_ResocontoImport.Fotografa(), false);
        d.titolo = titolo;
        d.origine = origine;
        d.numeri = numeri;
        d.nonAbbinati = nonAbbinati;
        d.spiegazioneNonAbbinati = spiegazione;
        d.causaliDerivati.addAll(Importazioni.CausaliDerivatiSegnalate);
        Resoconto(d.Chiudi());
    }

    private static Numero N(String nome, long quanti, String sotto, SezioniUI.Colore colore) {
        return new Numero(nome, quanti, sotto, quanti == 0 ? SezioniUI.Colore.GRIGIO : colore);
    }

    /**
     * Non crea movimenti nuovi: abbina Purchase e Settlement già importati dal CSV delle transazioni. Un contratto liquidato che non si trova dice che manca quel file.
     */
    private boolean DualInvestment(File file) {
        DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(file, DocumentiFonte.TIPO_CSV, "Binance Dual Investment");
        boolean letto = false;
        finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Importazioni.AzzeraContatori();
            Binance_DualInvestment.Esito e = Binance_DualInvestment.Abbina(file, documento.Id);
            letto = e.contrattiTotali > 0;
            if (e.abbinati > 0 || e.aggiornati > 0 || e.collegati > 0) Principale.TabellaCryptodaAggiornare = true;
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            int fatti = e.abbinati + e.aggiornati, no = e.ambigui + e.nonTrovati;
            ResocontoSpeciale(Principale_CaricaFile.Quanti(e.contrattiTotali, "contratto Dual Investment", "contratti Dual Investment"), "Binance, " + file.getName(),
                    List.of(N("Abbinati", fatti, "acquisto e liquidazione insieme", SezioniUI.Colore.VERDE), N("Già a posto", e.giaAPosto, "abbinati da una lettura di prima", SezioniUI.Colore.GRIGIO),
                            N("Ancora aperti", e.nonAncoraLiquidati, "si abbinano quando scadono", SezioniUI.Colore.GRIGIO), N("Senza movimento", no, "non trovati, o più di uno possibile", SezioniUI.Colore.ARANCIO)),
                    e.dettagli, "Di questi contratti nei movimenti non c'è l'acquisto o la liquidazione, o ce n'è più di uno uguale.\nSe mancano, carica il file delle transazioni di quel periodo e poi di nuovo questo.");
            if (e.migrati > 0 || e.riparati > 0) Messaggi.InfoMessage("Contratti Dual Investment aggiornati", TestoAggiornati(e), finestra);
            return true;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Abbinamento Dual Investment", "Errore durante la lettura del file: " + ex.getMessage(), finestra);
            return false;
        } finally {
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            //un documento nuovo che non si è letto non resta fra i documenti
            if (!letto && documento.Nuovo && MovimentiPerDocumento(List.of(documento.Id)).isEmpty()) DocumentiFonte.Annulla(documento.Id);
        }
    }

    private static String TestoAggiornati(Binance_DualInvestment.Esito e) {
        StringBuilder t = new StringBuilder();
        if (e.migrati > 0) {
            t.append("Contratti nella stessa moneta portati alla forma attuale: <b>").append(e.migrati)
                    .append("</b>.<br>La reward ora sta sul sotto-wallet Dual Savings e il Settlement riporta l'intero importo liquidato. Nessun calcolo cambia.<br><br>");
        }
        if (e.riparati > 0) {
            t.append("Scambi differiti ricostruiti: <b>").append(e.riparati).append("</b>.<br>")
                    .append("Erano stati sovrascritti da un altro contratto liquidato nello stesso secondo. Ogni ricostruzione aggiunge una permuta nell'anno indicato e toglie dal ")
                    .append("sotto-wallet Dual Savings un saldo che non esisteva. Possono quindi cambiare le plusvalenze di quell'anno, i costi delle cessioni successive e le giacenze ")
                    .append("di fine anno (quadro W/RW) da quell'anno in poi, anche in anni già dichiarati:<br>")
                    .append(String.join("<br>", e.riparazioni)).append("<br><br>");
        }
        return t.append("Premi <b>Salva</b> per rendere permanenti le modifiche.").toString();
    }

    /** Più file insieme, uno per anno, danno un resoconto solo. */
    private boolean DepositiBybit(File[] files, String exchange) {
        finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Importazioni.AzzeraContatori();
            Bybit_DepositiPrelievi.Esito e = Bybit_DepositiPrelievi.Arricchisci(files, exchange);
            if (e.arricchiti > 0) Principale.TabellaCryptodaAggiornare = true;
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            ResocontoSpeciale(Principale_CaricaFile.Quanti(e.righeTotali, "deposito o prelievo letto", "depositi e prelievi letti"), exchange + ", dettaglio depositi e prelievi",
                    List.of(N("Completati", e.arricchiti, "hanno hash, indirizzo e rete", SezioniUI.Colore.VERDE), N("Già completati", e.giaArricchiti, "da una lettura di prima", SezioniUI.Colore.GRIGIO),
                            N("Non conclusi", e.nonCompletati, "annullati o in attesa", SezioniUI.Colore.GRIGIO), N("Senza movimento", e.ambigui + e.nonTrovati, "non trovati, o più di uno possibile", SezioniUI.Colore.ARANCIO)),
                    e.dettagli, "Se mancano i movimenti, carica prima i file dei conti Spot e Funding e poi di nuovo questo.\nLe righe già completate non cambiano.");
            return true;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Depositi e prelievi " + exchange, "Errore durante la lettura del file: " + ex.getMessage(), finestra);
            return false;
        } finally {
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
    }

    /**
     * Abbina i piani Auto-Invest ({@link Binance_AutoInvest}) in background: gli acquisti dei piani indice pagati in stablecoin e i ribilanciamenti vanno prezzati,
     * anche in rete.
     */
    private boolean AbbinaAutoInvest(File[] files) {
        Download avanzamento = new Download();
        avanzamento.MostraProgressAttesa("Piani Auto-Invest", "Abbinamento in corso...");
        avanzamento.setLocationRelativeTo(finestra);
        Binance_AutoInvest.Esito[] esito = {null};
        //Ogni file riconosciuto si conserva fra i documenti di origine: il Rebalancing è l'origine dei ribilanciamenti,
        //Subscription e Redemption si collegano come supporto ai movimenti che spiegano, nati dal CSV principale
        Map<File, DocumentiFonte.Registrazione> registrazioni = new LinkedHashMap<>();
        Map<File, Integer> documenti = new java.util.HashMap<>();
        Throwable errore = avanzamento.EseguiBloccante(() -> {
            Map<Integer, Integer> prima = Map.of();
            boolean riuscito = false;
            //Con la linea assente i prezzi verrebbero scritti a zero: si aspetta e, se non torna, ci si ferma
            AttesaConnessione.Apri(avanzamento);
            try {
                Importazioni.AzzeraContatori();
                for (File f : files) {
                    Binance_AutoInvest.TipoFile tipo = Binance_AutoInvest.RiconosciFile(f);
                    if (tipo != Binance_AutoInvest.TipoFile.SUBSCRIPTION && tipo != Binance_AutoInvest.TipoFile.REBALANCING && tipo != Binance_AutoInvest.TipoFile.REDEMPTION) continue;
                    DocumentiFonte.Registrazione r = DocumentiFonte.Registra(f, DocumentiFonte.TIPO_CSV, "Binance Auto-Invest " + tipo.nome);
                    if (r.Id <= 0) continue;
                    registrazioni.put(f, r);
                    documenti.put(f, r.Id);
                }
                prima = MovimentiPerDocumento(documenti.values());
                esito[0] = Binance_AutoInvest.Abbina(documenti, files);
                riuscito = true;
                Binance_AutoInvest.Esito e = esito[0];
                if (e.Creati() > 0 || e.scambiDifferitiSostituiti > 0 || e.documentiCompletati > 0 || e.collegati > 0) Principale.TabellaCryptodaAggiornare = true;
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            } finally {
                //Un documento nuovo resta se l'abbinamento è arrivato in fondo, anche senza movimenti suoi. Se è fallito si toglie, salvo
                //che qualche ribilanciamento creato prima dell'errore vi punti già
                Map<Integer, Integer> dopo = MovimentiPerDocumento(documenti.values());
                for (DocumentiFonte.Registrazione r : registrazioni.values()) {
                    if (!riuscito && r.Nuovo && dopo.getOrDefault(r.Id, 0) == 0) DocumentiFonte.Annulla(r.Id);
                    else DocumentiFonte.AggiornaMovimenti(r.Id, dopo.getOrDefault(r.Id, 0) - prima.getOrDefault(r.Id, 0));
                }
                AttesaConnessione.Chiudi();
            }
        }, "la lettura dei file Auto-Invest", finestra);
        Binance_AutoInvest.Esito e = esito[0];
        if (errore != null || e == null) return false;
        List<String> righe = new ArrayList<>(e.avvisi);
        righe.addAll(e.dettagli);
        if (e.monetePerPrezzo > 0) {
            righe.add(0, "Verso dei ribilanciamenti ricavato dai prezzi di mercato per " + e.monetePerPrezzo + " monete (piano non ancora riscattato): le quantità di pochi centesimi"
                    + " possono avere il verso sbagliato");
        }
        ResocontoSpeciale("Piani Auto-Invest", "Binance, " + Principale_CaricaFile.Quanti(e.Totali(), "esecuzione, ribilanciamento o riscatto", "esecuzioni, ribilanciamenti e riscatti"),
                List.of(N("Abbinati", e.Creati(), "ricostruiti adesso", SezioniUI.Colore.VERDE), N("Già a posto", e.GiaAPosto(), "da una lettura di prima", SezioniUI.Colore.GRIGIO),
                        N("Non abbinati", e.NonSistemati(), "da guardare", SezioniUI.Colore.ARANCIO)),
                righe, "Se mancano i movimenti, carica prima il file delle transazioni di quel periodo e poi di nuovo questi.\nQuello che è già abbinato non cambia.");
        //Uno scambio differito automatico rifatto cambia una permuta in un anno che può essere già dichiarato
        if (!e.riparazioni.isEmpty()) {
            Messaggi.InfoMessage("Scambi differiti rifatti", "Scambi differiti automatici che univano movimenti di esecuzioni diverse, annullati e rifatti dal file: <b>"
                    + e.riparazioni.size() + "</b>.<br>Possono cambiare le plusvalenze di quegli anni e i costi delle cessioni successive, anche in anni già dichiarati:<br>"
                    + String.join("<br>", e.riparazioni), finestra);
        }
        return true;
    }

    /** Che cosa fare dei file Auto-Invest scelti, dopo il controllo di {@link #ControllaSelezioneAutoInvest}. */
    private enum SceltaAutoInvest { ABBINA, RIFAI, ANNULLA }

    /**
     * L'avviso mostrato prima di scegliere i file Auto-Invest: cosa cambia nei movimenti importati, cosa il programma aggiunge
     * con le quantità del file e cosa ricostruisce da sé (il verso e gli abbinamenti dei ribilanciamenti). La risposta va nel log
     * come ogni {@link AppDialog}.
     *
     * @return {@code true} per proseguire con la scelta dei file
     */
    private boolean AvvisoAutoInvest() {
        AppDialog.DialogResult r = AppDialog.builder(finestra)
                .windowTitle("Piani Auto-Invest di Binance")
                .bodyTitle("Come vengono usati i file Auto-Invest")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("I file Subscription, Rebalancing e Redemption completano i movimenti già importati dal file delle transazioni.\n"
                        + "Le righe importate cambiano solo nella classificazione, quantità e valori restano quelli del file.\n"
                        + "Il resto viene scritto subito su un sotto-wallet Auto-Invest dello stesso exchange, senza una conferma "
                        + "riga per riga, e alla fine il resoconto conta quello che è stato scritto.")
                .detailsScrollable()
                .details("Acquisti dei piani.\n"
                        + "Ogni acquisto del file Subscription diventa uno scambio sul sotto-wallet, con le quantità del file.\n"
                        + "Per esempio un piano BTC ed ETH da 100 USDT diventa il trasferimento dei 100 USDT sul sotto-wallet, "
                        + "uno scambio da 60 USDT in BTC e uno da 40 USDT in ETH, e il ritorno di BTC ed ETH sullo Spot.\n\n"
                        + "Piani pagati da Flexible Savings prima di metà 2023.\n"
                        + "Il file delle transazioni non registra il prelievo da Flexible Savings, c'è solo l'entrata delle monete comprate.\n"
                        + "Il programma aggiunge quel prelievo, con l'importo del file Subscription e il valore delle monete ricevute.\n\n"
                        + "Ribilanciamenti dei piani legati a un indice.\n"
                        + "Il file Rebalancing dà le quantità ma non dice quali monete sono state vendute e quali comprate.\n"
                        + "Per un piano già riscattato il verso è l'unico che riporta tutte le monete a zero, per un piano ancora "
                        + "aperto il programma lo stima dai prezzi di mercato.\n"
                        + "Le monete vendute si dividono fra quelle comprate in proporzione al valore: gli scambi fra cripto dei "
                        + "ribilanciamenti sono quindi ricostruiti dal programma, il file non li mostra.\n\n"
                        + "I tre file vanno scelti insieme: il verso dei ribilanciamenti si ricava da tutti.\n"
                        + "Annullando la classificazione di un movimento si toglie l'intera esecuzione, il ribilanciamento o il "
                        + "riscatto di cui fa parte, e i movimenti importati tornano com'erano.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("continua", "Continua").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        return r != null && r.isAction("continua");
    }

    /**
     * Controlla i file Auto-Invest scelti e, se manca qualcosa ai ribilanciamenti, chiede che cosa fare.
     * @param files i file scelti
     * @return {@code ABBINA} se la scelta è completa o l'utente prosegue comunque, {@code RIFAI} per tornare alla
     *         selezione, {@code ANNULLA} se rinuncia o chiude il dialogo
     */
    private SceltaAutoInvest ControllaSelezioneAutoInvest(File[] files) {
        //Il tipo si riconosce dall'intestazione, non dal nome: l'utente può aver rinominato i file
        java.util.Set<Binance_AutoInvest.TipoFile> tipi = java.util.EnumSet.noneOf(Binance_AutoInvest.TipoFile.class);
        StringBuilder scelti = new StringBuilder();
        StringBuilder nonLetti = new StringBuilder();
        int riconosciuti = 0;
        for (File f : files) {
            Binance_AutoInvest.TipoFile tipo = Binance_AutoInvest.RiconosciFile(f);
            tipi.add(tipo);
            scelti.append("\n- ").append(SenzaHtml(f.getName())).append(" (")
                    .append(tipo == Binance_AutoInvest.TipoFile.SCONOSCIUTO ? "non riconosciuto" : tipo.nome)
                    .append(")");
            if (tipo == Binance_AutoInvest.TipoFile.TRANSAZIONI) {
                nonLetti.append("\n- ").append(SenzaHtml(f.getName())).append(": è il file delle transazioni"
                        + " Binance, va caricato prima, come File delle transazioni.");
            } else if (tipo == Binance_AutoInvest.TipoFile.SCONOSCIUTO) {
                nonLetti.append("\n- ").append(SenzaHtml(f.getName())).append(": la prima riga non è l'intestazione"
                        + " di un file Subscription, Rebalancing o Redemption.");
            } else {
                riconosciuti++;
            }
        }
        if (nonLetti.length() > 0) {
            int n = files.length - riconosciuti;
            AppDialog.Builder avviso = AppDialog.builder(finestra)
                    .windowTitle("File Auto-Invest non riconosciuti")
                    .bodyTitle(n == 1 ? "Un file scelto non è un file di dettaglio Auto-Invest"
                            : n + " file scelti non sono file di dettaglio Auto-Invest")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message(riconosciuti == 0 ? "Nessuno dei file scelti può essere letto da questa voce."
                            : "Questi file non verranno letti, gli altri sì.")
                    .details("Il tipo di ogni file si riconosce dal contenuto, cioè dalla prima riga, non dal nome:"
                            + " i file rinominati vanno bene. Un file aperto e risalvato con un foglio di calcolo può"
                            + " non essere più riconosciuto, in quel caso va riscaricato da Binance.\n" + nonLetti
                            + "\n\nFile scelti:" + scelti)
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build());
            if (riconosciuti > 0) {
                avviso.action(AppDialog.DialogAction.builder("prosegui", "Prosegui senza quei file")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build());
            }
            AppDialog.DialogResult esito = avviso
                    .action(AppDialog.DialogAction.builder("rifai", "Rifai la selezione")
                            .role(AppDialog.ActionRole.PRIMARY)
                            .build())
                    .showDialog();
            if (esito == null || !esito.isAction("prosegui")) {
                return esito != null && esito.isAction("rifai") ? SceltaAutoInvest.RIFAI : SceltaAutoInvest.ANNULLA;
            }
        }
        java.util.List<Binance_AutoInvest.TipoFile> mancanti = Binance_AutoInvest.MancantiPerRibilanciamenti(tipi);
        if (mancanti.isEmpty()) {
            return SceltaAutoInvest.ABBINA;
        }
        String elencoMancanti = mancanti.size() == 2
                ? "i file " + mancanti.get(0).nome + " e " + mancanti.get(1).nome
                : "il file " + mancanti.get(0).nome;
        AppDialog.DialogResult result = AppDialog.builder(finestra)
                .windowTitle("File Auto-Invest incompleti")
                .bodyTitle("Manca" + (mancanti.size() == 2 ? "no " : " ") + elencoMancanti)
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("Il file Rebalancing va scelto insieme ai file Subscription e Redemption.")
                .details("Il file Rebalancing non dice quali monete sono state vendute e quali comprate: il programma"
                        + " lo ricava dagli acquisti del file Subscription e dai riscatti del file Redemption, solo se"
                        + " sono scelti nello stesso passaggio. Senza, il verso viene stimato dai prezzi di mercato,"
                        + " e un ribilanciamento ricostruito non viene rifatto ai passaggi successivi: per correggerlo"
                        + " andrebbe prima cancellato.\n\nFile scelti:" + scelti)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("prosegui", "Prosegui comunque")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("rifai", "Rifai la selezione")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();
        if (result != null && result.isAction("prosegui")) {
            return SceltaAutoInvest.ABBINA;
        }
        return result != null && result.isAction("rifai") ? SceltaAutoInvest.RIFAI : SceltaAutoInvest.ANNULLA;
    }

    // ------------------------------------------------------------------------------------------------ le spese delle carte

    /** Un nome di file dentro l'HTML di un dialogo: i caratteri che l'HTML interpreta diventano testo. */
    private static String SenzaHtml(String testo) {
        return testo.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Il CSV della carta MiniPay ({@link MiniPay_SpeseCarta}): controlla che il wallet MiniPay esista e che la catena sia
     * scaricata fino all'ultima riga del file (altrimenti propone di scaricarla), mostra cosa verra' corretto con lo spread
     * e, su conferma, scrive valori e note e conserva il file come documento di supporto.
     */
    private boolean ImportaSpeseCartaMiniPay(File[] files) {
        File file = files[0];
        finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            java.util.List<MiniPay_SpeseCarta.Riga> righe;
            try {
                righe = MiniPay_SpeseCarta.Leggi(java.nio.file.Files.readString(file.toPath(), java.nio.charset.StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ex) {
                Messaggi.WarningMessage("Carta MiniPay", "Il file non &egrave; la cronologia della carta MiniPay:<br>"
                        + ex.getMessage(), finestra);
                return false;
            } catch (java.io.IOException ex) {
                Messaggi.WarningMessage("Carta MiniPay", "Impossibile leggere il file:<br>" + ex.getMessage(), finestra);
                return false;
            }

            //1. Il wallet MiniPay deve esistere: senza, nessun movimento da correggere e nessun posto dove scaricarli
            String prefisso = MiniPay_SpeseCarta.PrefissoWallet(righe);
            java.util.List<String> wallet = MiniPay_SpeseCarta.WalletCompatibili(
                    DatabaseH2.Pers_Wallets_LeggiTabella().values(), prefisso);
            if (wallet.isEmpty()) {
                Messaggi.WarningMessage("Carta MiniPay - importazione annullata",
                        "In Gestione Wallet non c'&egrave; nessun wallet sulla rete Celo"
                        + (prefisso == null ? "" : " il cui indirizzo inizi per <b>" + prefisso + "</b>")
                        + ".<br>Aggiungi prima il wallet MiniPay (voce <b>MiniPay (CELO)</b>) e poi rileggi il file.", finestra);
                return false;
            }
            if (wallet.size() > 1) {
                Messaggi.WarningMessage("Carta MiniPay - importazione annullata",
                        "In Gestione Wallet ci sono " + wallet.size() + " wallet sulla rete Celo e il file non contiene un"
                        + " deposito dal quale riconoscere quello giusto.", finestra);
                return false;
            }
            String walletMiniPay = wallet.get(0);
            String safe = Trans_MiniPay.SafeRegistrate().get(walletMiniPay.toLowerCase());
            java.util.Set<String> nomi = MiniPay_SpeseCarta.NomiWallet(walletMiniPay, safe);

            //2. Le spese del file devono essere nell'archivio: se l'ultimo movimento scaricato e' precedente all'ultima
            //riga approvata del file si scarica prima (il pagamento puo' comunque non essere ancora sulla catena)
            long finoA = MiniPay_SpeseCarta.UltimoApprovatoMs(righe);
            long scaricatoFino = MiniPay_SpeseCarta.UltimoMovimentoMs(Principale.MappaCryptoWallet, nomi);
            if (scaricatoFino < finoA) {
                finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                AppDialog.DialogResult scarica = AppDialog.builder(finestra)
                        .windowTitle("Carta MiniPay")
                        .bodyTitle("Movimenti non aggiornati")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("I movimenti del wallet MiniPay sono scaricati fino al <b>"
                                + (scaricatoFino == 0 ? "- (nessuno)" : FunzioniDate.ConvertiDatadaLongAlSecondo(scaricatoFino))
                                + "</b>, il file arriva al <b>" + FunzioniDate.ConvertiDatadaLongAlSecondo(finoA) + "</b>.")
                        .details("Prima di abbinare le spese scarico i nuovi movimenti dalla catena. Se rinunci l'importazione"
                                + " viene annullata.")
                        .action(AppDialog.DialogAction.builder("annulla", "Annulla importazione")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("scarica", "Scarica ora")
                                .role(AppDialog.ActionRole.PRIMARY).build())
                        .showDialog();
                if (scarica == null || !"scarica".equals(scarica.getActionId())) {
                    return false;
                }
                GUI_GestioneWallets gestione = new GUI_GestioneWallets();
                gestione.setLocationRelativeTo(finestra);
                gestione.AggiornaWallets(java.util.List.of(walletMiniPay + ";"
                        + Trans_MiniPay.UltimoBloccoImportato(Principale.MappaCryptoWallet, walletMiniPay) + ";" + Trans_MiniPay.RETE));
                safe = Trans_MiniPay.SafeRegistrate().get(walletMiniPay.toLowerCase());
                nomi = MiniPay_SpeseCarta.NomiWallet(walletMiniPay, safe);
                finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            }

            //3. Anteprima: niente viene scritto prima della conferma
            MiniPay_SpeseCarta.Piano piano = MiniPay_SpeseCarta.Pianifica(righe, Principale.MappaCryptoWallet, nomi,
                    Prezzi::CambioUSDEUR);
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            if (piano.abbinamenti.isEmpty() && piano.conferme.isEmpty()) {
                Messaggi.InfoMessage("Carta MiniPay", "Nessuna spesa da correggere.",
                        MiniPay_SpeseCarta.RiepilogoHtml(piano, 15), finestra);
                return false;
            }
            AppDialog.DialogResult conferma = AppDialog.builder(finestra)
                    .windowTitle("Carta MiniPay")
                    .bodyTitle("Spese della carta MiniPay")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("Movimenti che verranno corretti: <b>" + piano.abbinamenti.size() + "</b>."
                            + (piano.movimentiDaDividere() + piano.movimentiDaRiorare() == 0 ? ""
                                    : "<br>Con l'orario del pagamento con la carta: <b>" + piano.movimentiDaDividere()
                                    + "</b> divisi (in <b>" + piano.pezziDaCreare() + "</b> movimenti) e <b>"
                                    + piano.movimentiDaRiorare() + "</b> spostati.")
                            + (piano.conferme.isEmpty() ? "" : "<br>Movimenti con pagamento in attesa ora confermato: <b>"
                                    + piano.conferme.size() + "</b>."))
                    .details(MiniPay_SpeseCarta.RiepilogoHtml(piano, 15))
                    .detailsScrollable()
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("applica", "Applica")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (conferma == null || !"applica".equals(conferma.getActionId())) {
                return false;
            }

            //4. Il file si conserva come documento di supporto e si collega a tutto il gruppo di ogni movimento corretto
            DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(file, DocumentiFonte.TIPO_CSV, "MiniPay carta");
            int corretti = MiniPay_SpeseCarta.Applica(piano, documento.Id);
            if (corretti == 0 && documento.Nuovo) {
                DocumentiFonte.Annulla(documento.Id);
            }
            Principale.TabellaCryptodaAggiornare = true;
            Messaggi.SuccessMessage("Carta MiniPay", "Movimenti corretti: <b>" + corretti + "</b>"
                    + (piano.movimentiDaDividere() + piano.movimentiDaRiorare() == 0 ? "" : " (divisi: <b>" + piano.movimentiDaDividere()
                            + "</b>, orario spostato: <b>" + piano.movimentiDaRiorare() + "</b>)") + ".<br>"
                    + "Spread complessivo: <b>" + MiniPay_SpeseCarta.Segno(piano.totaleSalvato().subtract(piano.totaleReale()))
                    + " EUR (" + MiniPay_SpeseCarta.Segno(piano.spreadPercentuale()) + "%)</b>.<br><br>"
                    + "Il valore in euro dei movimenti &egrave; cambiato: le plusvalenze e le giacenze degli anni interessati"
                    + " vengono ricalcolate.<br>Premi <b>Salva</b> nella sezione 'Transazioni' per rendere permanenti"
                    + " le modifiche.", finestra);
            return true;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Carta MiniPay", "Errore durante l'importazione: " + ex.getMessage(), finestra);
        } finally {
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
        return false;
    }

    /**
     * Il CSV della carta ether.fi ({@link EtherFi_SpeseCarta}): stesso percorso di {@link #ImportaSpeseCartaMiniPay}, con il
     * conto ether.fi Cash (la Safe) al posto del wallet MiniPay e l'abbinamento per tempo e importo coerente.
     */
    private boolean ImportaSpeseCartaEtherFi(File[] files) {
        File file = files[0];
        finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            java.util.List<EtherFi_SpeseCarta.Riga> righe;
            try {
                righe = EtherFi_SpeseCarta.Leggi(java.nio.file.Files.readString(file.toPath(), java.nio.charset.StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ex) {
                Messaggi.WarningMessage("Carta ether.fi", "Il file non &egrave; la cronologia della carta ether.fi:<br>"
                        + ex.getMessage(), finestra);
                return false;
            } catch (java.io.IOException ex) {
                Messaggi.WarningMessage("Carta ether.fi", "Impossibile leggere il file:<br>" + ex.getMessage(), finestra);
                return false;
            }

            //1. Il conto ether.fi Cash deve esistere (e essere stato riconosciuto da un'importazione): il file non porta
            //nessun indirizzo, quindi con piu' conti si chiede quale
            java.util.List<String> wallet = EtherFi_SpeseCarta.WalletCompatibili(
                    DatabaseH2.Pers_Wallets_LeggiTabella().values(), Trans_EtherFi.SafeRegistrati());
            if (wallet.isEmpty()) {
                Messaggi.WarningMessage("Carta ether.fi - importazione annullata",
                        "In Gestione Wallet non c'&egrave; nessun conto <b>ether.fi Cash (OP)</b> gi&agrave; importato.<br>"
                        + "Aggiungilo prima da Gestione Wallet, scarica i suoi movimenti e poi rileggi il file.", finestra);
                return false;
            }
            String walletEtherFi = wallet.get(0);
            if (wallet.size() > 1) {
                walletEtherFi = AppDialog.showComboBoxDialog(finestra, "Carta ether.fi", "Quale conto?",
                        "In Gestione Wallet ci sono " + wallet.size() + " conti ether.fi Cash e il file non dice di quale sia.",
                        "Conto:", wallet.toArray(new String[0]));
                if (walletEtherFi == null) {
                    return false;
                }
            }

            //2. Le spese del file devono essere nell'archivio: se l'ultimo movimento scaricato e' precedente all'ultima
            //spesa conclusa si scarica prima (l'evento sulla catena e' al momento del pagamento)
            long finoA = EtherFi_SpeseCarta.UltimaSpesaConclusaMs(righe);
            long scaricatoFino = EtherFi_SpeseCarta.UltimoMovimentoMs(Principale.MappaCryptoWallet, walletEtherFi);
            if (scaricatoFino < finoA) {
                finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                AppDialog.DialogResult scarica = AppDialog.builder(finestra)
                        .windowTitle("Carta ether.fi")
                        .bodyTitle("Movimenti non aggiornati")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("I movimenti del conto ether.fi Cash sono scaricati fino al <b>"
                                + (scaricatoFino == 0 ? "- (nessuno)" : FunzioniDate.ConvertiDatadaLongAlSecondo(scaricatoFino))
                                + "</b>, la ultima spesa conclusa del file &egrave; del <b>"
                                + FunzioniDate.ConvertiDatadaLongAlSecondo(finoA) + "</b>.")
                        .details("Prima di abbinare le spese scarico i nuovi movimenti dalla catena. Se rinunci l'importazione"
                                + " viene annullata.")
                        .action(AppDialog.DialogAction.builder("annulla", "Annulla importazione")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("scarica", "Scarica ora")
                                .role(AppDialog.ActionRole.PRIMARY).build())
                        .showDialog();
                if (scarica == null || !"scarica".equals(scarica.getActionId())) {
                    return false;
                }
                GUI_GestioneWallets gestione = new GUI_GestioneWallets();
                gestione.setLocationRelativeTo(finestra);
                gestione.AggiornaWallets(java.util.List.of(walletEtherFi + ";"
                        + Trans_EtherFi.UltimoBloccoImportato(Principale.MappaCryptoWallet, walletEtherFi) + ";" + Trans_EtherFi.RETE));
                finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            }

            //3. Anteprima: niente viene scritto prima della conferma
            EtherFi_SpeseCarta.Piano piano = EtherFi_SpeseCarta.Pianifica(righe, Principale.MappaCryptoWallet, walletEtherFi,
                    Prezzi::CambioUSDEUR);
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            if (piano.abbinamenti.isEmpty()) {
                Messaggi.InfoMessage("Carta ether.fi", "Nessuna spesa da correggere.",
                        EtherFi_SpeseCarta.RiepilogoHtml(piano, 15), finestra);
                return false;
            }
            AppDialog.DialogResult conferma = AppDialog.builder(finestra)
                    .windowTitle("Carta ether.fi")
                    .bodyTitle("Spese della carta ether.fi")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("Movimenti che verranno corretti: <b>" + piano.abbinamenti.size() + "</b>.")
                    .details(EtherFi_SpeseCarta.RiepilogoHtml(piano, 15))
                    .detailsScrollable()
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("applica", "Applica")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (conferma == null || !"applica".equals(conferma.getActionId())) {
                return false;
            }

            //4. Il file si conserva come documento di supporto e si collega a tutto il gruppo di ogni movimento corretto
            DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(file, DocumentiFonte.TIPO_CSV, "ether.fi carta");
            int corretti = EtherFi_SpeseCarta.Applica(piano, documento.Id);
            if (corretti == 0 && documento.Nuovo) {
                DocumentiFonte.Annulla(documento.Id);
            }
            Principale.TabellaCryptodaAggiornare = true;
            Messaggi.SuccessMessage("Carta ether.fi", "Movimenti corretti: <b>" + corretti + "</b>.<br>"
                    + "Spread complessivo: <b>" + MiniPay_SpeseCarta.Segno(piano.totaleSalvato().subtract(piano.totaleReale()))
                    + " EUR (" + MiniPay_SpeseCarta.Segno(piano.spreadPercentuale()) + "%)</b>.<br><br>"
                    + "Il valore in euro dei movimenti &egrave; cambiato: le plusvalenze e le giacenze degli anni interessati"
                    + " vengono ricalcolate.<br>Premi <b>Salva</b> nella sezione 'Transazioni' per rendere permanenti"
                    + " le modifiche.", finestra);
            return true;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Carta ether.fi", "Errore durante l'importazione: " + ex.getMessage(), finestra);
        } finally {
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
        return false;
    }

    /**
     * Gli estratti conto PDF della carta OKX ({@link OKX_SpeseCarta}): stesso percorso di {@link #ImportaSpeseCartaEtherFi}, con
     * il wallet della carta su X Layer individuato dallo scaricamento OKX e piu' estratti mensili insieme.
     */
    private boolean ImportaSpeseCartaOKX(File[] files) {
        finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            java.util.List<OKX_SpeseCarta.Estratto> estratti = new java.util.ArrayList<>();
            for (int i = 0; i < files.length; i++) {
                try {
                    String testo = OKX_SpeseCarta.TestoDaPdf(java.nio.file.Files.readAllBytes(files[i].toPath()));
                    estratti.add(OKX_SpeseCarta.Leggi(testo, i));
                } catch (IllegalArgumentException ex) {
                    Messaggi.WarningMessage("Carta OKX", "Il file \"" + files[i].getName() + "\" non &egrave; un estratto conto"
                            + " della carta OKX:<br>" + ex.getMessage(), finestra);
                    return false;
                } catch (java.io.IOException | RuntimeException ex) {
                    Messaggi.WarningMessage("Carta OKX", "Impossibile leggere il file \"" + files[i].getName() + "\":<br>"
                            + ex.getMessage(), finestra);
                    return false;
                }
            }

            //1. Il wallet della carta lo individua lo scaricamento OKX via API (bill 325) e deve essere fra i wallet DeFi
            String wallet = DatabaseH2.Pers_Opzioni_Leggi(OKX_WalletCarta.OPZIONE_WALLET);
            if (wallet == null || wallet.isBlank()
                    || DatabaseH2.Pers_Wallets_LeggiTabella().get(wallet.trim() + "_" + Trans_XLayer.RETE) == null) {
                Messaggi.WarningMessage("Carta OKX - importazione annullata",
                        "Il wallet della carta OKX su X Layer non &egrave; ancora stato individuato.<br>"
                        + "Lo trova da solo lo scaricamento di OKX da Exchange API, alla prima ricarica della carta: scarica"
                        + " prima OKX e poi rileggi gli estratti.", finestra);
                return false;
            }
            wallet = wallet.trim();

            //2. Le spese degli estratti devono essere nell'archivio: il regolamento sulla catena arriva fino a un giorno dopo
            java.time.LocalDate ultimo = OKX_SpeseCarta.UltimoGiorno(estratti);
            long finoA = ultimo.plusDays(1).atStartOfDay(java.time.ZoneId.of("Europe/Rome")).toInstant().toEpochMilli();
            long scaricatoFino = OKX_SpeseCarta.UltimoMovimentoMs(Principale.MappaCryptoWallet, wallet);
            if (scaricatoFino < finoA && System.currentTimeMillis() > scaricatoFino) {
                finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                AppDialog.DialogResult scarica = AppDialog.builder(finestra)
                        .windowTitle("Carta OKX")
                        .bodyTitle("Movimenti forse non aggiornati")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("I movimenti del wallet della carta arrivano fino al <b>"
                                + (scaricatoFino == 0 ? "- (nessuno)" : FunzioniDate.ConvertiDatadaLongAlSecondo(scaricatoFino))
                                + "</b>, gli estratti fino al <b>" + ultimo.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                                + "</b>.")
                        .details("Le spese vengono regolate sulla catena anche un giorno dopo: prima di abbinarle posso scaricare i"
                                + " nuovi movimenti del wallet della carta.")
                        .action(AppDialog.DialogAction.builder("annulla", "Annulla importazione")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("prosegui", "Prosegui senza scaricare")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("scarica", "Scarica ora")
                                .role(AppDialog.ActionRole.PRIMARY).build())
                        .showDialog();
                if (scarica == null || "annulla".equals(scarica.getActionId())) {
                    return false;
                }
                if ("scarica".equals(scarica.getActionId())) {
                    final Trans_XLayer.EsitoCarta[] esito = {null};
                    Download progress = new Download();
                    progress.setIndeterminate(true);
                    progress.SetLabel("Aggiornamento del wallet della carta OKX su X Layer");
                    progress.setLocationRelativeTo(finestra);
                    progress.EseguiBloccante(() -> esito[0] = Trans_XLayer.AggiornaWalletCarta(() -> progress.FineThread,
                            progress::SetMessaggioAvanzamento), "Aggiornamento del wallet della carta OKX", finestra);
                    if (esito[0] != null && !esito[0].completo()) {
                        Messaggi.WarningMessage("Carta OKX", "Aggiornamento del wallet della carta non completato: abbino con i"
                                + " movimenti gi&agrave; presenti.", finestra);
                    }
                }
                finestra.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            }

            //3. Anteprima: niente viene scritto prima della conferma
            OKX_SpeseCarta.Piano piano = OKX_SpeseCarta.Pianifica(estratti, Principale.MappaCryptoWallet, wallet);
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            if (piano.abbinamenti.isEmpty()) {
                Messaggi.InfoMessage("Carta OKX", "Nessuna spesa da correggere.", OKX_SpeseCarta.RiepilogoHtml(piano, 15), finestra);
                return false;
            }
            AppDialog.DialogResult conferma = AppDialog.builder(finestra)
                    .windowTitle("Carta OKX")
                    .bodyTitle("Spese della carta OKX")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("Spese abbinate: <b>" + piano.speseAbbinate() + "</b>, movimenti che verranno corretti: <b>"
                            + piano.movimentiCorretti() + "</b>.")
                    .details(OKX_SpeseCarta.RiepilogoHtml(piano, 15))
                    .detailsScrollable()
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("applica", "Applica")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (conferma == null || !"applica".equals(conferma.getActionId())) {
                return false;
            }

            //4. Ogni estratto si conserva come documento di supporto e si collega alle gambe delle sue spese
            int[] idDocumenti = new int[files.length];
            boolean[] nuovi = new boolean[files.length];
            for (int i = 0; i < files.length; i++) {
                DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(files[i], DocumentiFonte.TIPO_PDF, "OKX carta");
                idDocumenti[i] = documento.Id;
                nuovi[i] = documento.Nuovo;
            }
            int corretti = OKX_SpeseCarta.Applica(piano, idDocumenti);
            java.util.Set<Integer> usati = new java.util.HashSet<>();
            for (OKX_SpeseCarta.Abbinamento a : piano.abbinamenti) for (OKX_SpeseCarta.Riga r : a.pagamenti) usati.add(r.file());
            for (int i = 0; i < files.length; i++) {
                if (nuovi[i] && idDocumenti[i] > 0 && !usati.contains(i)) DocumentiFonte.Annulla(idDocumenti[i]);
            }
            Principale.TabellaCryptodaAggiornare = true;
            Messaggi.SuccessMessage("Carta OKX", "Movimenti corretti: <b>" + corretti + "</b>.<br>"
                    + "Spread complessivo: <b>" + MiniPay_SpeseCarta.Segno(piano.totaleSalvato().subtract(piano.totaleReale()))
                    + " EUR (" + MiniPay_SpeseCarta.Segno(piano.spreadPercentuale()) + "%)</b>.<br><br>"
                    + "Il valore in euro dei movimenti &egrave; cambiato: le plusvalenze e le giacenze degli anni interessati"
                    + " vengono ricalcolate.<br>Premi <b>Salva</b> nella sezione 'Transazioni' per rendere permanenti"
                    + " le modifiche.", finestra);
            return true;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Carta OKX", "Errore durante l'importazione: " + ex.getMessage(), finestra);
        } finally {
            finestra.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
        return false;
    }

    /** Quanti movimenti dell'archivio puntano a ciascuno dei documenti dati (campo [41]), come origine o supporto. */
    private static java.util.Map<Integer, Integer> MovimentiPerDocumento(java.util.Collection<Integer> ids) {
        java.util.Map<Integer, Integer> conteggi = new java.util.HashMap<>();
        if (ids.isEmpty()) return conteggi;
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v == null || v.length <= 41) continue;
            for (int id : ids) {
                if (DocumentiFonte.Collegato(v[41], id)) conteggi.merge(id, 1, Integer::sum);
            }
        }
        return conteggi;
    }
}
