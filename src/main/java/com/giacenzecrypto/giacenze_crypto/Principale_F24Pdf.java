package com.giacenzecrypto.giacenze_crypto;

import com.lowagie.text.DocumentException;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfStamper;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Il modello F24 ordinario compilato con i righi della scheda «Versamenti» ({@link Principale_Versamenti}), stampato sopra il
 * modulo ufficiale dell'Agenzia delle entrate.
 *
 * <p>Il modulo è {@code Immagini/F24_Ordinario.pdf}, scaricato così com'è dalla pagina «F24, modello e istruzioni» del sito
 * dell'Agenzia ({@link #URL_MODULO}): tre pagine A4 identiche per posizione, una per ogni copia. Se la sua impronta non è
 * {@link #SHA256_MODULO} non si scrive niente, perché le coordinate sono misurate su quel file. Si legge con i byte e non dal
 * percorso, così il file non resta bloccato su Windows.
 *
 * <p>Sul modulo si stampa <b>solo</b> quello che il modulo prevede: codice fiscale, cognome e nome, dati anagrafici e domicilio fiscale
 * del profilo, i righi della sezione Erario
 * (codice tributo, rateazione, anno di riferimento, importo a debito), il totale e il saldo. Niente scritte, filigrane o note:
 * una banca può rifiutare una delega che non sembri quella standard. Crediti e spazi della banca restano vuoti, la maggiorazione
 * dello 0,40% è sommata nel rigo del tributo. Il codice fiscale e il nome non vanno mai nei metadati del PDF né nel log.
 *
 * <p>Nello stile delle estrazioni recenti: metodi {@code static}, nessun campo Swing, nessun riferimento a {@link Principale}.
 */
public final class Principale_F24Pdf {

    private Principale_F24Pdf() {
    }

    /** Il nome del modulo nella cartella {@code Immagini/}. */
    public static final String FILE_MODULO = "F24_Ordinario.pdf";
    /** La pagina del sito dell'Agenzia da cui arriva il modulo, scaricato il 17/12/2026. */
    public static final String URL_MODULO = "https://www.agenziaentrate.gov.it/portale/documents/20143/250689/Modello+di+versamento+unificato+-+F24+Ordinario_i+Modello+F24+%282%29.pdf/b773b043-a490-82de-550a-eda75246efa0";
    /** L'impronta del modulo, uguale a quella del file scaricato dal sito. */
    public static final String SHA256_MODULO = "a5429ca42c7330fdd514a4143734342b1e29dbe66edb27185e3be36a6d51712a";
    /** Sotto questo corpo un campo non si legge più: meglio non stampare il modello. */
    private static final float CORPO_MINIMO = 6;
    /** Righi della sezione Erario del modulo. */
    static final int RIGHI_MASSIMI = 6;

    /**
     * I dati del contribuente che si stampano: tutti facoltativi, quello che manca resta in bianco da scrivere a mano. Oltre a codice
     * fiscale, cognome e nome, i dati anagrafici e il domicilio fiscale che il modello chiede ({@link ProfiliUtente.DatiAnagrafici}).
     */
    public record Contribuente(String codiceFiscale, String cognome, String nome, java.time.LocalDate nascita, String sesso,
            String comuneNascita, String provinciaNascita, String comuneDomicilio, String provinciaDomicilio, String indirizzo) {

        public Contribuente {
            codiceFiscale = codiceFiscale == null ? "" : codiceFiscale.trim().toUpperCase(java.util.Locale.ROOT);
            cognome = cognome == null ? "" : cognome.trim();
            nome = nome == null ? "" : nome.trim();
            sesso = sesso == null ? "" : sesso.trim().toUpperCase(java.util.Locale.ROOT);
            comuneNascita = comuneNascita == null ? "" : comuneNascita.trim();
            provinciaNascita = provinciaNascita == null ? "" : provinciaNascita.trim().toUpperCase(java.util.Locale.ROOT);
            comuneDomicilio = comuneDomicilio == null ? "" : comuneDomicilio.trim();
            provinciaDomicilio = provinciaDomicilio == null ? "" : provinciaDomicilio.trim().toUpperCase(java.util.Locale.ROOT);
            indirizzo = indirizzo == null ? "" : indirizzo.trim();
        }

        /** Solo codice fiscale, cognome e nome: il resto in bianco. */
        public Contribuente(String codiceFiscale, String cognome, String nome) {
            this(codiceFiscale, cognome, nome, null, "", "", "", "", "", "");
        }

        /** I dati di un profilo ({@link ProfiliUtente.DatiContribuente}), anagrafica compresa. */
        static Contribuente da(ProfiliUtente.DatiContribuente d) {
            ProfiliUtente.DatiAnagrafici a = d.anagrafica();
            return new Contribuente(d.codiceFiscale(), d.cognome(), d.nome(), a.nascita(), a.sesso(), a.comuneNascita(),
                    a.provinciaNascita(), a.comuneDomicilio(), a.provinciaDomicilio(), a.indirizzo());
        }
    }

    /** @return il percorso predefinito del modulo, dentro {@code Immagini/} */
    public static File ModuloPredefinito() {
        return new File(VarStatiche.getPathImmagini() + FILE_MODULO);
    }

    /** @return l'importo con la virgola italiana, il punto per le migliaia e due decimali, per esempio {@code 1.234,50} */
    public static String Euro(BigDecimal importo) {
        java.text.DecimalFormatSymbols simboli = new java.text.DecimalFormatSymbols(java.util.Locale.ITALY);
        java.text.DecimalFormat formato = new java.text.DecimalFormat("#,##0.00", simboli);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato.format(importo);
    }

    private static PdfReader Modulo(File modulo) throws IOException {
        if (modulo == null || !modulo.isFile()) {
            throw new IOException("Il modulo ufficiale F24 non si trova in " + (modulo == null ? FILE_MODULO : modulo.getPath())
                    + ". Va tenuto nella cartella Immagini accanto al programma.");
        }
        byte[] byteModulo = Files.readAllBytes(modulo.toPath());
        try {
            String impronta = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(byteModulo));
            if (!impronta.equals(SHA256_MODULO)) {
                throw new IOException("Il file " + FILE_MODULO + " non è il modulo ufficiale atteso: le posizioni dei campi sono misurate su quello.");
            }
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("Impronta del modulo non calcolabile.", e);
        }
        PdfReader lettore = new PdfReader(byteModulo);
        if (lettore.getNumberOfPages() != 3) {
            lettore.close();
            throw new IOException("Il modulo F24 non ha le tre copie attese.");
        }
        return lettore;
    }

    /**
     * Scrive il modello compilato, la stessa cosa su tutte e tre le copie.
     *
     * @param righi da 1 a {@value #RIGHI_MASSIMI} righi della sezione Erario, ognuno con un importo a debito maggiore di zero e, per i
     *              tributi, almeno pari al minimo del rigo ({@link Principale_Versamenti#MINIMO_RIGO})
     * @throws IllegalArgumentException se i righi sono troppi, nessuno, o con un importo non valido, o se un campo non entra nello
     *                                  spazio del modulo. Come per l'{@code IOException}, un file già presente resta com'era
     * @throws IOException              se il modulo manca, non è quello ufficiale o il PDF non si scrive
     */
    public static void Scrivi(File modulo, File destinazione, Contribuente contribuente, List<Principale_Versamenti.RigoF24> righi)
            throws IOException {
        if (righi == null || righi.isEmpty() || righi.size() > RIGHI_MASSIMI) {
            throw new IllegalArgumentException("Il modello richiede da uno a " + RIGHI_MASSIMI + " righi.");
        }
        for (Principale_Versamenti.RigoF24 r : righi) {
            //Sanzione e interessi del ravvedimento possono essere sotto il minimo se l'utente lo ha chiesto, il tributo mai
            boolean ravvedimento = r.codice().equals(Principale_Ravvedimento.CODICE_SANZIONE) || r.codice().equals(Principale_Ravvedimento.CODICE_INTERESSI);
            if (r.importo() == null || r.importo().signum() <= 0
                    || !ravvedimento && r.importo().compareTo(Principale_Versamenti.MINIMO_RIGO) < 0) {
                throw new IllegalArgumentException("Il rigo " + r.codice() + " ha un importo non valido per un rigo F24.");
            }
        }
        //Il PDF si prepara in memoria e si scrive in un file a parte: se qualcosa non va, il file che c'era con quel nome resta com'è
        java.io.ByteArrayOutputStream uscita = new java.io.ByteArrayOutputStream();
        PdfReader lettore = Modulo(modulo);
        try {
            Stampe.CaricaFont();
            BaseFont font = Stampe.bfRegular;
            PdfStamper stampante = new PdfStamper(lettore, uscita);
            //Metadati senza dati del contribuente
            stampante.setInfoDictionary(Map.of("Title", "Modello F24 ordinario", "Creator", "Giacenze Crypto"));
            try {
                for (int pagina = 1; pagina <= lettore.getNumberOfPages(); pagina++) {
                    Compila(stampante.getOverContent(pagina), font, contribuente, righi);
                }
            } finally {
                stampante.close();
            }
        } catch (DocumentException e) {
            throw new IOException("Preparazione del PDF F24 non riuscita.", e);
        } finally {
            lettore.close();
        }
        java.nio.file.Path definitivo = destinazione.toPath().toAbsolutePath();
        java.nio.file.Path provvisorio = Files.createTempFile(definitivo.getParent(), "f24_", ".tmp");
        try {
            Files.write(provvisorio, uscita.toByteArray());
            if (!Stampe.PdfValido(provvisorio.toFile())) {
                throw new IOException("Il PDF F24 scritto non è leggibile.");
            }
            Files.move(provvisorio, definitivo, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(provvisorio);
        }
    }

    /** Coordinate in punti PDF misurate sul modulo ufficiale ({@link #SHA256_MODULO}), uguali nelle tre copie. */
    private static void Compila(PdfContentByte c, BaseFont f, Contribuente k, List<Principale_Versamenti.RigoF24> righi) {
        Caselle(c, f, k.codiceFiscale(), 120.8f, 723.1f, 14.4f);
        ScriviCampo(c, f, "Il cognome", k.cognome(), 116, 701, 286);
        ScriviCampo(c, f, "Il nome", k.nome(), 419, 701, 143);
        if (k.nascita() != null) {
            Caselle(c, f, k.nascita().format(java.time.format.DateTimeFormatter.ofPattern("ddMMyyyy")), 120.5f, 677.1f, 14.4f);
        }
        Scrivi(c, f, k.sesso(), 250.5f, 677, 11, 9, PdfContentByte.ALIGN_CENTER);
        ScriviCampo(c, f, "Il comune di nascita", k.comuneNascita(), 275, 677, 253);
        Scrivi(c, f, k.provinciaNascita(), 553, 677, 24, 9, PdfContentByte.ALIGN_CENTER);
        ScriviCampo(c, f, "Il comune del domicilio", k.comuneDomicilio(), 116, 653, 202);
        Scrivi(c, f, k.provinciaDomicilio(), 344, 653, 24, 9, PdfContentByte.ALIGN_CENTER);
        ScriviCampo(c, f, "L'indirizzo", k.indirizzo(), 368, 653, 196);
        BigDecimal totale = BigDecimal.ZERO;
        int n = 0;
        for (Principale_Versamenti.RigoF24 r : righi) {
            float y = 591 - 12 * n++;
            Scrivi(c, f, r.codice(), 185, y, 50, 9, PdfContentByte.ALIGN_CENTER);
            Scrivi(c, f, r.rateazione(), 243, y, 35, 9, PdfContentByte.ALIGN_CENTER);
            Scrivi(c, f, Integer.toString(r.annoRiferimento()), 293, y, 37, 9, PdfContentByte.ALIGN_CENTER);
            Importo(c, f, r.importo(), 385, y);
            totale = totale.add(r.importo());
        }
        //Totale A, e saldo finale (nessun credito compensato: il saldo è il totale)
        Importo(c, f, totale, 385, 519);
        Importo(c, f, totale, 558, 519);
        Importo(c, f, totale, 558, 123);
    }

    /** Le unità prima della virgola del modulo, i due decimali nelle due caselle. */
    private static void Importo(PdfContentByte c, BaseFont f, BigDecimal n, float virgola, float y) {
        String[] parti = n.setScale(2, RoundingMode.HALF_UP).toPlainString().split("\\.");
        Scrivi(c, f, parti[0], virgola - 2, y, 54, 9, PdfContentByte.ALIGN_RIGHT);
        Caselle(c, f, parti[1], virgola + 4.7f, y, 6.7f);
    }

    private static void Caselle(PdfContentByte c, BaseFont f, String testo, float x, float y, float intervallo) {
        for (int i = 0; i < testo.length(); i++) {
            Scrivi(c, f, testo.substring(i, i + 1), x + i * intervallo, y, intervallo, 8.5f, PdfContentByte.ALIGN_CENTER);
        }
    }

    /** Un campo dell'anagrafica. Se non entra nel modulo nemmeno rimpicciolito il messaggio dice quale, mai il suo contenuto. */
    private static void ScriviCampo(PdfContentByte c, BaseFont f, String nome, String testo, float x, float y, float spazio) {
        if (testo != null && !testo.isEmpty() && 9.5f * spazio / f.getWidthPoint(testo, 9.5f) < CORPO_MINIMO) {
            throw new IllegalArgumentException(nome + " è troppo lungo per lo spazio del modulo F24. Si può accorciare con le abbreviazioni nei dati del contribuente del profilo.");
        }
        Scrivi(c, f, testo, x, y, spazio, 9.5f, PdfContentByte.ALIGN_LEFT);
    }

    private static void Scrivi(PdfContentByte c, BaseFont f, String testo, float x, float y, float spazio, float pt, int allineamento) {
        if (testo == null || testo.isEmpty()) return;
        float larghezza = f.getWidthPoint(testo, pt);
        float dimensione = larghezza <= spazio ? pt : pt * spazio / larghezza;
        if (dimensione < CORPO_MINIMO) throw new IllegalArgumentException("Un campo supera lo spazio leggibile del modulo F24.");
        c.beginText();
        c.setFontAndSize(f, dimensione);
        c.showTextAligned(allineamento, testo, x, y, 0);
        c.endText();
    }
}
