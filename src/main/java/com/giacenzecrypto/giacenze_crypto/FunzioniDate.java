package com.giacenzecrypto.giacenze_crypto;



import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;

/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

/**
 *
 * @author luca.passelli
 */
public class FunzioniDate {

    /**
     * Formattatori riusati, uno per pattern e per thread.
     * <p>
     * Prima ogni conversione costruiva un nuovo {@link SimpleDateFormat} (più la ricerca del
     * {@link TimeZone}), e queste funzioni sono chiamate <b>una volta per movimento</b> dal motore
     * delle plusvalenze e dal caricamento della tabella: su 101.000 movimenti la sola costruzione
     * dei formattatori pesava più del parsing. Riusarli taglia circa il 70% del costo
     * (vedi {@code Documentazione/Analisi_Performance_Caricamento.md}).
     * <p>
     * <b>Perché {@link ThreadLocal} e non un semplice {@code static final}</b>: {@code SimpleDateFormat}
     * <b>non è thread-safe</b> e queste funzioni sono invocate sia dall'EDT sia dai thread di import
     * e di ricalcolo. Un'istanza condivisa produrrebbe date sbagliate in modo intermittente e non
     * riproducibile — molto peggio del costo che elimina.
     * <p>
     * Tutti fissano <b>Europe/Rome</b>, come faceva il codice sostituito.
     */
    private static final ThreadLocal<SimpleDateFormat> SDF_DATA = formattatoreRoma("yyyy-MM-dd");
    private static final ThreadLocal<SimpleDateFormat> SDF_DATA_MINUTO = formattatoreRoma("yyyy-MM-dd HH:mm");
    private static final ThreadLocal<SimpleDateFormat> SDF_DATA_SECONDO = formattatoreRoma("yyyy-MM-dd HH:mm:ss");
    private static final ThreadLocal<SimpleDateFormat> SDF_DATA_ORA = formattatoreRoma("yyyy-MM-dd HH");
    private static final ThreadLocal<SimpleDateFormat> SDF_DATA_ID = formattatoreRoma("yyyyMMddHHmmss");
    private static final ThreadLocal<SimpleDateFormat> SDF_DATA_ORA_INT = formattatoreRoma("yyyyMMddHH");

    

    

    /**
     * @param Data1 data/ora in millisecondi epoch
     * @return l'ora di calendario di {@code Data1} come {@code yyyyMMddHH}, fuso Europe/Rome
     *         (è un {@code long} e non un {@code int} come {@link #GiornoIntGG}: dieci cifre
     *         sforano l'intero a 32 bit già dal 2147-11-08, ma soprattutto ogni data del 2000 in poi
     *         supera {@code Integer.MAX_VALUE})
     */
    public static long OraIntYYYYMMDDHH(long Data1) {
        return Long.parseLong(SDF_DATA_ORA_INT.get().format(new Date(Data1)));
    }

    /**
     * @param Data1 data/ora in millisecondi epoch
     * @return i millisecondi epoch dell'inizio dell'ora (Europe/Rome) che contiene {@code Data1}
     */
    public static long InizioOraRoma(long Data1) {
        SimpleDateFormat f = SDF_DATA_ORA.get();
        try {
            return f.parse(f.format(new Date(Data1))).getTime();
        } catch (ParseException ex) {
            //format e parse usano lo stesso pattern: non dovrebbe mai accadere
            return Data1;
        }
    }

    /**
     * Crea il contenitore per thread di un {@link SimpleDateFormat} sul fuso Europe/Rome.
     * @param pattern pattern di formattazione/parsing
     * @return il formattatore, uno per thread
     */
    private static ThreadLocal<SimpleDateFormat> formattatoreRoma(String pattern) {
        return ThreadLocal.withInitial(() -> {
            SimpleDateFormat f = new SimpleDateFormat(pattern);
            f.setTimeZone(TimeZone.getTimeZone("Europe/Rome"));
            return f;
        });
    }

        /**
         * @param Data1 data/ora in millisecondi epoch
         * @return la data formattata come {@code yyyy-MM-dd}, nel fuso orario Europe/Rome
         */
        public static String ConvertiDatadaLong(long Data1) {

  
            SimpleDateFormat f = SDF_DATA.get();
            Date d = new Date(Data1);
            //d=f.format(d);
            String m1=f.format(d);
            
            //System.out.println((m1-m2)/1000/3600/24);// questa è la differenza in giorni

        return m1;
    } 
    
        /**
         * @param Data1 data/ora in millisecondi epoch
         * @return la data/ora formattata come {@code yyyy-MM-dd HH:mm:ss}, nel fuso orario Europe/Rome
         */
        public static String ConvertiDatadaLongAlSecondo(long Data1) {

  
            SimpleDateFormat f = SDF_DATA_SECONDO.get();
            Date d = new Date(Data1);
            //d=f.format(d);
            String m1=f.format(d);
            
            //System.out.println((m1-m2)/1000/3600/24);// questa è la differenza in giorni

        return m1;
    } 
        
        
    
            /**
             * Calcola la differenza in giorni interi tra due date (solo la parte data, l'eventuale ora viene ignorata).
             * @param DataInizio data iniziale, formato {@code yyyy-MM-dd} (con eventuale ora aggiuntiva, ignorata)
             * @param DataFine data finale, formato {@code yyyy-MM-dd} (con eventuale ora aggiuntiva, ignorata)
             * @return il numero di giorni tra {@code DataInizio} e {@code DataFine}
             */
            public static int DifferenzaDate(String DataInizio,String DataFine)   {
                //Il Formato della data deve essere es. 2023-02-15
                //System.out.println(DataInizio);
                //System.out.println(DataFine);
                BigDecimal DataInizioBigD=new BigDecimal(ConvertiDatainLong(DataInizio.split(" ")[0]));
                BigDecimal DataFineBigD=new BigDecimal(ConvertiDatainLong(DataFine.split(" ")[0]));
                String DiffData = (DataFineBigD.subtract(DataInizioBigD)).divide(new BigDecimal(86400000),0,RoundingMode.HALF_UP).toPlainString();
                //System.out.println(DiffData);
                //System.out.println("--------");
                return Integer.parseInt(DiffData);
 }  
    
        /**
         * @param Data1 data/ora in millisecondi epoch
         * @return la data/ora formattata come {@code yyyy-MM-dd HH} (precisione oraria), nel fuso orario Europe/Rome
         */
        public static String ConvertiDatadaLongallOra(long Data1) {

  
            SimpleDateFormat f = SDF_DATA_ORA.get();
            Date d = new Date(Data1);
            //d=f.format(d);
            String m1=f.format(d);
            
            //System.out.println((m1-m2)/1000/3600/24);// questa è la differenza in giorni

        return m1;
    } 
             
        /**
         * @param Data1 data di riferimento, formato {@code yyyy-MM-dd}
         * @return la data del giorno precedente, formato {@code yyyy-MM-dd}, oppure {@code ""} se {@code Data1} non è parsabile
         */
        public static String GiornoMenoUno(String Data1) {
        String giorno="";
        try {
            SimpleDateFormat f = SDF_DATA_MINUTO.get();
            Date d = f.parse(Data1+" 00:00");
            long m1 = d.getTime();
            long giornomenouno=m1-86400000;
            SimpleDateFormat f2 = SDF_DATA.get();
            Date d1 = new Date(giornomenouno);
            giorno=f2.format(d1);
        } catch (ParseException ex) {
            Logger.getLogger(Principale.class.getName()).log(Level.SEVERE, null, ex);
        }
        return giorno;
    }
        
            /**
             * @param Data1 data, formato {@code yyyy-MM-dd}
             * @return i millisecondi epoch (mezzanotte, fuso orario Europe/Rome) corrispondenti, oppure {@code 0} se {@code Data1} non è parsabile (errore loggato)
             */
            public static long ConvertiDatainLong(String Data1) {
           long m1=0;
        try {
            SimpleDateFormat f = SDF_DATA.get();
            Date d = f.parse(Data1);
            m1 = d.getTime();
            
            //System.out.println((m1-m2)/1000/3600/24);// questa è la differenza in giorni
        } catch (ParseException ex) {
           // Logger.getLogger(CDC_Grafica.class.getName()).log(Level.SEVERE, null, ex);
            //System.out.println(Data1+" non è una data");
            LoggerGC.ScriviErrore(Data1+" non è una data valida");
        }
        return m1;
    } 
     
        /**
         * @param Data1 data/ora, formato {@code yyyy-MM-dd HH:mm}
         * @return i millisecondi epoch (fuso orario Europe/Rome) corrispondenti, oppure {@code 0} se {@code Data1} non è parsabile (errore loggato)
         */
        public static long ConvertiDatainLongMinuto(String Data1) {
           long m1=0;
        try {
            SimpleDateFormat f = SDF_DATA_MINUTO.get();
            Date d = f.parse(Data1);
            m1 = d.getTime();
            
            //System.out.println((m1-m2)/1000/3600/24);// questa è la differenza in giorni
        } catch (ParseException ex) {
           // Logger.getLogger(CDC_Grafica.class.getName()).log(Level.SEVERE, null, ex);
            //System.out.println(Data1+" non è una data");
            LoggerGC.ScriviErrore(Data1+" non è una data valida");
        }
        return m1;
    } 
        
    /**
     * La data e l'ora di un movimento <b>al secondo</b>, solo per la visualizzazione: il campo {@code [1]} resta al
     * minuto ({@code yyyy-MM-dd HH:mm}) e i secondi si leggono dall'ID, che li ha sempre ({@code yyyyMMddHHmmss_...}) ed e'
     * la chiave con cui i movimenti sono ordinati. Non si usa {@code [29]}: e' vuoto nelle righe generate e in alcune e'
     * rimasto indietro rispetto all'ID.
     *
     * <p>I secondi dell'ID si usano solo se sono veri: 14 cifre, secondi 00-59 e minuto uguale a quello di {@code [1]}.
     * Le rettifiche di giacenza di una versione vecchia hanno nell'ID secondi {@code 99} e {@code 60}, che servivano a
     * ordinarle e non sono un orario: per quelle righe (e per ogni ID che non ha la forma attesa) si restituisce la
     * data al minuto, senza inventare un {@code :00}. Nessun parsing di date, solo confronti su stringhe.
     *
     * @param id campo {@code [0]} del movimento
     * @param dataMinuto campo {@code [1]} del movimento, {@code yyyy-MM-dd HH:mm}
     * @return {@code yyyy-MM-dd HH:mm:ss}, oppure {@code dataMinuto} cosi' com'e' se i secondi dell'ID non sono attendibili
     * ({@code ""} se {@code dataMinuto} e' {@code null})
     */
    public static String DataOraAlSecondo(String id, String dataMinuto) {
        if (dataMinuto == null) {
            return "";
        }
        if (id == null || id.length() < 14 || dataMinuto.length() != 16) {
            return dataMinuto;
        }
        for (int i = 0; i < 14; i++) {
            char c = id.charAt(i);
            if (c < '0' || c > '9') {
                return dataMinuto;
            }
        }
        int secondi = (id.charAt(12) - '0') * 10 + (id.charAt(13) - '0');
        if (secondi > 59) {
            return dataMinuto;
        }
        //yyyyMMddHHmm dell'ID contro yyyy-MM-dd HH:mm di [1]
        if (!id.regionMatches(0, dataMinuto, 0, 4) || !id.regionMatches(4, dataMinuto, 5, 2)
                || !id.regionMatches(6, dataMinuto, 8, 2) || !id.regionMatches(8, dataMinuto, 11, 2)
                || !id.regionMatches(10, dataMinuto, 14, 2)) {
            return dataMinuto;
        }
        return dataMinuto + ":" + id.substring(12, 14);
    }

    /** Estensioni di file: una data nel nome di un file si lascia com'è, perché il file si cerca con quel nome. */
    private static final String ESTENSIONE = "(?:csv|tsv|txt|xlsx?|ods|pdf|zip|gz|json|ndjson|log|db|html?|jpe?g|png)\\b";

    /**
     * Una data ISO in un testo, oppure un pezzo fra virgolette (che si salta intero: è il nome di un file, una nota o quello che ha
     * scritto l'utente). Non è una data quella attaccata ad altro ({@code urn:nir:stato:legge:2022-12-29}, {@code 2026_RT_2026-12-23},
     * {@code 2025-01-01/2025-12-31}, {@code 2026-12-23T10:00}) né quella seguita, nella stessa frase, dall'estensione di un file.
     * <p>La ricerca dell'estensione va avanti con quantificatori possessivi ({@code ++}, {@code *+}): con {@code *?} Java scende di un livello
     * per ogni carattere, e un testo di qualche migliaio di caratteri senza punteggiatura dopo la data finiva in {@code StackOverflowError}.
     */
    private static final java.util.regex.Pattern DATE_NEL_TESTO = java.util.regex.Pattern.compile(
            "\"[^\"\\n]*\"|«[^»\\n]*»"
            + "|(?<![\\w\\-/.:=#])(\\d{4})-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])(?![\\w\\-/]|\\.\\w)"
            + "(?!(?:[^\\n<>,;:.()\"«»]++|\\(\\d+\\)|\\.(?=\\w)(?!" + ESTENSIONE + "))*+\\." + ESTENSIONE + ")");

    /**
     * Un testo con le date come si mostrano a video: {@code 2026-12-23 14:02:31} diventa {@code 23/12/2026 14:02:31}, anche in mezzo a
     * una frase ({@code Aperta il 2026-12-23}).
     * <p><b>Solo per mostrare, mai dove il testo nasce</b>: nei model delle tabelle, nei movimenti e nei file le date restano ISO, perché
     * si ordinano e si confrontano come testo, e lo stesso vale per opzioni e avvisi dei quadri, che si confrontano con le dichiarazioni
     * già archiviate. Tabelle ({@link Tabelle}), dialoghi ({@link AppDialog}) e avanzamenti ({@link Download}) la chiamano già da soli.
     *
     * @param testo testo semplice o HTML
     * @return il testo da mostrare, lo stesso oggetto se non contiene date
     */
    public static String DataItaliana(String testo) {
        //Chiamata a ogni cella disegnata: quasi tutte si scartano qui, senza espressione regolare
        if (testo == null || !ForseUnaData(testo)) return testo;
        java.util.regex.Matcher m = DATE_NEL_TESTO.matcher(testo);
        StringBuilder sb = null;
        while (m.find()) {
            if (m.group(1) == null) continue;
            if (sb == null) sb = new StringBuilder(testo.length());
            m.appendReplacement(sb, "$3/$2/$1");
        }
        return sb == null ? testo : m.appendTail(sb).toString();
    }

    /** C'è un {@code ....-..-..}: due trattini a tre caratteri l'uno dall'altro, con il posto per anno e giorno. */
    private static boolean ForseUnaData(String testo) {
        for (int i = testo.indexOf('-', 4); i >= 0 && i + 5 < testo.length(); i = testo.indexOf('-', i + 1)) {
            if (testo.charAt(i + 3) == '-' && Character.isDigit(testo.charAt(i - 1))) return true;
        }
        return false;
    }

    /** Una data scritta a mano con l'anno davanti, con o senza ora. */
    private static final java.util.regex.Pattern DIGITATA_ISO = java.util.regex.Pattern.compile(
            "(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[ T]+(\\d{1,2})[:.](\\d{2})(?::\\d{2})?)?");

    /** Una data scritta a mano all'italiana, con l'anno di quattro o di due cifre, con o senza ora. */
    private static final java.util.regex.Pattern DIGITATA_ITALIANA = java.util.regex.Pattern.compile(
            "(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4}|\\d{2})(?: +(\\d{1,2})[:.](\\d{2})(?::\\d{2})?)?");

    /**
     * Legge una data scritta dall'utente, l'unico punto dove si decide quali forme si accettano: {@code gg/mm/aaaa} (anche con il
     * punto o il trattino), la stessa con l'anno di due cifre ({@code 01/02/25} è il 2025, mai l'anno 25) e {@code aaaa-mm-gg}.
     * Dopo la data può esserci l'ora ({@code hh:mm}, anche {@code hh.mm}), i secondi si ignorano.
     *
     * @param testo il testo scritto
     * @return il giorno e l'ora (mezzanotte se l'ora manca), {@code null} se non è una data esistente ({@code 30/02/2024} non diventa
     *         un'altra data) o se l'anno è prima del 1900
     */
    public static LocalDateTime DataDigitata(String testo) {
        if (testo == null) return null;
        String s = testo.trim();
        String anno, mese, giorno;
        java.util.regex.Matcher m = DIGITATA_ISO.matcher(s);
        if (m.matches()) {
            anno = m.group(1);
            mese = m.group(2);
            giorno = m.group(3);
        } else {
            m = DIGITATA_ITALIANA.matcher(s);
            if (!m.matches()) return null;
            giorno = m.group(1);
            mese = m.group(2);
            anno = m.group(3).length() == 2 ? "20" + m.group(3) : m.group(3);
        }
        try {
            LocalDateTime d = LocalDateTime.of(Integer.parseInt(anno), Integer.parseInt(mese), Integer.parseInt(giorno),
                    m.group(4) == null ? 0 : Integer.parseInt(m.group(4)), m.group(5) == null ? 0 : Integer.parseInt(m.group(5)));
            return d.getYear() < 1900 ? null : d;
        } catch (java.time.DateTimeException ex) {
            return null;
        }
    }

    /**
     * Come {@link #DataDigitata(String)} per i campi che vogliono solo il giorno.
     *
     * @param testo il testo scritto
     * @return il giorno {@code yyyy-MM-dd}, come si conserva nei dati, stringa vuota se non è un giorno valido o se c'è anche l'ora
     */
    public static String GiornoDigitato(String testo) {
        LocalDateTime d = testo == null || testo.contains(":") || testo.trim().contains(" ") ? null : DataDigitata(testo);
        return d == null ? "" : d.toLocalDate().toString();
    }

    /** @see #DataOraAlSecondo(String, String) */
    public static String DataOraAlSecondo(String[] v) {
        return v == null || v.length < 2 ? "" : DataOraAlSecondo(v[0], v[1]);
    }

    /**
     * Converte una data/ora al secondo in millisecondi epoch (fuso orario Europe/Rome), normalizzando anche
     * anni a 2 cifre (es. {@code "25-..."} → {@code "2025-..."}) e gestendo automaticamente le ore inesistenti
     * per effetto del cambio ora legale/solare (spostate in avanti).
     * @param Data1 data/ora, formato {@code yyyy-MM-dd HH:mm:ss} (o {@code yy-MM-dd HH:mm:ss})
     * @return i millisecondi epoch corrispondenti, oppure {@code 0} se {@code Data1} non è parsabile
     */
    public static long ConvertiDatainLongSecondo(String Data1) {
    try {
        String dataDaParsare = Data1;
        if (Data1 != null && Data1.length() > 2 && Data1.charAt(2) == '-') {
            dataDaParsare = "20" + Data1;
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        ZoneId rome = ZoneId.of("Europe/Rome");

        LocalDateTime ldt = LocalDateTime.parse(dataDaParsare, fmt);

        // In caso di ora "inesistente" (gap DST), sposta in avanti automaticamente
        ZonedDateTime zdt = ldt.atZone(rome);

        return zdt.toInstant().toEpochMilli();
    } catch (Exception ex) {
       //System.out.println(ex.toString());
       //ritorna 0 in caso di data non valida
        return 0;
    }
}
        
    //l'offset indica il fuso orario rispetto a UTC es. offset 1 indica che sto utilizzando UTC+1 come fuso    
    /**
     * Converte una data/ora al secondo in millisecondi epoch, applicando un fuso orario UTC con offset esplicito
     * (invece del fuso Europe/Rome usato dagli altri metodi di conversione), normalizzando anche anni a 2 cifre.
     * @param Data1 data/ora, formato {@code yyyy-MM-dd HH:mm:ss} (o {@code yy-MM-dd HH:mm:ss})
     * @param offset offset del fuso rispetto a UTC in ore (es. {@code 1} per UTC+1)
     * @return i millisecondi epoch corrispondenti
     */
    public static long ConvertiDatainLongSecondoUTC2(String Data1,int offset) {
            // Rimuove il suffisso " UTC+2"
       DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

       String dataDaParsare = Data1;
       
       if (Data1 != null && Data1.length() > 2 && Data1.charAt(2) == '-') {
            dataDaParsare = "20" + Data1;
        }
       //System.out.println(dataDaParsare);
        // Parsa la data e applica l'offset UTC+2
        LocalDateTime ldt = LocalDateTime.parse(dataDaParsare, FORMATTER);

        return ldt.toEpochSecond(ZoneOffset.ofHours(offset))*1000;
    } 
        
    /**
     * @param Data1 timestamp nel formato usato come prefisso degli ID movimento, {@code yyyyMMddHHmmss}
     * @return i millisecondi epoch (fuso orario Europe/Rome) corrispondenti, oppure {@code 0} se {@code Data1} non è parsabile (errore loggato)
     */
    public static long ConvertiDataIDinLong(String Data1) {
           long m1=0;
        try {
            SimpleDateFormat f = SDF_DATA_ID.get();
            Date d = f.parse(Data1);
            m1 = d.getTime();
            
            //System.out.println((m1-m2)/1000/3600/24);// questa è la differenza in giorni
        } catch (ParseException ex) {
           // Logger.getLogger(CDC_Grafica.class.getName()).log(Level.SEVERE, null, ex);
            //System.out.println(Data1+" non è una data");
            LoggerGC.ScriviErrore(Data1+" non è una data valida");
           // return 0;
        }
        return m1;
    }

        /**
         * Inverso di {@link #ConvertiDataIDinLong(String)}.
         * @param Millis millisecondi epoch
         * @return {@code Millis} formattato come prefisso di ID movimento ({@code yyyyMMddHHmmss}, fuso Europe/Rome)
         */
        public static String FormattaDataID(long Millis) {
            return SDF_DATA_ID.get().format(new Date(Millis));
        }


        /**
         * @param isoDate data/ora in formato ISO 8601 (es. {@code "2024-07-22T01:53:29.000Z"})
         * @return i millisecondi epoch corrispondenti, oppure {@code 0L} se {@code isoDate} è {@code null}/vuota o non parsabile
         */
        public static long ConvertiISO8601toMillis(String isoDate) {
    if (isoDate == null || isoDate.isEmpty()) {
        return 0L;
    }

    try {
        // Parsing ISO 8601 (es: "2024-07-22T01:53:29.000Z")
        Instant instant = Instant.parse(isoDate);
        return instant.toEpochMilli();

    } catch (Exception e) {
      //  LoggerGC.ScriviErrore(isoDate+" non è una data valida");
        e.printStackTrace();
        return 0L;
    }
}
        
        /**
         * Converte una data/ora espressa in UTC (in uno dei formati con ora a una/due cifre, con o senza
         * millisecondi) nel fuso orario Europe/Rome, restituendola nel formato standard interno {@code yyyy-MM-dd HH:mm:ss}.
         * @param Data data/ora in UTC da convertire
         * @return la data/ora convertita, oppure {@code null} se non corrisponde a nessuno dei formati supportati
         */
        public static String Formatta_Data_UTC(String Data) {

            //come prima cosa controllo che l'ora abbia effettivamente 2 caratteri per quanto riguarda le ore
            //può capitare infatti che l'ra sia 9:36:11 al posto di 09:36:11
            // Elenco di formati possibili
            String[] FormatiPossibili = {
            "yyyy-MM-dd HH:mm:ss",  // Formato con ora a una cifra
            "yyyy-MM-dd H:mm:ss" , // Formato con ora a due cifre
            "yyyy-MM-dd H:mm:ss.SSS"  // Formato con i millisecondi
            };
            LocalDateTime localDateTime = null;

        // Prova ciascun formato fino a trovare quello giusto
        for (String format : FormatiPossibili) {
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern(format);
                localDateTime = LocalDateTime.parse(Data, formatter);
                break; // Se il parsing riesce, esci dal ciclo
            } catch (DateTimeParseException e) {
                // Ignora e prova il prossimo formato
            }
        }
        if (localDateTime != null) {
            DateTimeFormatter formatterOutput = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return localDateTime
            .atOffset(ZoneOffset.UTC)
            .atZoneSameInstant(ZoneId.of("Europe/Rome"))
            .format(formatterOutput);
        }else return null;
        
    }    
        
    /**
     * Converte una data nel formato specifico usato dal Binance Tax Report (es. {@code "2023-01-01-01:00:00"},
     * fuso orario CET) in millisecondi epoch.
     * @param Data data nel formato Binance Tax Report ({@code yyyy-MM-dd-HH:mm:ss})
     * @return i millisecondi epoch corrispondenti, oppure {@code 0} se {@code Data} non è nel formato atteso
     */
    public static long ConvertiDataBinanceTaxReportinLong(String Data) {
        //La data di Binance Tax Report è in questo formato 2023-01-01-01:00:00
        //ed è in orario CET, devo convertirla nel formato standard ovvero 2023-01-01 01:00:00
        //in più devo fare in modo che l'orario ia quello di Roma quindi deve comprendere anche il duso orario
        try {
        Data=Data + " CET";
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH:mm:ss z", Locale.ENGLISH);

        ZonedDateTime zonedDateTime = ZonedDateTime.parse(Data, formatter);

        // Ottieni il timestamp (UTC)
        long unixTimestamp = zonedDateTime.toInstant().getEpochSecond()*1000;
        return unixTimestamp;
        }catch (Exception ex) {
            //ritorna 0 se il formato della data è errato
            return 0;
        }
    }    
            
        /**
         * Converte una data nel formato di export di CoinTracking ({@code dd.MM.yyyy HH:mm[:ss]}) nel formato
         * standard interno {@code yyyy-MM-dd HH:mm:ss}. Se {@code Data} contiene già più di 2 gruppi separati
         * da {@code :} e nessun punto (già nel formato con secondi, non CoinTracking), viene restituita invariata.
         * @param Data data nel formato CoinTracking (o già normalizzata)
         * @return la data convertita, oppure {@code ""} se {@code Data} non è nel formato atteso
         */
        public static String Formatta_Data_CoinTracking(String Data) {

        if (Data.split(":").length>2&&!Data.contains(".")) return Data;
            String DataFormattata="";
            try {
            SimpleDateFormat originale = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss");
            Date d;
            if (Data.split(":").length<3){//Quindi se gli mancano i secondi
                d = originale.parse(Data+":00");
            }else d=originale.parse(Data);
            originale.applyPattern("yyyy-MM-dd HH:mm:ss");
            DataFormattata = originale.format(d);
        } catch (ParseException ex) {
           // LoggerGC.ScriviErrore(ex);
          //  Logger.getLogger(CDC_Grafica.class.getName()).log(Level.SEVERE, null, ex);
            return DataFormattata;
        }
           // System.out.println(newDateString);
            return DataFormattata;
    }
        
        
}
