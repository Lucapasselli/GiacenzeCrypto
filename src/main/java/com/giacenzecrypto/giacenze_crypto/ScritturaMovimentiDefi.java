package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * La scrittura in archivio delle transazioni scaricate dagli explorer e dai nodi ({@link TransazioneDefi}): classificazione
 * e prezzi ({@link TransazioneDefi#RitornaRigheTabella}), marcatura dei token truffa, ID univoco, documento di origine in
 * {@code [41]}, abbinamenti di carte e conti. Una strada sola per l'aggiornamento dei wallet ({@link GUI_GestioneWallets})
 * e per l'importazione di una transazione singola ({@link ImportaTransazioneSingola}).
 * <p>
 * Nessun dialogo: la rettifica delle giacenze della moneta della rete la propone chi chiama, con
 * {@link Esito#walletDaRettificare()}.
 */
final class ScritturaMovimentiDefi {

    private ScritturaMovimentiDefi() {}

    /**
     * @param scartato {@code true} se la sessione si è fermata (Interrompi, connessione assente) e non si è scritto nulla
     * @param scritti movimenti scritti in archivio
     * @param walletDaRettificare {@code "wallet (rete)"} → {@code {wallet, rete}} dei wallet scritti la cui moneta della rete
     *        si può confrontare col saldo sulla blockchain ({@link Importazioni#DeFi_GiacenzeL1_Sistema})
     * @param cauzioni righe dei giroconti del SOL dell'affitto delle posizioni Orca, già comprese in {@code scritti}
     *        ({@link CauzionePosizioni})
     * @param staking righe dei giroconti e delle ricompense dello staking nativo di Solana, già comprese in {@code scritti}
     *        ({@link StakingSolana})
     * @param rebasing righe degli interessi o dei cali dei token a saldo variabile, già comprese in {@code scritti}
     *        ({@link RebasingAutomatico})
     */
    record Esito(boolean scartato, int scritti, Map<String, String[]> walletDaRettificare, int cauzioni, int staking, int rebasing) {}

    /**
     * Classifica e scrive le transazioni. Le righe si raccolgono prima in un elenco e si scrivono nelle mappe principali
     * solo se si arriva in fondo senza interruzioni: un'interruzione non lascia traccia della sessione.
     *
     * @param marcati riceve i token truffa marcati SCAM ({@link TokenTruffa}), per il messaggio finale
     */
    static Esito Scrivi(Map<String, TransazioneDefi> MappaTransazioniDefi, Download progress, int IdDocumentoDefi,
            List<TokenTruffa.Marcatura> marcati) {
        Map<String, String[]> Mappa_Wallet_Dati = new TreeMap<>();
        boolean interrotto = false;
        int i = 0;
        //La classificazione fatta da RitornaRigheTabella() include una seconda fase di
        //recupero prezzi: va quindi controllato anche qui il pulsante "Interrompi".
        //Le righe vengono prima solo raccolte in un buffer e scritte nelle mappe
        //principali (MappaCryptoWallet, Mappa_Wallet) solo se l'operazione arriva in
        //fondo senza essere interrotta, così un'interruzione non lascia nessuna
        //traccia parziale della sessione, esattamente come già avviene per la prima fase.
        List<String[]> RigheDaScrivere = new ArrayList<>();
        List<TokenTruffa.Riga> RighePerTruffe = new ArrayList<>();
        int NumTrans = 0, TotTrans = MappaTransazioniDefi.size();
        if (TotTrans > 0) System.out.println("Classificazione e prezzi di " + TotTrans + " transazioni...");
        outer:
        for (TransazioneDefi v : MappaTransazioniDefi.values()) {
            if (progress.FineThread()) {
                interrotto = true;
                break;
            }
            NumTrans++;
            progress.SetMessaggioAvanzamento("Classificazione e prezzi: transazione " + NumTrans + " di " + TotTrans);
            List<String[]> RigheTransazione = v.RitornaRigheTabella();
            //Affitto dei conti token lasciato fuori dalla gamba SOL o reso: si scrive nella prima riga, il libro lo ricostruisce da lì
            AffittoContiToken.Segna(RigheTransazione, v.AffittoEscluso);
            for (String[] st : RigheTransazione) {
                if (progress.FineThread()) {
                    interrotto = true;
                    break outer;
                }
                RigheDaScrivere.add(st);
                RighePerTruffe.add(new TokenTruffa.Riga(st, v.FirmaVerificabile, v.FirmataDalWallet, v.StoriaCompleta));
            }
        }

        if (interrotto || AttesaConnessione.Abortita()) {
            //L'utente ha premuto "Interrompi" durante la seconda fase di recupero prezzi, oppure
            //e' caduta la connessione e non e' tornata: scarto tutti i movimenti scaricati in
            //questa sessione, come già avviene se l'interruzione avviene durante la prima fase
            //(Importazioni.DeFi_RitornaTransazioni). Meglio niente che movimenti senza prezzo.
            if (AttesaConnessione.Abortita()) {
                Importazioni.PremettiSconosciuti(Importazioni.AVVISO_IMPORT_ABBANDONATO);
                LoggerGC.ScriviErrore("Scaricamento DeFi abbandonato: connessione assente, "
                        + RigheDaScrivere.size() + " movimenti NON scritti");
            }
            return new Esito(true, 0, Mappa_Wallet_Dati, 0, 0, 0);
        }
        //Token truffa certi marcati SCAM prima della scrittura: i nomi delle righe sono già aggiornati
        marcati.addAll(TokenTruffa.MarcaAllImportazione(RighePerTruffe, MappaCryptoWallet.values()));
        List<String> IDScritti = new ArrayList<>();
        int cauzioni = 0;
        int staking = 0;
        int rebasing = 0;
        for (String[] st : RigheDaScrivere) {
            Principale.Funzione_AggiornaMappaWallets(st);//questo aggiorna la tabella wallet
            //deve essere aggiornata perchè serve per sistemare poi le giacenze dei cronos

            //Questo serve a fare in modo che se per qualche motivo trovo qualche movimento con lo stesso id lo aggiorno affinchè diventi univoco
            //prima di inserire il tutto enlla mappa
            st[0] = MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, st[0]);

            //Timbro qui il documento di origine perché questa strada NON passa dal punto di
            //strozzatura Importazioni.ScriviListaSuMappaCrypto, dove lo fanno tutte le altre
            if (IdDocumentoDefi > 0 && st.length > 41 && DocumentiFonte.IdDaCampo41(st[41]) <= 0) st[41] = DocumentiFonte.ConOrigine(st[41], String.valueOf(IdDocumentoDefi));

            Importazioni.InserisciMovimentosuMappaCryptoWallet(st[0], st);
            IDScritti.add(st[0]);
            i++;

            //Questa parte serve per memorizzare in una mappa tutti i wallet che hanno avuto aggiornamenti con questa funzione
            //in questo modo posso poi andare a cercare le giacenze di fine importazione per quanbto riguarda il token di riferimento
            //ad es. eth per base, o bnb per la binance smart chain
            //Salto la cronoschain perchè quella viene gestita a parte
            String WalletRete = st[3];
            String Wallet = st[3].split("\\(")[0].trim();
            String ReteW = st[34];
            String Dati[] = new String[]{Wallet, ReteW};
            //X Layer non ha un explorer da cui leggere il saldo di OKB (vedi Trans_XLayer); le reti con
            //importatore proprio confrontano da sole i saldi alla prima importazione (Reti.IMPORT_NATIVI)
            //Neanche i conti ether.fi Cash: il saldo non sta nel wallet ma nel collaterale (Trans_EtherFi.VerificaSaldi)
            if (!ReteW.equals("CRO") && !ReteW.equals(Trans_XLayer.RETE) && !Reti.IMPORT_NATIVI.contains(ReteW)
                    && !(ReteW.equals(Trans_EtherFi.RETE) && Trans_EtherFi.isRegistrato(Wallet))
                    //Il TradingSafe e' un contratto che non muove la moneta della rete nei log: nessuna rettifica di ETH
                    && !(ReteW.equals(Trans_EtherFi.RETE_TRADING_SAFE) && Trans_EtherFi.isTradingSafeRegistrato(Wallet))) Mappa_Wallet_Dati.put(WalletRete, Dati);
        }

        //Token di debito AAVE (mint e burn) a valore zero: classificati gia' all'importazione (decisione dell'utente del 03/12/2026),
        //non piu' solo da Assegnazione Automatica. Non classificati, con "considera i movimenti non classificati", un burn
        //prezzato diventava un cashout con una plusvalenza che non esiste
        if (i > 0) {
            //Ordine delle gambe delle transazioni con l'NFT di una posizione (apertura come scambio dei token contro l'NFT): E-Money o
            //stablecoin ultimi in entrata e primi in uscita. Solo sulle righe appena scritte, mai sul pregresso (PosizioniLiquidita.OrdinaGambe)
            int Riordinate = PosizioniLiquidita.OrdinaGambe(MappaCryptoWallet, IDScritti);
            if (Riordinate > 0) System.out.println("Posizioni di liquidità: righe riordinate all'importazione: " + Riordinate);
            int debito = Principale_DepositiPrelievi.SistemaTokenDiDebitoAave(IDScritti, MappaCryptoWallet);
            if (debito > 0) System.out.println("Token di debito AAVE classificati all'importazione: " + debito);
            //Giro AAVE v3 (prestiti al valore del token di debito, interessi degli aToken): prima gli interessi dagli eventi sul
            //nodo, poi la classificazione per transazione (AaveAutomatico, decisioni dell'utente del 03/12/2026)
            AaveInteressi.Leggi(IDScritti, MappaCryptoWallet, IdDocumentoDefi, progress);
            AaveAutomatico.Esito aave = AaveAutomatico.Classifica(IDScritti, MappaCryptoWallet, new Principale_DepositiPrelievi.Esito());
            if (aave.Transazioni > 0) System.out.println("Transazioni AAVE classificate all'importazione: " + aave.Transazioni);
            if (aave.InAnniDichiarati > 0) System.out.println("Transazioni AAVE lasciate perché in anni dichiarati: " + aave.InAnniDichiarati);
            //Commissioni delle posizioni Orca (Solana): divise dal capitale solo nelle transazioni importate adesso, mai sul pregresso
            //(PosizioniLiquidita.ClassificaOrca, decisione dell'utente del 13/12/2026)
            java.util.Set<String> FirmeOrca = new java.util.HashSet<>();
            for (TransazioneDefi t : MappaTransazioniDefi.values()) {
                if (t.RaccoltaCommissioniOrca && t.HashTransazione != null) FirmeOrca.add(t.HashTransazione.trim());
            }
            int Orca = PosizioniLiquidita.ClassificaOrca(IDScritti, MappaCryptoWallet, FirmeOrca);
            if (!FirmeOrca.isEmpty()) System.out.println("Posizioni di liquidità Orca: " + Orca + " transazioni con le commissioni divise dal capitale su "
                    + FirmeOrca.size() + " con una raccolta");
            //Posizioni di liquidità EVM (Uniswap V3 e fork): ritiri, aggiunte e raccolte di commissioni dagli eventi delle ricevute
            //(PosizioniLiquidita, decisioni dell'utente del 06/12/2026)
            java.util.LinkedHashMap<String, java.util.List<String[]>> CandPos = PosizioniLiquidita.Candidate(IDScritti, MappaCryptoWallet);
            if (!CandPos.isEmpty()) {
                PosizioniLiquidita.Esito pos = PosizioniLiquidita.Classifica(CandPos, PosizioniLiquidita.LeggiRicevute(CandPos, progress),
                        MappaCryptoWallet, new Principale_DepositiPrelievi.Esito());
                System.out.println("Posizioni di liquidità: " + pos.Transazioni + " transazioni classificate su " + CandPos.size()
                        + (pos.InAnniDichiarati > 0 ? ", " + pos.InAnniDichiarati + " lasciate perché in anni dichiarati" : ""));
                //Aggiunte senza la liquidità degli eventi: il valore della posizione prima, dalla valutazione automatica o dal costo
                int ValoriPrima = PosizioniLiquidita.CompletaValoriPrima(MappaCryptoWallet);
                if (ValoriPrima > 0) System.out.println("Posizioni di liquidità: valore prima dell'aggiunta scritto in " + ValoriPrima + " transazioni");
            }
            //SOL dell'affitto dei conti delle posizioni Orca: giroconti verso il sottowallet della cauzione e ritorno alla chiusura.
            //Per ultimi: la divisione delle commissioni qui sopra non deve trovare righe in più nella transazione
            //(CauzionePosizioni, decisione dell'utente del 13/12/2026)
            cauzioni = CauzionePosizioni.Scrivi(MappaTransazioniDefi, IDScritti, MappaCryptoWallet, IdDocumentoDefi);
            i += cauzioni;
            //Staking nativo di Solana: giroconti verso il sottowallet dello staking e ritorno, ricompensa al prelievo
            //(StakingSolana, decisioni dell'utente del 13/12/2026)
            staking = StakingSolana.Scrivi(MappaTransazioniDefi, IDScritti, MappaCryptoWallet, IdDocumentoDefi);
            i += staking;
            //Token a saldo variabile (stETH...): l'interesse maturato fino a ogni movimento, letto dal saldo sulla blockchain
            //(RebasingAutomatico, decisioni dell'utente del 13 e 14/12/2026)
            List<String> NuoveRebasing = new ArrayList<>();
            RebasingAutomatico.Esito reb = RebasingAutomatico.Classifica(new ArrayList<>(IDScritti), MappaCryptoWallet, NuoveRebasing, RebasingAutomatico.Nodi);
            for (String a : reb.Avvisi) System.out.println("Token a saldo variabile: " + a);
            if (reb.Rewards + reb.Cali > 0) System.out.println("Token a saldo variabile: " + reb.Rewards + " interessi e " + reb.Cali
                    + " cali scritti" + (reb.InAnniDichiarati > 0 ? ", " + reb.InAnniDichiarati + " lasciati perché in anni dichiarati" : ""));
            IDScritti.addAll(NuoveRebasing);
            rebasing = NuoveRebasing.size();
            i += rebasing;
        }
        //Ricariche e cashback della carta OKX, se fra i movimenti c'e' il suo wallet su X Layer
        if (i > 0) OKX_CartaAbbina.Abbina();
        //Ricariche dei conti ether.fi Cash, col prelievo d'origine (anche da un wallet appena aggiornato)
        if (i > 0) Trans_EtherFi.Abbina();
        //Ricariche e prelievi della carta MiniPay, fra il wallet e la Safe della carta (stessa transazione)
        if (i > 0) Trans_MiniPay.Abbina();
        return new Esito(false, i, Mappa_Wallet_Dati, cauzioni, staking, rebasing);
    }
}
