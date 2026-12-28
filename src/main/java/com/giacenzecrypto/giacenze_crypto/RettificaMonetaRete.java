package com.giacenzecrypto.giacenze_crypto;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Domanda e avviso del confronto fra la giacenza della moneta di rete e il saldo sulla blockchain, dopo l'importazione dei
 * wallet ({@link GUI_GestioneWallets}). Il confronto e le righe li fa {@link Importazioni#DeFi_GiacenzeL1_Sistema}, qui c'è
 * solo che cosa si dice all'utente: per quali reti vale, e quali saldi non si sono letti.
 */
final class RettificaMonetaRete {

    private RettificaMonetaRete() {}

    /**
     * I wallet appena scritti che si possono davvero controllare.
     * @param walletDaRettificare i valori di {@link ScritturaMovimentiDefi.Esito#walletDaRettificare()}: {@code {wallet, rete}}
     */
    static List<String[]> DaControllare(Collection<String[]> walletDaRettificare) {
        return walletDaRettificare.stream().filter(w -> Importazioni.DeFi_GiacenzeL1_SiControlla(w[1])).toList();
    }

    /** La domanda (HTML), con i nomi delle reti di questa importazione. */
    static String Domanda(Collection<String[]> daControllare) {
        return "Vuoi confrontare la giacenza della moneta di rete con il saldo sulla blockchain?<br><br>"
                + "Se nel programma è più alta nasce un movimento di commissione.<br>"
                + "Se è più bassa nasce un deposito a costo zero.<br><br>"
                + "Reti da controllare: " + String.join(", ", PerRete(daControllare).keySet()) + ".<br>"
                + "Il saldo si legge da Etherscan o da Blockscout.";
    }

    /** L'avviso per il messaggio di fine importazione (HTML), vuoto se i saldi si sono letti tutti. */
    static String Avviso(Collection<String[]> nonLetti) {
        if (nonLetti.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("<br><br>Saldo non letto dalla blockchain, giacenza non controllata:");
        PerRete(nonLetti).forEach((rete, quanti) -> sb.append("<br>").append(rete).append(", ").append(quanti).append(" wallet"));
        return sb.append("<br>Lì non è nato nessun movimento di rettifica.<br>In \"Opzioni\", \"Reti e chiavi\" si prova la chiave del servizio.").toString();
    }

    private static Map<String, Integer> PerRete(Collection<String[]> wallet) {
        Map<String, Integer> m = new TreeMap<>();
        for (String[] w : wallet) m.merge(Principale_RetiVista.NomeRete(w[1]), 1, Integer::sum);
        return m;
    }
}
