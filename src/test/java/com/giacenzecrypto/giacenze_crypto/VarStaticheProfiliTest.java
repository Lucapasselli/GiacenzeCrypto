package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Le due radici di {@link VarStatiche} (profili utente): la cartella comune e quella del profilo.
 *
 * <p>Il primo test è il patto con chi non usa i profili: con il profilo predefinito ogni percorso è esattamente quello
 * che era prima delle due radici, scritto per intero. Il secondo dice per ogni percorso in quale delle due cartelle
 * sta quando il profilo è un altro, secondo la tabella 2.3 di {@code Analisi_Profili_Utenti.md}.
 */
class VarStaticheProfiliTest {

    private String comunePrima;
    private String profiloPrima;

    @BeforeEach
    void salva() {
        comunePrima = VarStatiche.getCartellaComune();
        profiloPrima = VarStatiche.getCartellaProfilo();
    }

    @AfterEach
    void ripristina() {
        VarStatiche.setWorkingDirectory(comunePrima);
        VarStatiche.setCartellaProfilo(profiloPrima);
    }

    @Test
    void profiloPredefinito_percorsiIdenticiAPrima() {
        String w = "/dati/GiacenzeCrypto/";
        VarStatiche.setWorkingDirectory(w);

        assertEquals(w, VarStatiche.getCartellaComune());
        assertEquals(w, VarStatiche.getCartellaProfilo());
        assertEquals("jdbc:h2:" + w + "database", VarStatiche.getDBPrincipale());
        assertEquals("jdbc:h2:" + w + "personale", VarStatiche.getDBPersonale());
        assertEquals("jdbc:h2:" + w + "prezzi", VarStatiche.getDBPrezzi());
        assertEquals(w + "cambioUSDEUR.db", VarStatiche.getFileUSDEUR());
        assertEquals(w + "crypto.com.fiatwallet.db", VarStatiche.getFile_CDCFiatWallet());
        assertEquals(w + "crypto.com.cardwallet.db", VarStatiche.getFile_CDCCardWallet());
        assertEquals(w + "crypto.com.dati.db", VarStatiche.getFile_CDCDatiDB());
        assertEquals(w + "movimenti.crypto.db", VarStatiche.getFile_CryptoWallet());
        assertEquals(w + "avvio.tempi.db", VarStatiche.getFile_TempiAvvio());
        assertEquals(w + "crypto.com.fiatwallet.tipimovimentiPers.db", VarStatiche.getFile_CDCFiatWallet_FileTipiMovimentiPers());
        assertEquals(w + "Temporanei/", VarStatiche.getCartella_Temporanei());
        assertEquals(w + "Backup/", VarStatiche.getCartella_Backup());
        assertEquals(w + "ArchivioBackup/", VarStatiche.getCartella_ArchivioBackup());
        assertEquals(w + "ImportConfig/", VarStatiche.getCartella_ImportConfig());
        assertEquals(w + "config/import/", VarStatiche.getCartella_ConfigImport());
        assertEquals(w + "config/community/", VarStatiche.getCartella_ConfigCommunity());
        assertEquals(w + "config/importmappe/", VarStatiche.getCartella_ConfigImportMappe());
        assertEquals(w + "config/varie/", VarStatiche.getCartella_ConfigVarie());
        assertEquals(w + "config/loghi/", VarStatiche.getCartella_ConfigLoghi());
        assertEquals(w + "DocumentiFonte/", VarStatiche.getCartella_DocumentiFonte());
        assertEquals(w + "Dichiarazioni/", VarStatiche.getCartella_Dichiarazioni());
        assertEquals(w + "ChatbotIA.json", VarStatiche.getFile_ChatbotIA());
        assertEquals(w + "Normativa/", VarStatiche.getCartella_Normativa());
        for (String f : new String[]{RecuperoDatabase.FILE_PRINCIPALE, RecuperoDatabase.FILE_PERSONALE, RecuperoDatabase.FILE_PREZZI}) {
            assertEquals(w, VarStatiche.getCartellaDatabase(f), f);
        }
    }

    @Test
    void profiloAggiunto_comuneEProfiloSeparati() {
        String c = "/dati/GiacenzeCrypto/";
        String p = c + "Profili/p-20261206-abcd/";
        VarStatiche.setWorkingDirectory(c);
        VarStatiche.setCartellaProfilo(p);

        //in comune: dati di mercato e dell'installazione
        assertEquals("jdbc:h2:" + c + "prezzi", VarStatiche.getDBPrezzi());
        assertEquals(c, VarStatiche.getCartellaDatabase(RecuperoDatabase.FILE_PREZZI));
        assertEquals(c + "ImportConfig/", VarStatiche.getCartella_ImportConfig());
        assertEquals(c + "config/import/", VarStatiche.getCartella_ConfigImport());
        assertEquals(c + "config/community/", VarStatiche.getCartella_ConfigCommunity());
        assertEquals(c + "config/importmappe/", VarStatiche.getCartella_ConfigImportMappe());
        assertEquals(c + "config/varie/", VarStatiche.getCartella_ConfigVarie());
        assertEquals(c + "config/loghi/", VarStatiche.getCartella_ConfigLoghi());
        assertEquals(c + "ChatbotIA.json", VarStatiche.getFile_ChatbotIA());
        assertEquals(c + "Normativa/", VarStatiche.getCartella_Normativa());

        //del profilo: dati del contribuente
        assertEquals("jdbc:h2:" + p + "database", VarStatiche.getDBPrincipale());
        assertEquals("jdbc:h2:" + p + "personale", VarStatiche.getDBPersonale());
        assertEquals(p, VarStatiche.getCartellaDatabase(RecuperoDatabase.FILE_PRINCIPALE));
        assertEquals(p, VarStatiche.getCartellaDatabase(RecuperoDatabase.FILE_PERSONALE));
        assertEquals(p + "cambioUSDEUR.db", VarStatiche.getFileUSDEUR());
        assertEquals(p + "crypto.com.fiatwallet.db", VarStatiche.getFile_CDCFiatWallet());
        assertEquals(p + "crypto.com.cardwallet.db", VarStatiche.getFile_CDCCardWallet());
        assertEquals(p + "crypto.com.dati.db", VarStatiche.getFile_CDCDatiDB());
        assertEquals(p + "movimenti.crypto.db", VarStatiche.getFile_CryptoWallet());
        assertEquals(p + "avvio.tempi.db", VarStatiche.getFile_TempiAvvio());
        assertEquals(p + "crypto.com.fiatwallet.tipimovimentiPers.db", VarStatiche.getFile_CDCFiatWallet_FileTipiMovimentiPers());
        assertEquals(p + "Temporanei/", VarStatiche.getCartella_Temporanei());
        assertEquals(p + "Backup/", VarStatiche.getCartella_Backup());
        assertEquals(p + "ArchivioBackup/", VarStatiche.getCartella_ArchivioBackup());
        assertEquals(p + "DocumentiFonte/", VarStatiche.getCartella_DocumentiFonte());
        assertEquals(p + "Dichiarazioni/", VarStatiche.getCartella_Dichiarazioni());
    }
}
