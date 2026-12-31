/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import com.lowagie.text.BadElementException;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.HeaderFooter;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.html.simpleparser.HTMLWorker;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfImportedPage;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.awt.Desktop;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 *
 * @author luca.passelli
 */
public class Stampe {
      static String FilePDF="";
      static Document doc;
      static PdfWriter writer;

      // ═══════════════════════════════════════════════════════════════════════════════
      //  VESTE GRAFICA (copertina, testata, piede, filigrana) - opzionale
      //
      //  Si attiva con AttivaVesteGrafica() PRIMA di ApriDocumento() : chi non la chiama
      //  ottiene esattamente il PDF di prima.
      //
      //  REGOLA DA NON VIOLARE : tutto quello che sta qui sotto si disegna sul canvas
      //  (PdfContentByte), mai nel flusso del documento. La pagina del Quadro W porta 5
      //  strisce di modulo da ~105 pt piu' il rigo-titolo da ~129 pt e lascia poco piu' di
      //  100 pt liberi fra i margini : un elemento in flusso di troppo fa traboccare il
      //  quinto rigo sulla pagina dopo, e siccome la paginazione di Principale e' fissa a 5
      //  per foglio i valori finiscono sovrastampati sul rigo sbagliato - un modulo fiscale
      //  errato, non un difetto estetico. Sul Quadro RW il vincolo e' l'opposto e piu'
      //  stretto : il template A4 occupa da y=65,8 a y=805,9 e il suo inchiostro comincia
      //  21,5 pt sotto il proprio bordo, quindi restano 57,5 pt utili in testa (misurati).
      //  La testata ne usa 44 : alzarla oltre i 57 taglierebbe il logo del modulo.
      // ═══════════════════════════════════════════════════════════════════════════════

      /** Palette del logo : verde accento, verde forte, nero, grigi. */
      static final Color VERDE        = new Color(0xA8, 0xA8, 0x34);
      static final Color VERDE_SCURO  = new Color(0x8A, 0x8A, 0x1F);
      static final Color NERO         = new Color(0x0A, 0x0A, 0x0A);
      static final Color GRIGIO_TESTO = new Color(0x55, 0x55, 0x55);
      static final Color GRIGIO_TENUE = new Color(0x99, 0x99, 0x99);
      static final Color GRIGIO_FILO  = new Color(0xDD, 0xDD, 0xDD);
      static final Color FASCIA_MARGINE = new Color(0xEC, 0xEC, 0xD2);
      /** Il fondo dei numeri in evidenza, più chiaro della fascia. */
      static final Color FONDO_RIQUADRO = new Color(0xF8, 0xF8, 0xEE);
      /** Segnalazioni di errore sui moduli. */
      static final Color ROSSO_ERRORE = new Color(0xB0, 0x30, 0x10);

      /** Facce del font dell'applicazione, caricate dal jar alla prima stampa che le usa. */
      static BaseFont bfRegular, bfBold;
      private static boolean fontHtmlRegistrato = false;

      /**
       * Cornice attiva sul documento corrente. <b>Statica come {@link #doc} e {@link #writer}</b>, e
       * azzerata nel costruttore: la classe tiene il documento in campi statici, quindi un campo
       * d'istanza qui darebbe una coppia disallineata — un secondo {@code Stampe} rimpiazzerebbe
       * {@code writer} lasciando la cornice del primo a puntare a quello vecchio. Azzerarla nel
       * costruttore e' cio' che impedisce l'errore opposto, cioe' che una stampa senza veste erediti
       * la cornice di una stampa precedente.
       */
      static CorniceReport cornice = null;
      
     public Stampe(String PDFPath) throws FileNotFoundException {
       FilePDF=PDFPath;
       cornice = null;   //ogni documento riparte senza veste grafica : vedi il campo
       doc = new Document();
       writer = PdfWriter.getInstance(doc, new FileOutputStream(FilePDF));
     //  doc.open();  
       
     } 
     
     /** Apre il documento PDF per la scrittura (da chiamare prima di aggiungere qualsiasi contenuto). */
     public void ApriDocumento(){
        doc.open();
     }

    /** Chiude il documento e lo scrive su disco, poi lo apre con l'applicazione predefinita del sistema se disponibile. */
    public void ScriviPDF(){
        ScriviPDF(true);
     }

    /**
     * Chiude il documento e lo scrive su disco.
     *
     * @param Apri {@code true} per aprirlo poi con l'applicazione predefinita del sistema
     * @return {@code true} se il file risulta scritto e rileggibile come PDF con almeno una pagina.
     *         Serve all'archivio delle dichiarazioni, che registra i file solo se sono validi: gli
     *         {@code Aggiungi*} di questa classe intercettano i propri errori, quindi l'assenza di
     *         eccezioni da sola non dimostra niente.
     */
    public boolean ScriviPDF(boolean Apri){
    try {
      doc.close();
      writer.close();
      File file = new File(FilePDF);
      boolean valido = PdfValido(file);
      if(Apri&&valido&&Desktop.isDesktopSupported())//check if Desktop is supported by Platform or not
{
    Desktop desktop = Desktop.getDesktop();
    desktop.open(file);              //opens the specified file
}
      return valido;
    } catch (DocumentException  e) {
      // TODO Auto-generated catch block
      e.printStackTrace();
    }     catch (IOException | RuntimeException ex) {
              Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
          }
      return false;
     }

    /** @return {@code true} se il file esiste e si rilegge come PDF con almeno una pagina */
    public static boolean PdfValido(File f) {
        if (f == null || !f.isFile() || f.length() == 0) {
            return false;
        }
        //Dal byte[] e non dal percorso: col percorso OpenPDF mappa il file in memoria e su Java 9+ non
        //riesce a rilasciare la mappa alla close(). Su Windows il PDF resta bloccato finché non passa il
        //GC, e la rinomina della cartella della dichiarazione fallisce (vedi Principale_Normativa.EstraiPdf).
        try (com.lowagie.text.pdf.PdfReader r = new com.lowagie.text.pdf.PdfReader(
                java.nio.file.Files.readAllBytes(f.toPath()))) {
            return r.getNumberOfPages() > 0;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
    
    /**
     * Forza l'inizio di una nuova pagina nel documento PDF. Con la veste grafica la pagina riprende i margini della veste, che
     * {@link #NuovaPaginaTesto} cambia: i valori sui moduli si posizionano dai margini, e con quelli di una nota finirebbero altrove.
     */
    public void NuovaPagina(){
        if (cornice != null) doc.setMargins(cornice.Margini[0], cornice.Margini[1], cornice.Margini[2], cornice.Margini[3]);
        doc.newPage();
    }

    /**
     * Apre una pagina di testo di un report (note, opzioni) con il suo titolo. I margini lasciano libere testata e piede: il testo che
     * continua sulla pagina dopo non ci finisce sotto. Valgono fino alla prossima {@link #NuovaPagina()}.
     *
     * @param Contesto testo a destra nella testata, vedi {@link #ContestoPagina}
     * @param Titolo titolo della sezione
     * @param Sottotitolo riga piccola sotto il titolo
     */
    public void NuovaPaginaTesto(String Contesto, String Titolo, String Sottotitolo) {
        if (cornice == null) {
            NuovaPagina();
            AggiungiTestoCentrato(Titolo.toUpperCase() + "\n\n", Font.BOLD, 12);
            return;
        }
        doc.setMargins(46, 36, 62, 54);
        doc.newPage();
        ContestoPagina(Contesto, false);
        TitoloSezione(Titolo, Sottotitolo);
    }

    /** @param piendino testo del piè di pagina, mostrato allineato a destra su ogni pagina */
    public void Piede(String piendino){
    //    doc.setFooter(new HeaderFooter(piedino,piedino));
        Font font = new Font(Font.HELVETICA, 6, Font.NORMAL);       
        HeaderFooter footer = new HeaderFooter(new Phrase(piendino,font), false);
        footer.setAlignment(Element.ALIGN_RIGHT);
        footer.setBorder(Rectangle.NO_BORDER);    
        doc.setFooter(footer);
        
    } 
    
    

    /**
     * Aggiunge al PDF una pagina del quadro W/RW (dichiarazione patrimoniale), sovrapponendo all'immagine del
     * modulo fornita i dati del wallet (numero quadro, codice possesso/individuazione bene/quota fissi, valore
     * iniziale/finale, giorni di detenzione), scalando l'immagine alla larghezza della pagina.
     * @param Immagine percorso dell'immagine del modulo su cui sovrapporre i dati
     * @param NumeroQuadro numero progressivo del quadro W
     * @param ValoreIniziale valore iniziale del wallet (senza decimali, aggiunti automaticamente come {@code ",00"})
     * @param ValoreFinale valore finale del wallet (senza decimali, aggiunti automaticamente come {@code ",00"})
     * @param Giorni giorni di detenzione ai fini IVAFE; se vuoto o tra parentesi, marca la riga come "solo monitoraggio"
     */
    public void AggiungiQuadroW(String Immagine,String NumeroQuadro,String ValoreIniziale,String ValoreFinale,String Giorni) {
        AggiungiQuadroW(Immagine, NumeroQuadro, ValoreIniziale, ValoreFinale, Giorni, "21", "", false);
    }

    /**
     * Variante del rigo Quadro W con codice individuazione bene, codice Stato estero e "solo monitoraggio"
     * espliciti : usata dalla parte FIAT (valuta estera presso intermediario estero, codice bene 14).
     * Con {@code CodiceBene="21"}, {@code StatoEstero=""} e {@code SoloMonitoraggio=false} riproduce il
     * comportamento cripto.
     * @param CodiceBene codice colonna 3 ("21" cripto, "14" valuta estera)
     * @param StatoEstero codice Stato estero (colonna 4) ; se vuoto la colonna resta vuota
     * @param SoloMonitoraggio se {@code true} : colonna 16 sempre barrata e colonna 14 (codice) lasciata vuota
     */
    public void AggiungiQuadroW(String Immagine,String NumeroQuadro,String ValoreIniziale,String ValoreFinale,String Giorni,
                String CodiceBene,String StatoEstero,boolean SoloMonitoraggio) {
          try {


// String Errore="Attenzione per questo wallet ci sono degli errori da correggere!";
              com.lowagie.text.Image image01 = com.lowagie.text.Image.getInstance(Immagine);
             // image01.s
             float LarghezzaPagina=doc.getPageSize().getWidth()-doc.rightMargin()-doc.leftMargin();
             float LarghezzaImmagine=image01.getWidth();
             float PercentualeScala=LarghezzaPagina/LarghezzaImmagine*100;
             image01.scalePercent(PercentualeScala);
             //doc.bottom()
             doc.add(image01);
             float psosizioneVeriticale=writer.getVerticalPosition(false);
            // Paragraph par = new Paragraph("155",FontFactory.getFont(FontFactory.COURIER,6, Font.NORMAL));
             Font font = new Font(Font.HELVETICA, 6, Font.BOLD);
             //Numero Quadro
             setPara(writer.getDirectContent(), new Phrase("W"+NumeroQuadro,font), doc.leftMargin(), psosizioneVeriticale+45);
             font = new Font(Font.HELVETICA, 8, Font.NORMAL);
             //Codice Possesso
             setPara(writer.getDirectContent(), new Phrase("1",font), 40+doc.leftMargin(), psosizioneVeriticale+75);
             //Codice Individuazione Bene (col 3)
             setPara(writer.getDirectContent(), new Phrase(CodiceBene,font), 140+doc.leftMargin(), psosizioneVeriticale+75);
             //Codice Stato Estero (col 4) - solo per i righi FIAT ; x approssimativa, da tarare sul modulo reale
             if (StatoEstero!=null && !StatoEstero.isBlank()){
                setPara(writer.getDirectContent(), new Phrase(StatoEstero,font), 190+doc.leftMargin(), psosizioneVeriticale+75);
             }
             //Quota di Possesso
             setPara(writer.getDirectContent(), new Phrase("100,00",font), 245+doc.leftMargin(), psosizioneVeriticale+75);
             //Criterio Determinazione Valore
             setPara(writer.getDirectContent(), new Phrase("1",font), 310+doc.leftMargin(), psosizioneVeriticale+75);
             //Valore Iniziale
             setPara(writer.getDirectContent(), new Phrase(ValoreIniziale+",00",font), 370+doc.leftMargin(), psosizioneVeriticale+75);
             //Valore Finale
             setPara(writer.getDirectContent(), new Phrase(ValoreFinale+",00",font), 460+doc.leftMargin(), psosizioneVeriticale+75);
             //Giorni IVAFE
             setPara(writer.getDirectContent(), new Phrase(Giorni,font), 130+doc.leftMargin(), psosizioneVeriticale+40);
             //Codice 14 (col 14) : non compilato sui righi solo-monitoraggio (FIAT)
             if (!SoloMonitoraggio){
                setPara(writer.getDirectContent(), new Phrase("vedi",font), 420+doc.leftMargin(), psosizioneVeriticale+45);
                setPara(writer.getDirectContent(), new Phrase("note",font), 420+doc.leftMargin(), psosizioneVeriticale+38);
             }
             //Solo Monitoraggio (col 16)
             if (SoloMonitoraggio||Giorni.isBlank()||Giorni.contains("(")){
                setPara(writer.getDirectContent(), new Phrase("X",font), 505+doc.leftMargin(), psosizioneVeriticale+40);
             }

             //Font font = new Font(Font.HELVETICA, 6, Font.NORMAL);       
             //HeaderFooter footer = new HeaderFooter(new Phrase("155",font), false);
             
             //doc.add(image01);
             

          } catch (BadElementException | IOException ex) {
              Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
          }
    }
    
        
    
    
    
    public void AggiungiQuadroRW(String Immagine,
                String NumeroQuadro,
                String ValoriIniziali[],
                String ValoriFinali[],
                String Giorni[],
                String IC[],
                String Wallet[],
                String Note[],
                int foglio,
                String ICTot) {
        AggiungiQuadroRW(Immagine, NumeroQuadro, ValoriIniziali, ValoriFinali, Giorni, IC, Wallet, Note, foglio, ICTot, null, null);
    }

    /**
     * Variante del foglio Quadro RW con codice individuazione bene e codice Stato estero per rigo :
     * usata dalla parte FIAT. {@code CodiceBene}/{@code StatoEstero} a {@code null} (o {@code null}
     * per il singolo indice) = comportamento cripto (codice "21").
     *
     * <p>{@code SoloMonitoraggio[i]} decide se barrare la colonna 16 e lasciare vuote colonna 14 e
     * IC. A {@code null} si ricade sul vecchio criterio {@code "14".equals(CodiceBene[i])}, che vale
     * per i chiamanti che non lo passano ma <b>non</b> e' piu' vero in generale : sulla liquidita' in
     * valuta (codice 14) l'IVAFE ordinaria puo' essere dovuta, quindi chi conosce il regime del rigo
     * deve passarlo esplicitamente invece di lasciarlo dedurre dal codice.</p>
     */
    public void AggiungiQuadroRW(String Immagine,
                String NumeroQuadro,
                String ValoriIniziali[],
                String ValoriFinali[],
                String Giorni[],
                String IC[],
                String Wallet[],
                String Note[],
                int foglio,
                String ICTot,
                String CodiceBene[],
                String StatoEstero[]) {
        AggiungiQuadroRW(Immagine, NumeroQuadro, ValoriIniziali, ValoriFinali, Giorni, IC, Wallet,
                Note, foglio, ICTot, CodiceBene, StatoEstero, null);
    }

    /** Come sopra, con il regime dichiarativo esplicito per rigo. */
    public void AggiungiQuadroRW(String Immagine,
                String NumeroQuadro,
                String ValoriIniziali[],
                String ValoriFinali[],
                String Giorni[],
                String IC[],
                String Wallet[],
                String Note[],
                int foglio,
                String ICTot,
                String CodiceBene[],
                String StatoEstero[],
                boolean SoloMonitoraggio[]) {
          try {
              ICTot=Funzioni.formattaBigDecimal(new BigDecimal(ICTot),false);

// String Errore="Attenzione per questo wallet ci sono degli errori da correggere!";
              com.lowagie.text.Image image01 = com.lowagie.text.Image.getInstance(Immagine);
             // image01.s
             float LarghezzaPagina=doc.getPageSize().getWidth()-doc.rightMargin()-doc.leftMargin();
             float LarghezzaImmagine=image01.getWidth();
             float PercentualeScala=LarghezzaPagina/LarghezzaImmagine*100;
             image01.scalePercent(PercentualeScala);
             //doc.bottom()
             //doc.left(110);
             //doc.setMargins(doc.leftMargin()+100, doc.rightMargin(), doc.topMargin(), doc.bottomMargin());
             doc.add(image01);
             float psosizioneVeriticale=writer.getVerticalPosition(false);
            // Paragraph par = new Paragraph("155",FontFactory.getFont(FontFactory.COURIER,6, Font.NORMAL));
             Font font = new Font(Font.HELVETICA, 10, Font.BOLD);
             //Foglio
             setPara(writer.getDirectContent(), new Phrase(String.valueOf(foglio),font), 507+doc.leftMargin(), psosizioneVeriticale+582);
             //RW8 se foglio 1
             if (foglio==1){                 
                 font = new Font(Font.HELVETICA, 8, Font.NORMAL);
                 //RW8 : SOLO la colonna 1 (totale imposta dovuta). La colonna 5 (imposta a debito)
                 //vale col.1 - col.2 + col.3 - col.4 e non va versata sotto i 12 euro (istruzioni
                 //Redditi PF 2026, fascicolo 2 p. 53): le colonne 2-4 vengono dalle dichiarazioni
                 //precedenti e il programma non le conosce, quindi ci scriveva un debito giusto solo
                 //per chi non ha eccedenze ne' acconti. Ora resta vuota, con la formula nelle note.
                 setPara(writer.getDirectContent(), new Phrase(ICTot,font), 150+doc.leftMargin(), psosizioneVeriticale+12);
                 //Colonne 2-6 compilate con le risposte (21/12/2026). L'immagine è la pagina del modello ritagliata, larga 1241 pixel e
                 //scalata alla larghezza utile: le posizioni sono quelle in pixel dell'inizio del ,00 di ogni casella. Nel modulo del
                 //2023 le colonne 2, 3, 4 e 6 sono grigie: si compila solo la 5
                 if (RighiRW8 != null) {
                     float k = LarghezzaPagina / LarghezzaImmagine;
                     boolean del2023 = RighiRW8.anno() <= Principale_Versamenti.ANNO_MINIMO;
                     float[] px = del2023 ? new float[]{0, 421, 571, 721, 871, 1021, 1187} : new float[]{0, 417, 567, 717, 867, 1017, 1183};
                     float y = psosizioneVeriticale + k * (image01.getHeight() - (del2023 ? 1571 : 1568));
                     for (int c = 2; c <= 6; c++) {
                         if (del2023 && c != 5) continue;
                         ScriviAllineatoADestra(RighiRW8.Colonna(c), doc.leftMargin() + k * px[c] - 1.5f, y);
                     }
                     //il primo foglio del quadro una volta sola: i fogli della liquidità hanno di nuovo il numero 1
                     RighiRW8 = null;
                 }

             }
             font = new Font(Font.HELVETICA, 10, Font.BOLD);
             setPara(writer.getDirectContent(), new Phrase("QUADRO RW PER CRIPTO-ATTIVITA'",font), 200+doc.leftMargin(), psosizioneVeriticale+655);
             for (int i=0;i<5;i++){
                 if (ValoriIniziali[i]!=null){
                   // font = new Font(Font.HELVETICA, 8, Font.NORMAL);
                   ValoriIniziali[i]=Funzioni.formattaBigDecimal(new BigDecimal(ValoriIniziali[i]),false);
                        ValoriFinali[i]=Funzioni.formattaBigDecimal(new BigDecimal(ValoriFinali[i]),false);
                    //Codice individuazione bene / Stato estero per rigo : "14" = valuta estera FIAT (solo monitoraggio)
                    String cb=(CodiceBene!=null && CodiceBene[i]!=null)?CodiceBene[i]:"21";
                    String se=(StatoEstero!=null && StatoEstero[i]!=null)?StatoEstero[i]:"";
                    boolean monit = (SoloMonitoraggio != null && i < SoloMonitoraggio.length)
                            ? SoloMonitoraggio[i] : "14".equals(cb);
                    if (i==0){
                        //Wallet e Note
                        font = new Font(Font.HELVETICA, 10, Font.BOLD);
                        ColonnaNomeENota(Wallet[i], Note[i], psosizioneVeriticale+525, LARG_COLONNA_RW_IMMAGINE,
                                5+doc.leftMargin(), psosizioneVeriticale+510);
                        font = new Font(Font.HELVETICA, 8, Font.NORMAL);

                        //Codice Possesso
                        setPara(writer.getDirectContent(), new Phrase("1",font), 142+doc.leftMargin(), psosizioneVeriticale+540);
                        //Codice Individuazione Bene (col 3)
                        setPara(writer.getDirectContent(), new Phrase(cb,font), 220+doc.leftMargin(), psosizioneVeriticale+540);
                        //Codice Stato Estero (col 4) - solo FIAT ; x approssimativa, da tarare sul modulo reale
                        if (!se.isBlank()) setPara(writer.getDirectContent(), new Phrase(se,font), 252+doc.leftMargin(), psosizioneVeriticale+540);
                        //Quota di Possesso
                        setPara(writer.getDirectContent(), new Phrase("100,00",font), 285+doc.leftMargin(), psosizioneVeriticale+540);
                        //Criterio Determinazione Valore
                        setPara(writer.getDirectContent(), new Phrase("1",font), 330+doc.leftMargin(), psosizioneVeriticale+540);
                        //Valore Iniziale
                        setPara(writer.getDirectContent(), new Phrase(ValoriIniziali[i],font), 380+doc.leftMargin(), psosizioneVeriticale+540);
                        //Valore Finale
                        setPara(writer.getDirectContent(), new Phrase(ValoriFinali[i],font), 460+doc.leftMargin(), psosizioneVeriticale+540);
                        //Giorni IVAFE
                        setPara(writer.getDirectContent(), new Phrase(Giorni[i],font), 210+doc.leftMargin(), psosizioneVeriticale+508);
                        //Codice 14 (col 14) : non compilato sui righi FIAT (solo monitoraggio)
                        if (!monit){
                            setPara(writer.getDirectContent(), new Phrase("vedi",font), 425+doc.leftMargin(), psosizioneVeriticale+513);
                            setPara(writer.getDirectContent(), new Phrase("note",font), 425+doc.leftMargin(), psosizioneVeriticale+506);
                        }
                        //Solo Monitoraggio (col 16)
                        if (monit||Giorni[i].isBlank()||Giorni[i].contains("(")){
                            setPara(writer.getDirectContent(), new Phrase("X",font), 496+doc.leftMargin(), psosizioneVeriticale+508);
                        }else{
                        //IC
                            setPara(writer.getDirectContent(), new Phrase(IC[i], font), 410 + doc.leftMargin(), psosizioneVeriticale + 445);
                            setPara(writer.getDirectContent(), new Phrase(IC[i], font), 475 + doc.leftMargin(), psosizioneVeriticale + 445);
                        }
                    }else{
                        //Wallet e Note
                        font = new Font(Font.HELVETICA, 10, Font.BOLD);
                        ColonnaNomeENota(Wallet[i], Note[i], psosizioneVeriticale+410-(i-1)*84, LARG_COLONNA_RW_IMMAGINE,
                                5+doc.leftMargin(), psosizioneVeriticale+395-(i-1)*84);
                        font = new Font(Font.HELVETICA, 8, Font.NORMAL);

                        //Codice Possesso
                        setPara(writer.getDirectContent(), new Phrase("1",font), 142+doc.leftMargin(), psosizioneVeriticale+425-(i-1)*84);
                        //Codice Individuazione Bene (col 3)
                        setPara(writer.getDirectContent(), new Phrase(cb,font), 220+doc.leftMargin(), psosizioneVeriticale+425-(i-1)*84);
                        //Codice Stato Estero (col 4) - solo FIAT ; x approssimativa
                        if (!se.isBlank()) setPara(writer.getDirectContent(), new Phrase(se,font), 252+doc.leftMargin(), psosizioneVeriticale+425-(i-1)*84);
                        //Quota di Possesso
                        setPara(writer.getDirectContent(), new Phrase("100,00",font), 285+doc.leftMargin(), psosizioneVeriticale+425-(i-1)*84);
                        //Criterio Determinazione Valore
                        setPara(writer.getDirectContent(), new Phrase("1",font), 330+doc.leftMargin(), psosizioneVeriticale+425-(i-1)*84);
                        //Valore Iniziale
                        setPara(writer.getDirectContent(), new Phrase(ValoriIniziali[i],font), 380+doc.leftMargin(), psosizioneVeriticale+425-(i-1)*84);
                        //Valore Finale
                        setPara(writer.getDirectContent(), new Phrase(ValoriFinali[i],font), 460+doc.leftMargin(), psosizioneVeriticale+425-(i-1)*84);
                        //Giorni IVAFE
                        setPara(writer.getDirectContent(), new Phrase(Giorni[i],font), 210+doc.leftMargin(), psosizioneVeriticale+404-(i-1)*84);
                        //Codice 14 (col 14) : non compilato sui righi FIAT (solo monitoraggio)
                        if (!monit){
                            setPara(writer.getDirectContent(), new Phrase("vedi",font), 425+doc.leftMargin(), psosizioneVeriticale+409-(i-1)*84);
                            setPara(writer.getDirectContent(), new Phrase("note",font), 425+doc.leftMargin(), psosizioneVeriticale+402-(i-1)*84);
                        }
                        //Solo Monitoraggio (col 16)
                        if (monit||Giorni[i].isBlank()||Giorni[i].contains("(")){
                            setPara(writer.getDirectContent(), new Phrase("X",font), 496+doc.leftMargin(), psosizioneVeriticale+404-(i-1)*84);
                        }else{
                        //IC
                            setPara(writer.getDirectContent(), new Phrase(IC[i], font), 410 + doc.leftMargin(), psosizioneVeriticale +360-(i-1)*84);
                            setPara(writer.getDirectContent(), new Phrase(IC[i], font), 475 + doc.leftMargin(), psosizioneVeriticale +360-(i-1)*84);
                        }
                    }
                    //setPara(writer.getDirectContent(), new Phrase("1",font), 140+doc.leftMargin(), psosizioneVeriticale+630-i*100);
                 }
             }

          } catch (BadElementException | IOException ex) {
              Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
          }
    }
        
    
    public void AggiungiQuadroRW2025(String FilePdf,
            String NumeroQuadro,
            String ValoriIniziali[],
            String ValoriFinali[],
            String Giorni[],
            String IC[],
            String Wallet[],
            String Note[],
            int foglio,
            String ICTot) {
        AggiungiQuadroRW2025(FilePdf, NumeroQuadro, ValoriIniziali, ValoriFinali, Giorni, IC, Wallet, Note, foglio, ICTot, null, null);
    }

    /** Variante 2025 con codice individuazione bene / Stato estero per rigo (parte FIAT). */
    public void AggiungiQuadroRW2025(String FilePdf,
            String NumeroQuadro,
            String ValoriIniziali[],
            String ValoriFinali[],
            String Giorni[],
            String IC[],
            String Wallet[],
            String Note[],
            int foglio,
            String ICTot,
            String CodiceBene[],
            String StatoEstero[]) {
        AggiungiQuadroRW2025(FilePdf, NumeroQuadro, ValoriIniziali, ValoriFinali, Giorni, IC, Wallet,
                Note, foglio, ICTot, CodiceBene, StatoEstero, null);
    }

    /**
     * Come sopra, con il regime dichiarativo esplicito per rigo : {@code SoloMonitoraggio[i]} decide
     * la barratura della colonna 16. A {@code null} vale il vecchio criterio
     * {@code "14".equals(CodiceBene[i])} — vedi la nota su {@link #AggiungiQuadroRW} : sul codice 14
     * l'imposta puo' essere dovuta, quindi dedurla dal codice non e' piu' corretto.
     */
    public void AggiungiQuadroRW2025(String FilePdf,
            String NumeroQuadro,
            String ValoriIniziali[],
            String ValoriFinali[],
            String Giorni[],
            String IC[],
            String Wallet[],
            String Note[],
            int foglio,
            String ICTot,
            String CodiceBene[],
            String StatoEstero[],
            boolean SoloMonitoraggio[]) {
    try {
        ICTot = Funzioni.formattaBigDecimal(new BigDecimal(ICTot), false);

        // ── CARICAMENTO PDF DI SFONDO ──────────────────────────────────────
        PdfReader pdfReader = new PdfReader(FilePdf);
        PdfImportedPage paginaSfondo = writer.getImportedPage(pdfReader, 1);

        float larghezzaPagina = doc.getPageSize().getWidth()
                                - doc.rightMargin()
                                - doc.leftMargin();
        float altezzaPagina   = doc.getPageSize().getHeight()
                                - doc.topMargin()
                                - doc.bottomMargin();

        // Calcola scala proporzionale in base alla larghezza
        float scalaX = larghezzaPagina / paginaSfondo.getWidth();
        float scalaY = altezzaPagina   / paginaSfondo.getHeight();
        float scala  = Math.min(scalaX, scalaY); // mantieni proporzioni

        // Disegna il PDF di sfondo direttamente sul canvas
        PdfContentByte cb = writer.getDirectContentUnder(); // SOTTO il testo
        cb.saveState();
        cb.addTemplate(
            paginaSfondo,
            scala, 0, 0, scala,          // trasformazione (scaleX, 0, 0, scaleY)
            doc.leftMargin(),             // X origine
            doc.bottomMargin()            // Y origine
        );
        cb.restoreState();

        // ── POSIZIONE VERTICALE DI RIFERIMENTO (come prima) ───────────────
        // Poiché non aggiungiamo l'immagine tramite doc.add(),
        // la posizione verticale va calcolata manualmente dalla cima
        float psosizioneVeriticale = doc.getPageSize().getHeight()
                                     - doc.topMargin()
                                     - (paginaSfondo.getHeight() * scala);

        // ── DA QUI IN POI: TUTTO IDENTICO ALLA VERSIONE ORIGINALE ─────────
        Font font = new Font(Font.HELVETICA, 10, Font.BOLD);

        // Foglio
         setPara(writer.getDirectContent(), new Phrase(String.valueOf(foglio), font),
                490 + doc.leftMargin(), psosizioneVeriticale + 608);
         //507-582
         //-17    .....   +26

        // RW8 se foglio 1 : SOLO la colonna 1 (totale imposta dovuta), vedi ICTot
        if (foglio == 1) {
            font = new Font(Font.HELVETICA, 8, Font.NORMAL);
            setPara(writer.getDirectContent(), new Phrase(ICTot, font),
                    133 + doc.leftMargin(), psosizioneVeriticale + 38);
            //Colonne 2-6 compilate con le risposte (21/12/2026), posizioni dal modulo (pdftotext -bbox)
            if (RighiRW8 != null) {
                float[] x = {0, 181.8f, 253.8f, 325.8f, 397.8f, 469.8f, 549.0f};
                for (int c = 2; c <= 6; c++) ScriviSuModulo(RighiRW8.Colonna(c), x[c], 767.8f);
                RighiRW8 = null;
            }
        }

        font = new Font(Font.HELVETICA, 10, Font.BOLD);
        setPara(writer.getDirectContent(),
                new Phrase("QUADRO RW PER CRIPTO-ATTIVITA'", font),
                183 + doc.leftMargin(), psosizioneVeriticale + 681);

        for (int i = 0; i < 5; i++) {
            if (ValoriIniziali[i] != null) {
                ValoriIniziali[i] = Funzioni.formattaBigDecimal(
                        new BigDecimal(ValoriIniziali[i]), false);
                ValoriFinali[i]   = Funzioni.formattaBigDecimal(
                        new BigDecimal(ValoriFinali[i]), false);

                String cbene = (CodiceBene != null && CodiceBene[i] != null) ? CodiceBene[i] : "21";
                String sest = (StatoEstero != null && StatoEstero[i] != null) ? StatoEstero[i] : "";
                boolean monit = (SoloMonitoraggio != null && i < SoloMonitoraggio.length)
                        ? SoloMonitoraggio[i] : "14".equals(cbene);

                if (i == 0) {
                    ColonnaNomeENota(Wallet[i], Note[i], psosizioneVeriticale + 551, LARG_COLONNA_RW_2025,
                            -15 + doc.leftMargin(), psosizioneVeriticale + 536);
                    font = new Font(Font.HELVETICA, 8, Font.NORMAL);
                    setPara(writer.getDirectContent(), new Phrase("1", font),
                            125 + doc.leftMargin(), psosizioneVeriticale + 566);
                    setPara(writer.getDirectContent(), new Phrase(cbene, font),
                            203 + doc.leftMargin(), psosizioneVeriticale + 566);
                    if (!sest.isBlank()) setPara(writer.getDirectContent(), new Phrase(sest, font),
                            235 + doc.leftMargin(), psosizioneVeriticale + 566);
                    setPara(writer.getDirectContent(), new Phrase("100,00", font),
                            268 + doc.leftMargin(), psosizioneVeriticale + 566);
                    setPara(writer.getDirectContent(), new Phrase("1", font),
                            313 + doc.leftMargin(), psosizioneVeriticale + 566);
                    setPara(writer.getDirectContent(), new Phrase(ValoriIniziali[i], font),
                            363 + doc.leftMargin(), psosizioneVeriticale + 566);
                    setPara(writer.getDirectContent(), new Phrase(ValoriFinali[i], font),
                            443 + doc.leftMargin(), psosizioneVeriticale + 566);
                    setPara(writer.getDirectContent(), new Phrase(Giorni[i], font),
                            191 + doc.leftMargin(), psosizioneVeriticale + 534);
                    if (!monit) {
                        setPara(writer.getDirectContent(), new Phrase("vedi", font),
                                407 + doc.leftMargin(), psosizioneVeriticale + 539);
                        setPara(writer.getDirectContent(), new Phrase("note", font),
                                407 + doc.leftMargin(), psosizioneVeriticale + 532);
                    }
                    if (monit || Giorni[i].isBlank() || Giorni[i].contains("(")) {
                        setPara(writer.getDirectContent(), new Phrase("X", font),
                                480 + doc.leftMargin(), psosizioneVeriticale + 531);
                    } else {
                        setPara(writer.getDirectContent(), new Phrase(IC[i], font),
                                393 + doc.leftMargin(), psosizioneVeriticale + 471);
                        setPara(writer.getDirectContent(), new Phrase(IC[i], font),
                                458 + doc.leftMargin(), psosizioneVeriticale + 471);
                    }
                } else {
                    ColonnaNomeENota(Wallet[i], Note[i], psosizioneVeriticale + 436 - (i - 1) * 84,
                            LARG_COLONNA_RW_2025, -15 + doc.leftMargin(), psosizioneVeriticale + 421 - (i - 1) * 84);
                    font = new Font(Font.HELVETICA, 8, Font.NORMAL);
                    setPara(writer.getDirectContent(), new Phrase("1", font),
                            125 + doc.leftMargin(), psosizioneVeriticale + 451 - (i - 1) * 84);
                    setPara(writer.getDirectContent(), new Phrase(cbene, font),
                            203 + doc.leftMargin(), psosizioneVeriticale + 451 - (i - 1) * 84);
                    if (!sest.isBlank()) setPara(writer.getDirectContent(), new Phrase(sest, font),
                            235 + doc.leftMargin(), psosizioneVeriticale + 451 - (i - 1) * 84);
                    setPara(writer.getDirectContent(), new Phrase("100,00", font),
                            268 + doc.leftMargin(), psosizioneVeriticale + 451 - (i - 1) * 84);
                    setPara(writer.getDirectContent(), new Phrase("1", font),
                            313 + doc.leftMargin(), psosizioneVeriticale + 451 - (i - 1) * 84);
                    setPara(writer.getDirectContent(), new Phrase(ValoriIniziali[i], font),
                            363 + doc.leftMargin(), psosizioneVeriticale + 451 - (i - 1) * 84);
                    setPara(writer.getDirectContent(), new Phrase(ValoriFinali[i], font),
                            443 + doc.leftMargin(), psosizioneVeriticale + 451 - (i - 1) * 84);
                    setPara(writer.getDirectContent(), new Phrase(Giorni[i], font),
                            191 + doc.leftMargin(), psosizioneVeriticale + 430 - (i - 1) * 84);
                    if (!monit) {
                        setPara(writer.getDirectContent(), new Phrase("vedi", font),
                                408 + doc.leftMargin(), psosizioneVeriticale + 435 - (i - 1) * 84);
                        setPara(writer.getDirectContent(), new Phrase("note", font),
                                408 + doc.leftMargin(), psosizioneVeriticale + 428 - (i - 1) * 84);
                    }
                    if (monit || Giorni[i].isBlank() || Giorni[i].contains("(")) {
                        setPara(writer.getDirectContent(), new Phrase("X", font),
                                480 + doc.leftMargin(), psosizioneVeriticale + 427 - (i - 1) * 84);
                    } else {
                        setPara(writer.getDirectContent(), new Phrase(IC[i], font),
                                393 + doc.leftMargin(), psosizioneVeriticale + 386 - (i - 1) * 84);
                        setPara(writer.getDirectContent(), new Phrase(IC[i], font),
                                458 + doc.leftMargin(), psosizioneVeriticale + 386 - (i - 1) * 84);
                    }
                }
            }
        }

        // Chiudi il reader per liberare risorse
        pdfReader.close();

    } catch (IOException ex) {
        Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
    }
}
    
    
    
    
         
    
    /**
     * Disegna una frase allineata a sinistra a coordinate assolute nella pagina PDF corrente.
     * @param canvas contenuto diretto della pagina su cui disegnare
     * @param p testo da disegnare
     * @param x coordinata X
     * @param y coordinata Y
     */
    public void setPara(PdfContentByte canvas, Phrase p, float x, float y) {
    ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT, p, x, y, 0);
}
    
    /**
     * Aggiunge al PDF una pagina del quadro T (plusvalenze cripto-attività, modulo pre-2025), sovrapponendo
     * all'immagine del modulo fornita il totale vendite, il costo di acquisto, la plusvalenza calcolata
     * (vendite - costo) e le eventuali segnalazioni/errori.
     * @param Immagine percorso dell'immagine del modulo su cui sovrapporre i dati
     * @param Vendite totale corrispettivi delle vendite dell'anno, come stringa decimale
     * @param Costo totale costo di acquisto relativo alle vendite, come stringa decimale
     * @param Segnalazioni testo libero con eventuali segnalazioni/errori da riportare in calce
     * @param Anno anno di riferimento
     */
    public void AggiungiT(String Immagine,String Vendite,String Costo,String Segnalazioni,String Anno) {
          try {
              
             Costo=new BigDecimal(Costo).setScale(0, RoundingMode.HALF_UP).toPlainString();
             Vendite=new BigDecimal(Vendite).setScale(0, RoundingMode.HALF_UP).toPlainString();
             String Plusvalenze=new BigDecimal(Vendite).subtract(new BigDecimal(Costo)).toPlainString();
             Costo=Funzioni.formattaBigDecimal(new BigDecimal(Costo),false);
             Vendite=Funzioni.formattaBigDecimal(new BigDecimal(Vendite),false);
             Plusvalenze=Funzioni.formattaBigDecimal(new BigDecimal(Plusvalenze),false);
             //Plusvalnze del periodo
             //this.AggiungiTestoCentrato("Plusvalenze Cripto-Attività anno "+Anno+" : € "+Plusvalenze+"\n",Font.BOLD,12);
            // this.AggiungiHtml(Segnalazioni);
// String Errore="Attenzione per questo wallet ci sono degli errori da correggere!";
              com.lowagie.text.Image image01 = com.lowagie.text.Image.getInstance(Immagine);
             // image01.s
             float LarghezzaPagina=doc.getPageSize().getWidth()-doc.rightMargin()-doc.leftMargin();
             float LarghezzaImmagine=image01.getWidth();
             float PercentualeScala=LarghezzaPagina/LarghezzaImmagine*95;
             image01.scalePercent(PercentualeScala);
             //doc.bottom()
             doc.add(image01);
             float psosizioneVeriticale=writer.getVerticalPosition(false); 
             Font font = new Font(Font.HELVETICA, 8, Font.NORMAL); 
             //Valore delle Vendite
             setPara(writer.getDirectContent(), new Phrase(Vendite,font), 273+doc.leftMargin(), psosizioneVeriticale+645);
             //Valore dei Costi relativi alle Vendite
             setPara(writer.getDirectContent(), new Phrase(Costo,font), 415+doc.leftMargin(), psosizioneVeriticale+645);
             //Righi compilati con le risposte, solo per l'anno di questo modulo: l'immagine è la pagina del 730/2025 scalata al 95% della
             //larghezza, quindi le posizioni vengono dal PDF di quel modello (pdftotext -bbox) con la stessa scala, come in AggiungiRT
             Principale_RighiStampa.Rt righi = RighiRT(Anno);
             if (righi != null && righi.anno() == 2024) {
                 float k = LarghezzaPagina * 0.95f / 595.276f;
                 float x3 = doc.leftMargin() + k * 470.3f - 1.2f, x4 = doc.leftMargin() + k * 549.5f - 1.2f;
                 ScriviAllineatoADestra(righi.rt43(), x4, psosizioneVeriticale + k * (841.89f - 118.2f) + 1f);
                 ScriviAllineatoADestra(righi.rt45(), x4, psosizioneVeriticale + k * (841.89f - 166.2f) + 1f);
                 ScriviAllineatoADestra(righi.rt111c1(), x3, psosizioneVeriticale + k * (841.89f - 334.2f) + 1f);
                 ScriviAllineatoADestra(righi.rt111c2(), x4, psosizioneVeriticale + k * (841.89f - 334.2f) + 1f);
                 ScriviAllineatoADestra(righi.rt112c1(), x3, psosizioneVeriticale + k * (841.89f - 358.2f) + 1f);
                 ScriviAllineatoADestra(righi.rt112c2(), x4, psosizioneVeriticale + k * (841.89f - 358.2f) + 1f);
             }
             
             NotaDelModulo("Plusvalenze Cripto-Attività anno "+Anno+" : € "+Plusvalenze, psosizioneVeriticale+120, Segnalazioni, psosizioneVeriticale+100, 50);
             
             

          } catch (BadElementException | IOException ex) {
              Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
          }
    }
    
    /**
     * Come {@link #AggiungiT}, ma per il modulo quadro T 2025: usa come sfondo la prima pagina di un PDF
     * (invece di un'immagine), importata e scalata proporzionalmente tramite {@link PdfImportedPage}, con la
     * posizione verticale di riferimento calcolata di conseguenza.
     * @param FilePdf percorso del PDF del modulo da usare come sfondo
     * @param Vendite totale corrispettivi delle vendite dell'anno, come stringa decimale
     * @param Costo totale costo di acquisto relativo alle vendite, come stringa decimale
     * @param Segnalazioni testo libero con eventuali segnalazioni/errori da riportare in calce
     * @param Anno anno di riferimento
     */
    public void AggiungiT2025(String FilePdf,String Vendite,String Costo,String Segnalazioni,String Anno) {
          try {
             
              
               // ── CARICAMENTO PDF DI SFONDO ──────────────────────────────────────
        PdfReader pdfReader = new PdfReader(FilePdf);
        PdfImportedPage paginaSfondo = writer.getImportedPage(pdfReader, 1);

        float larghezzaPagina = doc.getPageSize().getWidth()
                                - doc.rightMargin()
                                - doc.leftMargin();
        float altezzaPagina   = doc.getPageSize().getHeight()
                                - doc.topMargin()
                                - doc.bottomMargin();

        // Calcola scala proporzionale in base alla larghezza
        float scalaX = larghezzaPagina / paginaSfondo.getWidth();
        float scalaY = altezzaPagina   / paginaSfondo.getHeight();
        float scala  = Math.min(scalaX, scalaY); // mantieni proporzioni

        // Disegna il PDF di sfondo direttamente sul canvas
        PdfContentByte cb = writer.getDirectContentUnder(); // SOTTO il testo
        cb.saveState();
        cb.addTemplate(
            paginaSfondo,
            scala, 0, 0, scala,          // trasformazione (scaleX, 0, 0, scaleY)
            doc.leftMargin(),             // X origine
            doc.bottomMargin()            // Y origine
        );
        cb.restoreState();

        // ── POSIZIONE VERTICALE DI RIFERIMENTO (come prima) ───────────────
        // Poiché non aggiungiamo l'immagine tramite doc.add(),
        // la posizione verticale va calcolata manualmente dalla cima
        float psosizioneVeriticale = doc.getPageSize().getHeight()
                                     - doc.topMargin()
                                     - (paginaSfondo.getHeight() * scala);
              
              
             Costo=new BigDecimal(Costo).setScale(0, RoundingMode.HALF_UP).toPlainString();
             Vendite=new BigDecimal(Vendite).setScale(0, RoundingMode.HALF_UP).toPlainString();
             String Plusvalenze=new BigDecimal(Vendite).subtract(new BigDecimal(Costo)).toPlainString();
             Costo=Funzioni.formattaBigDecimal(new BigDecimal(Costo),false);
             Vendite=Funzioni.formattaBigDecimal(new BigDecimal(Vendite),false);
             Plusvalenze=Funzioni.formattaBigDecimal(new BigDecimal(Plusvalenze),false);



             Font font = new Font(Font.HELVETICA, 8, Font.NORMAL); 
             //Valore delle Vendite
             setPara(writer.getDirectContent(), new Phrase(Vendite,font), 299+doc.leftMargin(), psosizioneVeriticale+630);
             //Valore dei Costi relativi alle Vendite
             setPara(writer.getDirectContent(), new Phrase(Costo,font), 376+doc.leftMargin(), psosizioneVeriticale+630);
             //Righi compilati con le risposte (posizioni dal modulo, misurate con pdftotext -bbox). T112 di questo modulo ha solo la colonna 1
             Principale_RighiStampa.Rt righi = RighiRT(Anno);
             if (righi != null) {
                 ScriviSuModulo(righi.rt43(), 549.5f, 154.2f);
                 ScriviSuModulo(righi.rt45(), 549.5f, 202.2f);
                 ScriviSuModulo(righi.rt111c1(), 470.3f, 370.2f);
                 ScriviSuModulo(righi.rt111c2(), 549.5f, 370.2f);
                 ScriviSuModulo(righi.rt112c1(), 470.3f, 394.2f);
             }
             
             NotaDelModulo("Plusvalenze Cripto-Attività anno "+Anno+" : € "+Plusvalenze, psosizioneVeriticale+120, Segnalazioni, psosizioneVeriticale+100, 50);
             
             

          } catch (BadElementException | IOException ex) {
              Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
          }
    }
    
    /**
     * Come {@link #AggiungiT}, ma per il quadro RT (plusvalenze cripto-attività, modulo Redditi pre-2025).
     * @param Immagine percorso dell'immagine del modulo su cui sovrapporre i dati
     * @param Vendite totale corrispettivi delle vendite dell'anno, come stringa decimale
     * @param Costo totale costo di acquisto relativo alle vendite, come stringa decimale
     * @param Segnalazioni testo libero con eventuali segnalazioni/errori da riportare in calce
     * @param Anno anno di riferimento
     */
    public void AggiungiRT(String Immagine,String Vendite,String Costo,String Segnalazioni,String Anno) {
        AggiungiRT(Immagine, Vendite, Costo, Segnalazioni, Anno, null);
    }

    /**
     * Come {@link #AggiungiRT(String, String, String, String, String)}, più i redditi da derivati (RT11 colonna 1 e 2, RT52):
     * l'immagine è il modello Redditi PF 2025 (anno 2024), lo stesso schema dei righi del 2026.
     */
    public void AggiungiRT(String Immagine,String Vendite,String Costo,String Segnalazioni,String Anno,
            Principale_RT_Derivati.Esito Derivati) {
          try {
              
             Costo=new BigDecimal(Costo).setScale(0, RoundingMode.HALF_UP).toPlainString();
             Vendite=new BigDecimal(Vendite).setScale(0, RoundingMode.HALF_UP).toPlainString();
             String Plusvalenze=new BigDecimal(Vendite).subtract(new BigDecimal(Costo)).toPlainString();
             Costo=Funzioni.formattaBigDecimal(new BigDecimal(Costo),false);
             Vendite=Funzioni.formattaBigDecimal(new BigDecimal(Vendite),false);
             Plusvalenze=Funzioni.formattaBigDecimal(new BigDecimal(Plusvalenze),false);
             //Plusvalnze del periodo
             
             //this.AggiungiTestoCentrato("Plusvalenze Cripto-Attività anno "+Anno+" : € "+Plusvalenze+"\n",Font.BOLD,10);
             //this.AggiungiHtml(Segnalazioni);
// String Errore="Attenzione per questo wallet ci sono degli errori da correggere!";
              com.lowagie.text.Image image01 = com.lowagie.text.Image.getInstance(Immagine);
             // image01.s
             float LarghezzaPagina=doc.getPageSize().getWidth()-doc.rightMargin()-doc.leftMargin();
             float LarghezzaImmagine=image01.getWidth();
             float PercentualeScala=LarghezzaPagina/LarghezzaImmagine*95;
             image01.scalePercent(PercentualeScala);
             //doc.bottom()
             doc.add(image01);
             float psosizioneVeriticale=writer.getVerticalPosition(false); 
             Font font = new Font(Font.HELVETICA, 8, Font.NORMAL); 
             //Valore delle Vendite
             setPara(writer.getDirectContent(), new Phrase(Vendite,font), 273+doc.leftMargin(), psosizioneVeriticale+303);
             //Valore dei Costi relativi alle Vendite
             setPara(writer.getDirectContent(), new Phrase(Costo,font), 415+doc.leftMargin(), psosizioneVeriticale+303);
             //Sezione II-A, redditi da derivati: stessa corrispondenza di RT41 (colonne di RT11 allineate a quelle di RT41)
             if (Derivati != null && Derivati.presente()) {
                 ScriviValore(Derivati.colonna1(), 273, psosizioneVeriticale + 524.5f);
                 ScriviValore(Derivati.colonna2(), 415, psosizioneVeriticale + 524.5f);
                 ScriviValore(Derivati.risultato(), Derivati.risultato().signum() < 0 ? 324.5f : 414.5f, psosizioneVeriticale + 242.5f);
             }
             //Righi compilati con le risposte, solo sul modulo del 2024 (le stampe fino al 2022 usano la stessa immagine ma non sono il
             //loro modulo): l'immagine è la pagina del modello Redditi PF 2025 scalata al 95% della larghezza, quindi le posizioni
             //vengono dal PDF di quel modello (pdftotext -bbox) con la stessa scala
             Principale_RighiStampa.Rt righi = RighiRT(Anno);
             if (righi != null && righi.anno() == 2024) {
                 float k = LarghezzaPagina * 0.95f / 595.276f;
                 float xVirgola = doc.leftMargin() + k * 549.2f - 1.2f;
                 ScriviAllineatoADestra(righi.rt43(), xVirgola, psosizioneVeriticale + k * (841.89f - 504.0f) - 0.5f);
                 ScriviAllineatoADestra(righi.rt45(), xVirgola, psosizioneVeriticale + k * (841.89f - 528.0f) - 0.5f);
                 ScriviAllineatoADestra(righi.rt15(), xVirgola, psosizioneVeriticale + k * (841.89f - 264.0f) - 0.5f);
             }
             
             NotaDelModulo("Plusvalenze Cripto-Attività anno "+Anno+" : € "+Plusvalenze, psosizioneVeriticale+120, Segnalazioni, psosizioneVeriticale+100, 50);
             
             
             

          } catch (BadElementException | IOException ex) {
              Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
          }
    }
    
    /**
     * Come {@link #AggiungiT2025}, ma per il quadro RT 2025 (sfondo da PDF invece che immagine).
     * @param FilePdf percorso del PDF del modulo da usare come sfondo
     * @param Vendite totale corrispettivi delle vendite dell'anno, come stringa decimale
     * @param Costo totale costo di acquisto relativo alle vendite, come stringa decimale
     * @param Segnalazioni testo libero con eventuali segnalazioni/errori da riportare in calce
     * @param Anno anno di riferimento
     */
    public void AggiungiRT2025(String FilePdf, String Vendite, String Costo, String Segnalazioni, String Anno) {
        AggiungiRT2025(FilePdf, Vendite, Costo, Segnalazioni, Anno, null);
    }

    /**
     * Come {@link #AggiungiRT2025(String, String, String, String, String)}, più i redditi da derivati della sezione II-A
     * (RT11 colonna 1 e 2, RT52) se l'anno ne ha.
     */
    public void AggiungiRT2025(String FilePdf, String Vendite, String Costo, String Segnalazioni, String Anno,
            Principale_RT_Derivati.Esito Derivati) {
        try {

            // ── CARICAMENTO PDF DI SFONDO ──────────────────────────────────────
            PdfReader pdfReader = new PdfReader(FilePdf);
            PdfImportedPage paginaSfondo = writer.getImportedPage(pdfReader, 1);

            float larghezzaPagina = doc.getPageSize().getWidth()
                    - doc.rightMargin()
                    - doc.leftMargin();
            float altezzaPagina = doc.getPageSize().getHeight()
                    - doc.topMargin()
                    - doc.bottomMargin();

            // Calcola scala proporzionale in base alla larghezza
            float scalaX = larghezzaPagina / paginaSfondo.getWidth();
            float scalaY = altezzaPagina / paginaSfondo.getHeight();
            float scala = Math.min(scalaX, scalaY); // mantieni proporzioni

            // Disegna il PDF di sfondo direttamente sul canvas
            PdfContentByte cb = writer.getDirectContentUnder(); // SOTTO il testo
            cb.saveState();
            cb.addTemplate(
                    paginaSfondo,
                    scala, 0, 0, scala, // trasformazione (scaleX, 0, 0, scaleY)
                    doc.leftMargin(), // X origine
                    doc.bottomMargin() // Y origine
            );
            cb.restoreState();

            // ── POSIZIONE VERTICALE DI RIFERIMENTO (come prima) ───────────────
            // Poiché non aggiungiamo l'immagine tramite doc.add(),
            // la posizione verticale va calcolata manualmente dalla cima
            float psosizioneVeriticale = doc.getPageSize().getHeight()
                    - doc.topMargin()
                    - (paginaSfondo.getHeight() * scala);

            Costo = new BigDecimal(Costo).setScale(0, RoundingMode.HALF_UP).toPlainString();
            Vendite = new BigDecimal(Vendite).setScale(0, RoundingMode.HALF_UP).toPlainString();
            String Plusvalenze = new BigDecimal(Vendite).subtract(new BigDecimal(Costo)).toPlainString();
            Costo = Funzioni.formattaBigDecimal(new BigDecimal(Costo), false);
            Vendite = Funzioni.formattaBigDecimal(new BigDecimal(Vendite), false);
            Plusvalenze = Funzioni.formattaBigDecimal(new BigDecimal(Plusvalenze), false);
            
            boolean plus=true;
            if (Plusvalenze.contains("-"))plus=false;//in questo caso si parla di minus
            String plmn=Plusvalenze.replace("-", "");

            Font font = new Font(Font.HELVETICA, 8, Font.NORMAL);
            //Valore delle Vendite - RT41 colonna 1
            setPara(writer.getDirectContent(), new Phrase(Vendite, font), 326 + doc.leftMargin(), psosizioneVeriticale + 269);
            //Valore dei Costi relativi alle Vendite - RT41 colonna 2
            setPara(writer.getDirectContent(), new Phrase(Costo, font), 400 + doc.leftMargin(), psosizioneVeriticale + 269);
            
            //Rigo RT57
            if (plus){
                //plusvalenza
                setPara(writer.getDirectContent(), new Phrase(plmn, font), 440 + doc.leftMargin(), psosizioneVeriticale + 142);
            }
            else{
                //minusvalenza
                setPara(writer.getDirectContent(), new Phrase(plmn, font), 345 + doc.leftMargin(), psosizioneVeriticale + 142);
            }
            //Sezione II-A, redditi da derivati movimento per movimento (Principale_RT_Derivati): posizioni ricavate dalle
            //coordinate del modulo con la stessa corrispondenza di RT41 e RT57
            if (Derivati != null && Derivati.presente()) {
                ScriviValore(Derivati.colonna1(), 288, psosizioneVeriticale + 521);
                ScriviValore(Derivati.colonna2(), 441, psosizioneVeriticale + 521);
                ScriviValore(Derivati.risultato(), Derivati.risultato().signum() < 0 ? 345 : 440, psosizioneVeriticale + 194.5f);
            }
            //Righi compilati con le risposte: RT43, RT45 e RT15 (posizioni dal modulo, misurate con pdftotext -bbox)
            Principale_RighiStampa.Rt righi = RighiRT(Anno);
            if (righi != null) {
                ScriviSuModulo(righi.rt43(), 549.2f, 540.0f);
                ScriviSuModulo(righi.rt45(), 549.2f, 564.0f);
                ScriviSuModulo(righi.rt15(), 549.2f, 264.0f);
            }

            NotaDelModulo(NB_CAMPI, psosizioneVeriticale + 100, Segnalazioni, psosizioneVeriticale + 98, 48);

        } catch (BadElementException | IOException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
    
    /**
     * Come {@link #AggiungiRT2025}, ma per la seconda pagina del modulo quadro RT 2025 (sfondo da un PDF separato).
     * @param FilePdf percorso del PDF della seconda pagina del modulo da usare come sfondo
     * @param Vendite totale corrispettivi delle vendite dell'anno, come stringa decimale
     * @param Costo totale costo di acquisto relativo alle vendite, come stringa decimale
     * @param Segnalazioni testo libero con eventuali segnalazioni/errori da riportare in calce
     * @param Anno anno di riferimento
     */
    public void AggiungiRT2025p2(String FilePdf, String Vendite, String Costo, String Segnalazioni, String Anno) {
        AggiungiRT2025p2(FilePdf, Vendite, Costo, Segnalazioni, Anno, null);
    }

    /**
     * Come {@link #AggiungiRT2025p2(String, String, String, String, String)}, più la perdita dell'anno dei derivati in RT102
     * colonna 5. Vale per il modello 2026 (anno 2025) e per il 2025 (anno 2024, {@code QuadroRT_2024_2.pdf}): RT102 e la
     * colonna 5 di RT105 stanno nello stesso punto.
     */
    public void AggiungiRT2025p2(String FilePdf, String Vendite, String Costo, String Segnalazioni, String Anno,
            Principale_RT_Derivati.Esito Derivati) {
        try {

            // ── CARICAMENTO PDF DI SFONDO ──────────────────────────────────────
            PdfReader pdfReader = new PdfReader(FilePdf);
            PdfImportedPage paginaSfondo = writer.getImportedPage(pdfReader, 1);

            float larghezzaPagina = doc.getPageSize().getWidth()
                    - doc.rightMargin()
                    - doc.leftMargin();
            float altezzaPagina = doc.getPageSize().getHeight()
                    - doc.topMargin()
                    - doc.bottomMargin();

            // Calcola scala proporzionale in base alla larghezza
            float scalaX = larghezzaPagina / paginaSfondo.getWidth();
            float scalaY = altezzaPagina / paginaSfondo.getHeight();
            float scala = Math.min(scalaX, scalaY); // mantieni proporzioni

            // Disegna il PDF di sfondo direttamente sul canvas
            PdfContentByte cb = writer.getDirectContentUnder(); // SOTTO il testo
            cb.saveState();
            cb.addTemplate(
                    paginaSfondo,
                    scala, 0, 0, scala, // trasformazione (scaleX, 0, 0, scaleY)
                    doc.leftMargin(), // X origine
                    doc.bottomMargin() // Y origine
            );
            cb.restoreState();

            // ── POSIZIONE VERTICALE DI RIFERIMENTO (come prima) ───────────────
            // Poiché non aggiungiamo l'immagine tramite doc.add(),
            // la posizione verticale va calcolata manualmente dalla cima
            float psosizioneVeriticale = doc.getPageSize().getHeight()
                    - doc.topMargin()
                    - (paginaSfondo.getHeight() * scala);

            //Costo = new BigDecimal(Costo).setScale(0, RoundingMode.HALF_UP).toPlainString();
            //Vendite = new BigDecimal(Vendite).setScale(0, RoundingMode.HALF_UP).toPlainString();
            BigDecimal risultato = new BigDecimal(Vendite).subtract(new BigDecimal(Costo));
            //Negli anni con la soglia (2024) la perdita di RT105 colonna 5 è solo la parte oltre i 2.000 euro
            int annoNumero = AnnoDi(Anno, 0);
            if (Principale_Riporti.AnnoConSoglia(annoNumero)) {
                risultato = Principale_Riporti.RisultatoStampato(annoNumero, risultato.setScale(0, RoundingMode.HALF_UP));
            }
            String Plusvalenze = risultato.toPlainString();
            Font font;
           // Costo = Funzioni.formattaBigDecimal(new BigDecimal(Costo), false);
           // Vendite = Funzioni.formattaBigDecimal(new BigDecimal(Vendite), false);
            Plusvalenze = Funzioni.formattaBigDecimal(new BigDecimal(Plusvalenze), false);
            
            boolean plus=true;
            if (Plusvalenze.contains("-"))plus=false;//in questo caso si parla di minus
            String plmn=Plusvalenze.replace("-", "");

            font = new Font(Font.HELVETICA, 8, Font.NORMAL);
            
            //Rigo RT105
            if (!plus){
                //minusvalenza nel 105
                setPara(writer.getDirectContent(), new Phrase(plmn, font), 440 + doc.leftMargin(), psosizioneVeriticale + 448);
            }
            //Rigo RT102 colonna 5: la perdita dell'anno dei derivati (sezione II-A)
            if (Derivati != null && Derivati.presente() && Derivati.risultato().signum() < 0) {
                ScriviValore(Derivati.risultato(), 440, psosizioneVeriticale + 479.5f);
            }
            //Righi compilati con le risposte: RT88-RT90, RT112, RT71-RT74, RT111 (stesse posizioni nei moduli 2025 e 2026)
            Principale_RighiStampa.Rt righi = RighiRT(Anno);
            if (righi != null) {
                ScriviSuModulo(righi.rt88(), 549.2f, 203.3f);
                ScriviSuModulo(righi.rt89(), 549.2f, 215.3f);
                ScriviSuModulo(righi.rt90(), 549.2f, 227.3f);
                ScriviSuModulo(righi.rt112c1(), 320.2f, 324.3f);
                //la colonna 2 di RT112 c'è solo nel modulo dell'anno 2024, e Principale_RighiStampa la riempie solo per quell'anno
                ScriviSuModulo(righi.rt112c2(), 441.1f, 323.6f);
                ScriviSuModulo(righi.rt112c3(), 549.2f, 323.5f);
                ScriviSuModulo(righi.rt71(), 549.2f, 107.3f);
                ScriviSuModulo(righi.rt72(), 549.2f, 119.3f);
                ScriviSuModulo(righi.rt73(), 549.2f, 131.3f);
                ScriviSuModulo(righi.rt74(), 549.2f, 143.3f);
                ScriviSuModulo(righi.rt111c1(), 320.2f, 312.3f);
                ScriviSuModulo(righi.rt111c2(), 441.1f, 311.6f);
                ScriviSuModulo(righi.rt111c3(), 549.2f, 311.5f);
            }

            NotaDelModulo(NB_CAMPI, psosizioneVeriticale + 100, Segnalazioni, psosizioneVeriticale + 98, 48);

        } catch (BadElementException | IOException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
    
    
    
    /**
     * Aggiunge al PDF una tabella con intestazione in grassetto e righe di dettaglio in font monospace,
     * a larghezza piena pagina. Le righe di dettaglio con meno colonne del previsto vengono ignorate.
     * @param Titoli intestazioni delle colonne
     * @param Dettagli righe di dati, ciascuna con lo stesso numero di colonne di {@code Titoli}
     */

    // ═══════════════════════════════════════════════════════════════════════════════
    //  Veste grafica : API pubblica
    // ═══════════════════════════════════════════════════════════════════════════════

    /**
     * Attiva la veste grafica del report (copertina, testata, piede, filigrana).
     * <p>
     * <b>Va chiamata prima di {@link #ApriDocumento()}</b> e <b>al posto di</b> {@link #Piede(String)} :
     * il piede vecchio usa {@code doc.setFooter(HeaderFooter)}, che stampa da pagina 1 e finirebbe
     * anche sulla copertina. Chi non la chiama ottiene il PDF esattamente come prima.
     *
     * @param Quadro sigla del quadro ({@code "QUADRO W"}, {@code "QUADRO RW"}), usata nel marcatore
     *               verticale del margine
     * @param Anno anno d'imposta
     */
    public void AttivaVesteGrafica(String Quadro, String Anno) {
        CaricaFont();
        cornice = new CorniceReport(Quadro, Anno);
        //Solo i report delle dichiarazioni: i manuali (AttivaVesteDocumento) non portano mai i dati del profilo aperto
        cornice.Contribuente = ProfiliUtente.Aperto().dati().riga();
        writer.setPageEvent(cornice);
    }

    /**
     * La veste grafica dei report per un prospetto a tabelle (DSU), che a differenza dei moduli scorre su piu'
     * pagine: i margini sono quelli dei manuali, cosi' testata e piede non coprono le righe che passano a pagina
     * nuova. Come {@link #AttivaVesteGrafica} va chiamata prima di {@link #ApriDocumento()}.
     */
    public void AttivaVesteProspetto(String Quadro, String Anno) {
        AttivaVesteGrafica(Quadro, Anno);
        MarginiVeste(58, 44, 62, 58);
    }

    /**
     * La stessa veste grafica dei report, per i manuali di {@code docs/documentazione} (vedi
     * {@link GeneraPdfDocumentazione}). A differenza di un report, un manuale e' testo che scorre su piu'
     * pagine : i margini lasciano spazio alla testata e al piede, che stanno sul canvas e non occupano
     * flusso. Come {@link #AttivaVesteGrafica} va chiamata prima di {@link #ApriDocumento()}.
     *
     * @param Marcatore testo del marcatore verticale nel margine sinistro (es. {@code "DOCUMENTAZIONE"})
     */
    public void AttivaVesteDocumento(String Marcatore) {
        CaricaFont();
        cornice = new CorniceReport(Marcatore, "");
        writer.setPageEvent(cornice);
        MarginiVeste(58, 44, 62, 58);
    }

    /** Imposta i margini della veste attiva, che ogni {@link #NuovaPagina()} riprende. */
    private void MarginiVeste(float Sinistro, float Destro, float Alto, float Basso) {
        cornice.Margini = new float[]{Sinistro, Destro, Alto, Basso};
        doc.setMargins(Sinistro, Destro, Alto, Basso);
    }

    /**
     * Testo mostrato a destra nella testata delle pagine successive alla copertina.
     * Da impostare all'inizio di ogni pagina, prima di comporla.
     *
     * @param Contesto descrizione della pagina (es. {@code "Quadro W - anno 2025 - Foglio 1"})
     * @param ModuloATuttaPagina {@code true} sulle pagine del Quadro RW, dove il modulo copre tutta
     *        la pagina : la filigrana viene dimezzata per non velare l'intero foglio
     */
    public void ContestoPagina(String Contesto, boolean ModuloATuttaPagina) {
        if (cornice == null) return;
        cornice.Contesto = Contesto == null ? "" : Contesto;
        cornice.ModuloATuttaPagina = ModuloATuttaPagina;
    }

    /** @return {@code true} se la veste grafica e' attiva su questo documento */
    public boolean VesteGraficaAttiva() {
        return cornice != null;
    }

    /**
     * Disegna la copertina sulla pagina corrente. La pagina resta senza testata e senza piede :
     * la cornice riconosce il numero di pagina e la salta.
     *
     * @param Quadro titolo grande (es. {@code "Quadro W"})
     * @param Sottotitolo riga sotto il titolo (es. {@code "Cripto-attivita'"})
     * @param Anno anno d'imposta
     * @param Generato data e ora di generazione, gia' formattate
     */
    public void AggiungiCopertina(String Quadro, String Sottotitolo, String Anno, String Generato) {
        AggiungiCopertina(Quadro, Sottotitolo, "Anno d'imposta", Anno, Generato);
    }

    /**
     * Come {@link #AggiungiCopertina(String, String, String, String)}, con l'etichetta dell'anno scelta da chi
     * chiama: per la DSU l'anno non e' un anno d'imposta ma quello del patrimonio.
     *
     * @param EtichettaAnno es. {@code "Anno d'imposta"}, {@code "Patrimonio al"}
     */
    public void AggiungiCopertina(String Quadro, String Sottotitolo, String EtichettaAnno, String Anno, String Generato) {
        if (cornice == null) return;
        try {
            PdfContentByte cb = writer.getDirectContent();
            float W = doc.getPageSize().getWidth();
            float H = doc.getPageSize().getHeight();
            cornice.PaginaCopertina = writer.getPageNumber();

            com.lowagie.text.Image logo = LogoApplicazione();
            if (logo != null) {
                logo.scaleAbsolute(54, 54);
                logo.setAbsolutePosition(70, H - 120);
                cb.addImage(logo);
            }
            Testo(cb, "GIACENZE CRYPTO", bfBold, 12, NERO, 136, H - 84, Element.ALIGN_LEFT, 3.5f);
            Testo(cb, "monitoraggio e fiscalità delle cripto-attività", bfRegular, 8, GRIGIO_TENUE,
                    136, H - 98, Element.ALIGN_LEFT, 0.5f);
            Linea(cb, 70, H - 140, W - 70, H - 140, VERDE, 0.8f);

            //Un titolo lungo va su due righe che crescono verso l'alto, dove la pagina è bianca: la seconda resta al posto di sempre
            float utile = W - 140;
            List<String> titolo = SuRighe(Quadro, bfBold, 40, utile);
            float alto = 46 * (titolo.size() - 1);
            Testo(cb, "REPORT PER LA COMPILAZIONE", bfRegular, 9.5f, VERDE_SCURO, 70, H - 330 + alto, Element.ALIGN_LEFT, 3f);
            if (!cornice.Mancano.isEmpty()) MancanzeInCopertina(cb, 70, H - 160, H - 312 + alto, W - 140);
            for (int i = 0; i < titolo.size(); i++) {
                Testo(cb, titolo.get(i), bfBold, 40, NERO, 70, H - 382 + alto - 46 * i, Element.ALIGN_LEFT, 0f);
            }
            Testo(cb, Sottotitolo, bfRegular, CorpoPerLarghezza(Sottotitolo, bfRegular, 24, 12, utile), GRIGIO_TESTO, 70, H - 416, Element.ALIGN_LEFT, 0f);
            Linea(cb, 70, H - 446, 240, H - 446, VERDE, 2.5f);
            Testo(cb, EtichettaAnno + " " + Anno, bfRegular, 13, NERO, 70, H - 478, Element.ALIGN_LEFT, 0.5f);

            //Con i dati del contribuente (profilo aperto) le righe sono due in più: si sale per non finire sull'avvertenza
            ProfiliUtente.DatiContribuente contribuente = ProfiliUtente.Aperto().dati();
            boolean conIntestatario = !contribuente.intestatario().isEmpty();
            boolean conCodiceFiscale = !contribuente.codiceFiscale().isEmpty();
            float y = 250 + 26 * ((conIntestatario ? 1 : 0) + (conCodiceFiscale ? 1 : 0));
            Linea(cb, 70, y + 22, W - 70, y + 22, GRIGIO_FILO, 0.6f);
            float yRiga = y;
            RigaDato(cb, "Documento", (Quadro.startsWith("Quadro") ? "Report " : "") + Quadro + " - " + Sottotitolo, 70, yRiga, W - 70);
            yRiga -= 26;
            if (conIntestatario) {
                RigaDato(cb, "Contribuente", contribuente.intestatario(), 70, yRiga, W - 70);
                yRiga -= 26;
            }
            if (conCodiceFiscale) {
                RigaDato(cb, "Codice fiscale", contribuente.codiceFiscale(), 70, yRiga, W - 70);
                yRiga -= 26;
            }
            RigaDato(cb, EtichettaAnno, Anno, 70, yRiga, W - 70);
            yRiga -= 26;
            RigaDato(cb, "Generato il", Generato, 70, yRiga, W - 70);
            yRiga -= 26;
            //Titolo contiene gia' la versione (VarStatiche.componiTitolo).
            RigaDato(cb, "Prodotto da", VarStatiche.Titolo, 70, yRiga, W - 70);

            Testo(cb, "AVVERTENZA", bfBold, 7.5f, VERDE_SCURO, 70, 108, Element.ALIGN_LEFT, 2f);
            Testo(cb, "I documenti ottenuti e le informazioni presenti hanno sempre valenza informativa e meramente",
                    bfRegular, 7.5f, GRIGIO_TESTO, 70, 94, Element.ALIGN_LEFT, 0f);
            Testo(cb, "indicativa ed esemplificativa, e non sono in alcun modo sostitutive di una consulenza fiscale.",
                    bfRegular, 7.5f, GRIGIO_TESTO, 70, 83, Element.ALIGN_LEFT, 0f);
            Linea(cb, 70, 58, W - 70, 58, VERDE, 0.8f);
            //L'indirizzo esce da RiferimentoStampe() e non e' scritto a mano : nell'edizione Store
            //e' vuoto di proposito, e una copertina che lo mostrasse aggirerebbe quella scelta.
            String rif = VarStatiche.RiferimentoStampe();
            if (!rif.isBlank()) {
                Testo(cb, rif.replaceFirst("^\\s*-\\s*", ""), bfRegular, 8, GRIGIO_TENUE, 70, 42, Element.ALIGN_LEFT, 1f);
            }

            //La copertina e' tutta sul canvas : serve un elemento perche' la pagina venga emessa.
            doc.add(new Paragraph(" "));
        } catch (Exception ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * Distanziatore alto quanto la testata disegnata, da mettere in cima alle pagine dei moduli.
     * La testata sta sul canvas e non occupa flusso : senza questo il primo elemento le finirebbe sotto.
     */
    public void DistanziatoreTestata() {
        if (cornice == null) return;
        Paragraph spazio = new Paragraph(" ");
        spazio.setLeading(28f);
        doc.add(spazio);
    }

    // =================================================================================================
    // RIGHI COMPILATI CON LE RISPOSTE (21/12/2026): catena RT, RW8 colonne 2-6, quadro RX
    // =================================================================================================
    /** I righi del quadro RT da compilare con le risposte, {@code null} se la stampa non ne ha. */
    private Principale_RighiStampa.Rt RighiRT;
    /** Le colonne del rigo RW8 da compilare con le risposte, {@code null} se la stampa non ne ha. */
    private Principale_RighiStampa.Rw8 RighiRW8;

    /** Imposta i righi del quadro RT che le pagine del modulo dello stesso anno compilano. */
    public void ImpostaRighiRT(Principale_RighiStampa.Rt righi) {
        this.RighiRT = righi;
    }

    /** Imposta le colonne del rigo RW8 che il primo foglio del quadro RW dello stesso anno compila. */
    public void ImpostaRighiRW8(Principale_RighiStampa.Rw8 righi) {
        this.RighiRW8 = righi;
    }

    /** @return i righi del quadro RT di quell'anno, {@code null} se non ce ne sono */
    private Principale_RighiStampa.Rt RighiRT(String Anno) {
        return RighiRT != null && RighiRT.anno() == AnnoDi(Anno, -1) ? RighiRT : null;
    }

    private static String Importo(BigDecimal Valore) {
        return Funzioni.formattaBigDecimal(Valore.setScale(0, RoundingMode.HALF_UP).abs(), false);
    }

    /**
     * Scrive un importo su un modulo PDF disegnato da {@link #SfondoModulo} (o con la stessa trasformazione), allineato a destra
     * contro la virgola del {@code ,00} della casella. Le coordinate sono quelle del modulo, misurate con {@code pdftotext -bbox} sul
     * PDF del modulo: {@code xVirgola} il bordo sinistro del {@code ,00}, {@code yBasso} il suo bordo basso, dall'alto della pagina.
     * Un valore {@code null} non scrive niente.
     */
    private void ScriviSuModulo(BigDecimal Valore, float xVirgola, float yBasso) {
        if (Valore == null) return;
        float larghezzaPagina = doc.getPageSize().getWidth() - doc.rightMargin() - doc.leftMargin();
        float altezzaPagina = doc.getPageSize().getHeight() - doc.topMargin() - doc.bottomMargin();
        float scala = Math.min(larghezzaPagina / 595.276f, altezzaPagina / 841.89f);
        float x = doc.leftMargin() + scala * xVirgola - 1.2f;
        float y = doc.bottomMargin() + scala * (841.89f - yBasso) + 2f;
        ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                new Phrase(Importo(Valore), new Font(Font.HELVETICA, 8, Font.NORMAL)), x, y, 0);
    }

    /** Come {@link #ScriviSuModulo}, ma con le coordinate già della pagina: per i moduli che sono immagini. */
    private void ScriviAllineatoADestra(BigDecimal Valore, float x, float y) {
        if (Valore == null) return;
        ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                new Phrase(Importo(Valore), new Font(Font.HELVETICA, 8, Font.NORMAL)), x, y, 0);
    }

    /**
     * Il rigo W8 del quadro W (sezione IV del 730/2025 e del 730/2026, la striscia {@code QuadroW8_2024.png} ritagliata dal modello) con le
     * colonne 2, 3 e 4, da aggiungere in una pagina di testo. Il modello del 2023 aveva solo la colonna 7: lì non si usa.
     *
     * <p>Se l'immagine non si può leggere i valori escono come testo.
     */
    public void AggiungiRigoW8(String Immagine, Principale_RighiStampa.Rw8 Righi) {
        try {
            com.lowagie.text.Image striscia = com.lowagie.text.Image.getInstance(Immagine);
            float larghezza = doc.getPageSize().getWidth() - doc.rightMargin() - doc.leftMargin();
            striscia.scalePercent(larghezza / striscia.getWidth() * 100);
            striscia.setSpacingAfter(0);
            doc.add(striscia);
            float yFondo = writer.getVerticalPosition(false);
            //La striscia va da 28 a 568 punti del modello, con il fondo a 713,5: le caselle sono quelle misurate con pdftotext -bbox
            float k = larghezza / 540f;
            float[] xVirgola = {129.6f, 244.8f, 360.0f};
            for (int c = 2; c <= 4; c++) {
                ScriviAllineatoADestra(Righi.Colonna(c), doc.leftMargin() + k * (xVirgola[c - 2] - 28f) - 1.2f, yFondo + k * (713.5f - 711.2f) + 2f);
            }
        } catch (IOException | RuntimeException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
            StringBuilder testo = new StringBuilder("Il rigo W8 non è stampato sul modulo: il file " + new java.io.File(Immagine).getName()
                    + " della cartella Immagini manca o non si legge.\n");
            for (int c = 2; c <= 4; c++) {
                if (Righi.Colonna(c) != null) testo.append("W8, colonna ").append(c).append(": ").append(Importo(Righi.Colonna(c))).append(" euro\n");
            }
            doc.add(new Paragraph(testo.toString(), new Font(Font.HELVETICA, 10, Font.NORMAL)));
        }
    }

    /**
     * Segna il report come incompleto: la copertina porta «INCOMPLETA» con l'elenco di quello che manca, e ogni pagina dopo ha la stessa
     * parola nella testata e nella filigrana. Va chiamata dopo {@link #AttivaVesteGrafica} e prima della copertina.
     *
     * @param Mancano una frase breve per ogni dato che manca, vuoto se il report è completo
     */
    public void ImpostaMancanze(List<String> Mancano) {
        if (cornice != null) cornice.Mancano = Mancano == null ? List.of() : List.copyOf(Mancano);
    }

    /** Il riquadro della copertina di un report incompleto, nello spazio bianco sopra il titolo. */
    private void MancanzeInCopertina(PdfContentByte cb, float x, float alto, float basso, float larghezza) throws DocumentException {
        //ColumnText scarta in silenzio quello che non entra: si mettono tante voci quante ne stanno, e l'ultima riga conta le altre
        for (int voci = cornice.Mancano.size(); voci >= 0; voci--) {
            ColumnText ct = new ColumnText(cb);
            ct.setText(TestoMancanze(cornice.Mancano, voci));
            ct.setLeading(12.5f);
            ct.setSimpleColumn(x, basso, x + larghezza, alto);
            if (voci > 0 && ColumnText.hasMoreText(ct.go(true))) continue;
            ct = new ColumnText(cb);
            ct.setText(TestoMancanze(cornice.Mancano, voci));
            ct.setLeading(12.5f);
            ct.setSimpleColumn(x, basso, x + larghezza, alto);
            ct.go();
            return;
        }
    }

    private static Phrase TestoMancanze(List<String> mancano, int voci) {
        Phrase testo = new Phrase();
        testo.add(new com.lowagie.text.Chunk("INCOMPLETA\n", new Font(bfBold, 20, Font.NORMAL, ROSSO_ERRORE)));
        testo.add(new com.lowagie.text.Chunk("Al momento della stampa mancavano questi dati:\n", new Font(bfBold, 8.5f, Font.NORMAL, GRIGIO_TESTO)));
        for (int i = 0; i < voci; i++) {
            testo.add(new com.lowagie.text.Chunk("- " + mancano.get(i) + "\n", new Font(bfRegular, 8.5f, Font.NORMAL, GRIGIO_TESTO)));
        }
        if (voci < mancano.size()) {
            testo.add(new com.lowagie.text.Chunk("- altri dati che mancano: " + (mancano.size() - voci) + "\n", new Font(bfRegular, 8.5f, Font.NORMAL, GRIGIO_TESTO)));
        }
        testo.add(new com.lowagie.text.Chunk("Completali nella scheda Le mie dichiarazioni: finché non la segni come presentata, questo PDF si aggiorna.",
                new Font(bfRegular, 8.5f, Font.NORMAL, GRIGIO_TESTO)));
        return testo;
    }

    /**
     * Il quadro RX: la pagina del modello dell'anno d'imposta ({@code QuadroRX_<anno>.pdf}, estratta dal fascicolo 1 del modello
     * Redditi PF dell'anno dopo) con i righi RX20, RX21 e RX27. Nel modello del 2023 i righi RX21 e RX27 hanno solo le colonne 1, 3 e
     * 4: le altre non si scrivono.
     *
     * <p>Se il modulo non si può leggere la pagina non resta vuota: dice che manca e porta i valori come testo.
     *
     * @param Note le spiegazioni da stampare in fondo alla pagina, una per riga
     */
    public void AggiungiRX(String FilePdf, Principale_RighiStampa.Rx Righi, java.util.List<String> Note) {
        try {
            SfondoModulo(FilePdf);
            boolean del2023 = Righi.anno() <= Principale_Riporti.PRIMO_ANNO_CRIPTO;
            float[] x = del2023 ? new float[]{0, 261.6f, 334.3f, 406.3f, 478.3f, 550.3f} : new float[]{0, 262.1f, 334.9f, 406.9f, 478.9f, 550.9f};
            float y20 = del2023 ? 552.4f : 576.3f, y21 = del2023 ? 564.4f : 588.3f, y27 = del2023 ? 612.3f : 648.2f;
            for (int c = 1; c <= 5; c++) {
                ScriviSuModulo(Righi.rx20()[c], x[c], y20);
                if (!del2023 || c == 1 || c == 3 || c == 4) {
                    ScriviSuModulo(Righi.rx21()[c], x[c], y21);
                    ScriviSuModulo(Righi.rx27()[c], x[c], y27);
                }
            }
            //Le spiegazioni appena sotto il rigo RX27, l'ultimo del modulo. Quello del 2023 ha altri righi e arriva in fondo alla
            //pagina: lì vanno nella striscia bianca sopra il logo
            StringBuilder testo = new StringBuilder();
            for (String n : Note) testo.append(n).append('\n');
            boolean veste = cornice != null;
            float x0 = veste ? 46 : doc.leftMargin(), alto = del2023 ? doc.getPageSize().getHeight() - 45 : 194;
            float corpo = del2023 ? 7f : 8f;
            ColumnText ct = new ColumnText(writer.getDirectContent());
            ct.setText(new Phrase(testo.toString(), veste ? new Font(bfRegular, corpo, Font.NORMAL, GRIGIO_TESTO) : new Font(Font.HELVETICA, 7, Font.NORMAL)));
            ct.setSimpleColumn(x0, alto - (del2023 ? 43 : 120), doc.getPageSize().getWidth() - doc.rightMargin(), alto);
            ct.setLeading(del2023 ? 9f : 11f);
            ct.go();
        } catch (IOException | RuntimeException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
            RxSenzaModulo(new java.io.File(FilePdf).getName(), Righi);
        }
    }

    /** La pagina del quadro RX quando il suo modulo manca o non si legge: l'avviso e i valori che ci sarebbero andati. */
    private void RxSenzaModulo(String NomeModulo, Principale_RighiStampa.Rx Righi) {
        StringBuilder testo = new StringBuilder("Il quadro RX dell'anno d'imposta " + Righi.anno() + " non è stampato sul modulo: il file " + NomeModulo
                + " della cartella Immagini manca o non si legge.\nI valori da scrivere sono questi.\n\n");
        String[] nomi = {"RX20 (redditi finanziari)", "RX21 (plusvalenze delle cripto-attività)", "RX27 (bollo delle cripto-attività)"};
        BigDecimal[][] valori = {Righi.rx20(), Righi.rx21(), Righi.rx27()};
        for (int i = 0; i < nomi.length; i++) {
            for (int c = 1; c <= 5; c++) {
                if (valori[i][c] != null) testo.append(nomi[i]).append(", colonna ").append(c).append(": ").append(Importo(valori[i][c])).append(" euro\n");
            }
        }
        try {
            doc.add(new Paragraph(testo.toString(), new Font(Font.HELVETICA, 10, Font.NORMAL)));
        } catch (RuntimeException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * Disegna come sfondo della pagina corrente la prima pagina del PDF indicato, scalata come nei moduli 2025, e restituisce la
     * posizione verticale di riferimento dei valori (la stessa di {@link #AggiungiRT2025}).
     */
    private float SfondoModulo(String FilePdf) throws IOException {
        PdfReader pdfReader = new PdfReader(FilePdf);
        PdfImportedPage paginaSfondo = writer.getImportedPage(pdfReader, 1);
        float larghezzaPagina = doc.getPageSize().getWidth() - doc.rightMargin() - doc.leftMargin();
        float altezzaPagina = doc.getPageSize().getHeight() - doc.topMargin() - doc.bottomMargin();
        float scala = Math.min(larghezzaPagina / paginaSfondo.getWidth(), altezzaPagina / paginaSfondo.getHeight());
        PdfContentByte cb = writer.getDirectContentUnder();
        cb.saveState();
        cb.addTemplate(paginaSfondo, scala, 0, 0, scala, doc.leftMargin(), doc.bottomMargin());
        cb.restoreState();
        return doc.getPageSize().getHeight() - doc.topMargin() - (paginaSfondo.getHeight() * scala);
    }

    /** Scrive un importo all'euro, senza segno, nel formato dei moduli, a {@code x} dal margine sinistro. */
    private void ScriviValore(BigDecimal Valore, float x, float y) {
        String testo = Funzioni.formattaBigDecimal(Valore.setScale(0, RoundingMode.HALF_UP).abs(), false);
        setPara(writer.getDirectContent(), new Phrase(testo, new Font(Font.HELVETICA, 8, Font.NORMAL)), x + doc.leftMargin(), y);
    }

    private static final String NB_CAMPI = "NB : Ricordarsi di compilare i campi non completati dal programma seguendo le istruzioni di compilazione";

    /**
     * La riga in grassetto e le segnalazioni che accompagnano un modulo T o RT, nella parte bianca della pagina. Con la veste grafica
     * escono nel font del report, con le segnalazioni in rosso come nei righi del quadro RW.
     *
     * @param yTitolo la linea di base della riga in grassetto
     * @param Segnalazioni il testo sotto, anche vuoto
     * @param yTesto il bordo alto del riquadro delle segnalazioni
     * @param Altezza l'altezza del riquadro
     */
    private void NotaDelModulo(String Titolo, float yTitolo, String Segnalazioni, float yTesto, float Altezza) {
        PdfContentByte cb = writer.getDirectContent();
        //Con la veste si allinea al filo della testata
        float x = cornice == null ? doc.leftMargin() : 46, larghezza = doc.getPageSize().getWidth() - doc.rightMargin() - x;
        Font testo;
        if (cornice == null) {
            setPara(cb, new Phrase(Titolo, new Font(Font.HELVETICA, 10, Font.BOLD)), x, yTitolo);
            testo = new Font(Font.HELVETICA, 8, Font.NORMAL);
        } else {
            Testo(cb, Titolo, bfBold, CorpoPerLarghezza(Titolo, bfBold, 10f, 7f, larghezza), NERO, x, yTitolo, Element.ALIGN_LEFT, 0f);
            testo = new Font(bfRegular, 7.5f, Font.NORMAL, ROSSO_ERRORE);
        }
        ColumnText ct = new ColumnText(cb);
        ct.setText(new Phrase(Segnalazioni == null ? "" : Segnalazioni, testo));
        ct.setSimpleColumn(x, yTesto - Altezza, x + larghezza, yTesto);
        //Interlinea stretta: ColumnText scarta in silenzio le righe che non entrano, e possono essere quattro
        ct.setLeading(9.5f);
        try {
            ct.go();
        } catch (DocumentException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * La nota «compilare i campi non completati» e le segnalazioni sui moduli che arrivano in fondo alla pagina: vanno in alto, nella
     * striscia bianca sopra il modulo. Con la veste grafica la striscia comincia sotto il filo della testata, e la nota si abbassa.
     */
    private void NotaSopraIlModulo(String Segnalazioni, float y) {
        //Senza segnalazioni c'è spazio per staccarla dal filo, con le segnalazioni devono starci tre righe prima del logo del modulo
        float stacco = Segnalazioni == null || Segnalazioni.isBlank() ? 62f : 57f;
        float quota = cornice == null ? y : Math.min(y, doc.getPageSize().getHeight() - stacco);
        NotaDelModulo(NB_CAMPI, quota, Segnalazioni, quota - 2, 46);
    }

    /** @return l'anno scritto in {@code testo}, {@code predefinito} se non è un numero */
    private static int AnnoDi(String testo, int predefinito) {
        try {
            return Integer.parseInt(testo.trim());
        } catch (NumberFormatException | NullPointerException e) {
            return predefinito;
        }
    }

    /**
     * Quadro RT del modello Redditi PF 2024 (anno d'imposta 2023, {@code QuadroRT_2023.pdf}), una pagina sola. La numerazione è
     * quella di quell'anno: cripto-attività in RT31 (corrispettivi), RT32 colonna 2 (costi), RT33 (risultato) e RT94 colonna 5
     * (perdita), redditi da derivati (sezione II-A) in RT21, RT22 colonna 3, RT23 e RT93 colonna 5. Prima il programma stampava
     * il 2023 sul modello del 2024, con le cripto in RT41.
     */
    public void AggiungiRT2023(String FilePdf, String Vendite, String Costo, String Segnalazioni, String Anno,
            Principale_RT_Derivati.Esito Derivati) {
        try {
            float y0 = SfondoModulo(FilePdf);
            BigDecimal vendite = new BigDecimal(Vendite).setScale(0, RoundingMode.HALF_UP);
            BigDecimal costo = new BigDecimal(Costo).setScale(0, RoundingMode.HALF_UP);
            //RT33 e la perdita in RT94: solo la parte oltre i 2.000 euro (Principale_Riporti.RisultatoStampato), sotto soglia vuoti
            BigDecimal plus = Principale_Riporti.RisultatoStampato(AnnoDi(Anno, 2023), vendite.subtract(costo));
            ScriviValore(vendite, 440, y0 + 373.5f);
            ScriviValore(costo, 437, y0 + 363);
            if (plus.signum() != 0) ScriviValore(plus, plus.signum() < 0 ? 282 : 437, y0 + 352.5f);
            if (plus.signum() < 0) ScriviValore(plus, 440, y0 + 57);
            if (Derivati != null && Derivati.presente()) {
                ScriviValore(Derivati.colonna1(), 440, y0 + 479);
                ScriviValore(Derivati.colonna2(), 437, y0 + 468.5f);
                ScriviValore(Derivati.risultato(), Derivati.risultato().signum() < 0 ? 269 : 437, y0 + 459);
                if (Derivati.risultato().signum() < 0) ScriviValore(Derivati.risultato(), 440, y0 + 68.5f);
            }
            //Righi compilati con le risposte, con la numerazione del 2023: RT34, RT36, RT37, RT38 e RT39 (il 2023 non ha il credito che resta)
            Principale_RighiStampa.Rt righi = RighiRT(Anno);
            if (righi != null) {
                ScriviSuModulo(righi.rt43(), 549.8f, 420.4f);
                ScriviSuModulo(righi.rt88(), 549.8f, 444.3f);
                ScriviSuModulo(righi.rt89(), 549.8f, 455.3f);
                ScriviSuModulo(righi.rt45(), 549.8f, 467.3f);
                ScriviSuModulo(righi.rt90(), 549.8f, 479.7f);
            }
            //Il modulo di quell'anno arriva fino in fondo alla pagina: nota e segnalazioni nella striscia bianca sopra il logo
            NotaSopraIlModulo(Segnalazioni, y0 + 740);
        } catch (IOException | RuntimeException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * La pagina del quadro T con la sezione II (730/2025 e 730/2026, {@code QuadroT_<anno>_1.pdf}): T11 colonna 1 e 2 con i
     * redditi da derivati. Il quadro T non ha il rigo del risultato né quello della perdita dell'anno (li calcola il 730-3).
     */
    public void AggiungiTSezioneII(String FilePdf, Principale_RT_Derivati.Esito Derivati, String Segnalazioni) {
        try {
            float y0 = SfondoModulo(FilePdf);
            if (Derivati != null && Derivati.presente()) {
                ScriviValore(Derivati.colonna1(), 290, y0 + 503.5f);
                ScriviValore(Derivati.colonna2(), 443, y0 + 503.5f);
            }
            //T15, il credito dell'anno prima usato: stessa posizione nei due modelli
            if (RighiRT != null) ScriviSuModulo(RighiRT.rt15(), 549.5f, 334.2f);
            //Anche questa pagina arriva in fondo: nota in alto, sopra il riquadro del codice fiscale
            NotaSopraIlModulo(Segnalazioni, y0 + 735);
        } catch (IOException | RuntimeException ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * Titolo di sezione, per le pagine che hanno spazio (note, riepiloghi).
     * <b>Non usarlo sulle pagine dei moduli</b> : vedi la nota sul budget di flusso in testa alla classe.
     *
     * @param Titolo titolo della sezione
     * @param Sottotitolo riga piccola sotto il titolo
     */
    public void AggiungiTitoloSezione(String Titolo, String Sottotitolo) {
        if (cornice == null) return;
        DistanziatoreTestata();
        TitoloSezione(Titolo, Sottotitolo);
    }

    private void TitoloSezione(String Titolo, String Sottotitolo) {
        Paragraph par = new Paragraph();
        par.add(new Chunk(Titolo, new Font(bfBold, 15, Font.NORMAL, NERO)));
        par.add(Chunk.NEWLINE);
        par.add(new Chunk(Sottotitolo, new Font(bfRegular, 8.5f, Font.NORMAL, GRIGIO_TESTO)));
        par.setSpacingAfter(8f);
        doc.add(par);
    }

    /**
     * Riga di intestazione di un rigo del Quadro W : progressivo in pastiglia verde, nome del gruppo
     * wallet, eventuale segnalazione di errore in rosso. Sostituisce la riga HTML in Courier.
     *
     * @param Progressivo etichetta del rigo (es. {@code "W1"})
     * @param Gruppo nome del gruppo wallet
     * @param Errore testo dell'errore, vuoto se non ce ne sono
     */
    public void AggiungiEtichettaGruppo(String Progressivo, String Gruppo, String Errore) {
        AggiungiEtichettaGruppo(Progressivo, Gruppo, "", Errore);
    }

    /**
     * Altezza fissa riservata in flusso a un'etichetta di rigo : una riga, o due quando c'e' anche
     * il dettaglio. Vedi {@link #AggiungiEtichettaGruppo}.
     */
    private static final float ALTEZZA_ETICHETTA = 13f;
    private static final float ALTEZZA_ETICHETTA_CON_DETTAGLIO = 18f;

    /**
     * Come {@link #AggiungiEtichettaGruppo(String, String, String)}, con in piu' un dettaglio neutro
     * fra il nome e l'eventuale errore : usato dalla parte FIAT per il tipo di attivita' e l'IVAFE.
     * <p>
     * <b>L'etichetta si disegna sul canvas dentro uno spazio di altezza fissa</b> ({@value #ALTEZZA_ETICHETTA} pt),
     * non come paragrafo che si impagina da solo, e il testo che eccede la larghezza viene troncato.
     * Non e' pignoleria: il foglio porta 5 moduli da ~105 pt piu' il rigo-titolo da ~129 pt, e la
     * paginazione di {@code Principale} e' fissa a 5 righi per foglio. Con un paragrafo normale
     * un'etichetta lunga va a capo, il quinto rigo scivola sulla pagina dopo e i valori finiscono
     * sovrastampati sul rigo sbagliato — un modulo fiscale errato. Misurato sul caso peggiore reale
     * (nome lungo + dettaglio conto corrente + IVAFE + avviso Stato): con i paragrafi restavano
     * <b>1,7 pt</b> di margine, e la vecchia riga HTML in Courier traboccava gia' per conto suo.
     * Con l'altezza fissa il margine e' di oltre 120 pt e non dipende piu' dalla lunghezza dei nomi.
     *
     * @param Dettaglio testo descrittivo, in grigio (non e' una segnalazione)
     */
    public void AggiungiEtichettaGruppo(String Progressivo, String Gruppo, String Dettaglio, String Errore) {
        if (cornice == null) {
            //Senza veste grafica resta la riga HTML di prima, cosi' i chiamanti non devono ramificare.
            AggiungiHtml("<html><font size=\"2\" face=\"Courier New,Courier, mono\" ><b>" + Gruppo + "</b>"
                    + (Dettaglio == null ? "" : Dettaglio) + (Errore == null || Errore.isBlank() ? "" : " - " + Errore) + "</html>");
            return;
        }
        boolean conDettaglio = Dettaglio != null && !Dettaglio.isBlank();
        Paragraph spazio = new Paragraph(" ");
        spazio.setLeading(conDettaglio ? ALTEZZA_ETICHETTA_CON_DETTAGLIO : ALTEZZA_ETICHETTA);
        doc.add(spazio);

        PdfContentByte cb = writer.getDirectContent();
        float x = doc.leftMargin();
        float xMax = doc.getPageSize().getWidth() - doc.rightMargin();
        //Con il dettaglio la prima riga sta piu' in alto : la seconda le va sotto.
        float y = writer.getVerticalPosition(false) + (conDettaglio ? 9.5f : 3f);

        //Pastiglia verde col progressivo
        String p = " " + Progressivo + " ";
        float largP = bfBold.getWidthPoint(p, 7.5f);
        cb.saveState();
        cb.setColorFill(VERDE);
        cb.rectangle(x, y - 2.5f, largP, 11f);
        cb.fill();
        cb.restoreState();
        Testo(cb, p, bfBold, 7.5f, new Color(0x16, 0x16, 0x0A), x, y, Element.ALIGN_LEFT, 0f);
        x += largP + 6f;

        //Prima riga : nome ed eventuale errore. L'errore sta qui e non in coda al dettaglio perche'
        //e' la parte che non puo' permettersi di finire troncata.
        x = TestoTroncato(cb, Gruppo, bfBold, 10.5f, NERO, x, y, xMax);
        if (Errore != null && !Errore.isBlank()) {
            TestoTroncato(cb, "   " + Errore.trim(), bfBold, 8f, new Color(0xB0, 0x30, 0x10), x, y, xMax);
        }
        //Seconda riga : il dettaglio, in grigio, rientrato sotto il nome.
        if (conDettaglio) {
            String d = Dettaglio.trim();
            if (d.startsWith("-")) d = d.substring(1).trim();
            TestoTroncato(cb, d, bfRegular, 7.5f, GRIGIO_TESTO,
                    doc.leftMargin() + largP + 6f, y - 9f, xMax);
        }
    }

    /**
     * Colonna bianca a sinistra del modulo RW, dove finiscono nome del gruppo e note.
     * <p>
     * Misurata sui moduli veri: l'inchiostro delle caselle comincia a 130 pt sul template 2025 e a
     * 145 pt sulle scansioni 2023/2024, mentre la fascia verde di margine arriva a 24,5 pt. Prima
     * i nomi partivano da 21 pt, cioe' <b>dentro</b> la fascia, e le note lunghe proseguendo su una
     * riga sola finivano sopra il modulo compilato.
     */
    private static final float X_COLONNA_RW = 30f;
    private static final float LARG_COLONNA_RW_2025 = 97f;
    private static final float LARG_COLONNA_RW_IMMAGINE = 109f;

    /** @return {@code s} diviso in righe larghe al massimo {@code larghezza}: si va a capo sugli spazi, si spezzano solo le parole più larghe */
    static List<String> SuRighe(String s, BaseFont bf, float size, float larghezza) {
        List<String> righe = new ArrayList<>();
        StringBuilder riga = new StringBuilder();
        for (String parola : s.trim().split("\\s+")) {
            if (parola.isEmpty()) continue;
            String prova = riga.length() == 0 ? parola : riga + " " + parola;
            if (bf.getWidthPoint(prova, size) <= larghezza) {
                riga.setLength(0);
                riga.append(prova);
                continue;
            }
            if (riga.length() > 0) {
                righe.add(riga.toString());
                riga.setLength(0);
            }
            //Parola piu' larga della colonna : va spezzata, altrimenti sborderebbe da sola.
            while (bf.getWidthPoint(parola, size) > larghezza) {
                int taglio = 1;
                while (taglio < parola.length()
                        && bf.getWidthPoint(parola.substring(0, taglio + 1), size) <= larghezza) taglio++;
                righe.add(parola.substring(0, taglio));
                parola = parola.substring(taglio);
            }
            riga.append(parola);
        }
        if (riga.length() > 0) righe.add(riga.toString());
        return righe;
    }

    /** @return il corpo più grande, fra {@code minimo} e {@code massimo} a passi di mezzo punto, con cui {@code s} sta in {@code larghezza} */
    static float CorpoPerLarghezza(String s, BaseFont bf, float massimo, float minimo, float larghezza) {
        float corpo = massimo;
        while (corpo > minimo && bf.getWidthPoint(s, corpo) > larghezza) corpo -= 0.5f;
        return Math.max(corpo, minimo);
    }

    /**
     * Scrive {@code s} nella colonna larga {@code larghezza} andando a capo sugli spazi, e spezzando
     * a meta' parola solo le parole che da sole non ci starebbero (un indirizzo, un nome senza spazi).
     * Disegnando sul canvas non esiste il ritorno a capo automatico: senza questo il testo prosegue
     * dritto oltre la colonna e va a finire sopra il modulo.
     *
     * @param maxRighe oltre questo numero di righe il testo viene troncato con dei puntini, cosi' una
     *                 nota molto lunga non invade il rigo successivo
     * @return la y dell'ultima riga scritta
     */
    private static float TestoAvvolto(PdfContentByte cb, String s, BaseFont bf, float size, Color c,
            float x, float y, float larghezza, float interlinea, int maxRighe) {
        List<String> righe = SuRighe(s, bf, size, larghezza);
        float yr = y;
        for (int i = 0; i < righe.size(); i++) {
            String t = righe.get(i);
            if (i == maxRighe - 1 && righe.size() > maxRighe) {
                while (t.length() > 0 && bf.getWidthPoint(t + "...", size) > larghezza) t = t.substring(0, t.length() - 1);
                t = t + "...";
            }
            Testo(cb, t, bf, size, c, x, yr, Element.ALIGN_LEFT, 0f);
            yr -= interlinea;
            if (i == maxRighe - 1) break;
        }
        return yr + interlinea;
    }

    /**
     * Nome del gruppo e nota di un rigo RW, nella colonna bianca a sinistra del modulo.
     * <p>
     * Con la veste grafica attiva vanno a capo dentro la colonna; senza, restano le due righe secche
     * di prima alle coordinate storiche ({@code xVecchia}), perche' li' i font del report non sono
     * nemmeno caricati.
     *
     * @param yNome y della prima riga del nome
     * @param larghezza larghezza della colonna, diversa fra template 2025 e scansioni precedenti
     * @param xVecchia x delle due righe nel comportamento senza veste
     * @param yNotaVecchia y della nota nel comportamento senza veste
     */
    private void ColonnaNomeENota(String Nome, String Nota, float yNome, float larghezza,
            float xVecchia, float yNotaVecchia) {
        PdfContentByte cb = writer.getDirectContent();
        if (cornice == null) {
            setPara(cb, new Phrase(Nome, new Font(Font.HELVETICA, 10, Font.BOLD)), xVecchia, yNome);
            setPara(cb, new Phrase(Nota == null ? "" : Nota, new Font(Font.HELVETICA, 8, Font.NORMAL)),
                    xVecchia, yNotaVecchia);
            return;
        }
        float y = TestoAvvolto(cb, Nome == null ? "" : Nome, bfBold, 9f, NERO,
                X_COLONNA_RW, yNome, larghezza, 10f, 3);
        if (Nota != null && !Nota.isBlank()) {
            TestoAvvolto(cb, Nota, bfRegular, 7f, ColoreNota(Nota),
                    X_COLONNA_RW, y - 11f, larghezza, 8f, 4);
        }
    }

    /**
     * Colore di una nota di rigo RW. Le note del percorso cripto sono sempre segnalazioni di errore
     * ({@code "Errori da correggere!"}), quelle del percorso FIAT sono informative (Stato mancante,
     * fiscalita' privilegiata, conto sotto soglia): il rosso va solo alle prime.
     */
    private static Color ColoreNota(String nota) {
        return nota != null && nota.startsWith("Errori") ? ROSSO_ERRORE : GRIGIO_TESTO;
    }

    /**
     * Scrive {@code s} a partire da {@code x}, troncandolo con dei puntini se non ci sta entro
     * {@code xMax}. Disegnando sul canvas non c'e' ritorno a capo automatico: senza troncatura il
     * testo proseguirebbe oltre il margine destro.
     *
     * @return la x raggiunta dalla fine del testo scritto
     */
    private static float TestoTroncato(PdfContentByte cb, String s, BaseFont bf, float size, Color c,
            float x, float y, float xMax) {
        if (x >= xMax) return x;
        float disponibile = xMax - x;
        if (bf.getWidthPoint(s, size) > disponibile) {
            String puntini = "...";
            float largPuntini = bf.getWidthPoint(puntini, size);
            StringBuilder sb = new StringBuilder();
            float largo = 0;
            for (int i = 0; i < s.length(); i++) {
                float w = bf.getWidthPoint(String.valueOf(s.charAt(i)), size);
                if (largo + w + largPuntini > disponibile) break;
                sb.append(s.charAt(i));
                largo += w;
            }
            s = sb.toString().stripTrailing() + puntini;
        }
        Testo(cb, s, bf, size, c, x, y, Element.ALIGN_LEFT, 0f);
        return x + bf.getWidthPoint(s, size);
    }

    // ─── Caricamento del font e del logo ──────────────────────────────────────────

    /**
     * Carica dal jar le due facce di Noto Sans usate dalla veste grafica e le registra anche in
     * {@link FontFactory}, cosi' {@link #AggiungiHtml(String)} puo' chiedere {@code face="Noto Sans"}.
     * <p>
     * Il {@code registerFamily} non e' decorativo : registrando i due file senza alias la famiglia
     * risultante e' {@code "Noto Sans Regular"} e {@code HTMLWorker} non risolverebbe il grassetto,
     * stampando l'intero testo in bold (o l'intero testo in regular). {@code RandomAccessFileOrArray}
     * accetta un percorso di classpath, quindi i TTF si leggono direttamente da dentro il jar.
     */
    static synchronized void CaricaFont() {
        try {
            if (bfRegular == null) {
                bfRegular = BaseFont.createFont("/Fonts/NotoSans-Regular.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                bfBold    = BaseFont.createFont("/Fonts/NotoSans-Bold.ttf",    BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            }
            if (!fontHtmlRegistrato) {
                FontFactory.register("/Fonts/NotoSans-Regular.ttf");
                FontFactory.register("/Fonts/NotoSans-Bold.ttf");
                FontFactory.register("/Fonts/NotoSans-Italic.ttf");
                FontFactory.getFontImp().registerFamily(FAMIGLIA_HTML, "NotoSans-Regular", "/Fonts/NotoSans-Regular.ttf");
                FontFactory.getFontImp().registerFamily(FAMIGLIA_HTML, "NotoSans-Bold",    "/Fonts/NotoSans-Bold.ttf");
                fontHtmlRegistrato = true;
            }
        } catch (Exception ex) {
            Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, "Font del report non caricato", ex);
        }
    }

    /** Nome famiglia con cui il font e' registrato in FontFactory (minuscolo : la mappa e' case-folded). */
    private static final String FAMIGLIA_HTML = "noto sans";

    /** Il logo sta nel classpath ({@code src/main/resources/logo.png}), non in {@code Immagini/}. */
    static com.lowagie.text.Image LogoApplicazione() {
        try {
            java.net.URL u = Stampe.class.getResource("/logo.png");
            return u == null ? null : com.lowagie.text.Image.getInstance(u);
        } catch (Exception ex) {
            return null;
        }
    }

    // ─── Utilita' di disegno ──────────────────────────────────────────────────────

    static void Testo(PdfContentByte cb, String s, BaseFont bf, float size, Color c,
            float x, float y, int align, float spaziatura) {
        cb.saveState();
        cb.beginText();
        cb.setFontAndSize(bf, size);
        cb.setColorFill(c);
        if (spaziatura > 0) cb.setCharacterSpacing(spaziatura);
        cb.showTextAligned(align, s, x, y, 0);
        cb.setCharacterSpacing(0);
        cb.endText();
        cb.restoreState();
    }

    static void Linea(PdfContentByte cb, float x1, float y1, float x2, float y2, Color c, float w) {
        cb.saveState();
        cb.setColorStroke(c);
        cb.setLineWidth(w);
        cb.moveTo(x1, y1);
        cb.lineTo(x2, y2);
        cb.stroke();
        cb.restoreState();
    }

    static void RigaDato(PdfContentByte cb, String etichetta, String valore, float x, float y, float xFine) {
        Testo(cb, etichetta.toUpperCase(), bfRegular, 7, GRIGIO_TENUE, x, y, Element.ALIGN_LEFT, 1.5f);
        TestoTroncato(cb, valore, bfRegular, CorpoPerLarghezza(valore, bfRegular, 9.5f, 7.5f, xFine - x - 130), NERO, x + 130, y, xFine);
        Linea(cb, x, y - 8, xFine, y - 8, GRIGIO_FILO, 0.6f);
    }

    /**
     * Testata, piede e filigrana del report, disegnati sul canvas a fine pagina.
     * La copertina viene saltata.
     */
    static class CorniceReport extends PdfPageEventHelper {

        final String Quadro;
        final String Anno;
        String Contesto = "";
        /** Riga del contribuente ({@link ProfiliUtente.DatiContribuente#riga()}) stampata nel piede, vuota se non c'è. */
        String Contribuente = "";
        boolean ModuloATuttaPagina = false;
        int PaginaCopertina = 0;
        /** Quello che manca al report ({@link Stampe#ImpostaMancanze}), vuoto se è completo. */
        List<String> Mancano = List.of();
        /** Margini delle pagine (sinistro, destro, alto, basso): quelli predefiniti del documento, su cui sono misurati i moduli. */
        float[] Margini = {36, 36, 36, 36};

        CorniceReport(String Quadro, String Anno) {
            this.Quadro = Quadro;
            this.Anno = Anno;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document doc) {
            int pagina = writer.getPageNumber();
            if (pagina == PaginaCopertina) return;
            try {
                float W = doc.getPageSize().getWidth();
                float H = doc.getPageSize().getHeight();
                Filigrana(writer.getDirectContentUnder(), writer.getDirectContent(), W, H);
                Testata(writer.getDirectContent(), W, H);
                Piede(writer.getDirectContent(), W, pagina);
            } catch (Exception ex) {
                Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
            }
        }

        /**
         * Due filigrane sovrapposte : la fascia verde nel margine sinistro, che il modulo non copre
         * mai, e la scritta diagonale sovrastampata.
         * <p>
         * La scritta <b>deve</b> stare sul canvas sopra ({@code getDirectContent}) con opacita' bassa :
         * i moduli dell'Agenzia sono immagini opache (QuadroW_2023.png e' RGBA con alpha 255 ovunque,
         * gli altri sono JPEG), quindi sotto sparirebbe. Verificata a 300 dpi sui riquadri degli
         * importi : al 4,5 % non intacca la leggibilita' delle cifre.
         */
        void Filigrana(PdfContentByte sotto, PdfContentByte sopra, float W, float H) {
            sotto.saveState();
            sotto.setColorFill(FASCIA_MARGINE);
            sotto.rectangle(0, 0, 22, H);
            sotto.fill();
            sotto.setColorFill(VERDE);
            sotto.rectangle(22, 0, 2.5f, H);
            sotto.fill();
            sotto.restoreState();
            sotto.saveState();
            sotto.beginText();
            sotto.setFontAndSize(bfBold, 7);
            sotto.setColorFill(VERDE_SCURO);
            sotto.setCharacterSpacing(2f);
            sotto.showTextAligned(Element.ALIGN_CENTER, Quadro + " " + Anno, 12, H / 2, 90);
            sotto.setCharacterSpacing(0);
            sotto.endText();
            sotto.restoreState();

            PdfGState gs = new PdfGState();
            gs.setFillOpacity(ModuloATuttaPagina ? 0.028f : 0.045f);
            sopra.saveState();
            sopra.setGState(gs);
            sopra.beginText();
            sopra.setFontAndSize(bfBold, 58);
            sopra.setColorFill(VERDE);
            if (!Mancano.isEmpty()) {
                //più visibile del nome del programma, ma sempre abbastanza chiara da leggerci sotto le cifre
                PdfGState rosso = new PdfGState();
                rosso.setFillOpacity(0.09f);
                sopra.setGState(rosso);
                sopra.setColorFill(ROSSO_ERRORE);
                sopra.setFontAndSize(bfBold, 88);
            }
            sopra.showTextAligned(Element.ALIGN_CENTER, Mancano.isEmpty() ? "GIACENZE CRYPTO" : "INCOMPLETA", W / 2, H / 2, 55);
            sopra.endText();
            sopra.restoreState();
        }

        /** Alta 44 pt dal bordo : sul Quadro RW ne sono disponibili 57,5 prima dell'inchiostro del modulo. */
        void Testata(PdfContentByte cb, float W, float H) {
            com.lowagie.text.Image logo = LogoApplicazione();
            if (logo != null) {
                try {
                    logo.scaleAbsolute(14, 14);
                    logo.setAbsolutePosition(46, H - 38);
                    cb.addImage(logo);
                } catch (Exception ignora) {
                }
            }
            Testo(cb, "GIACENZE CRYPTO", bfBold, 7.5f, GRIGIO_TESTO, 66, H - 33, Element.ALIGN_LEFT, 2.5f);
            if (!Mancano.isEmpty()) Testo(cb, "INCOMPLETA, vedi la copertina", bfBold, 7.5f, ROSSO_ERRORE, 180, H - 33, Element.ALIGN_LEFT, 0f);
            Testo(cb, Contesto, bfRegular, 7.5f, GRIGIO_TENUE, W - 36, H - 33, Element.ALIGN_RIGHT, 0f);
            Linea(cb, 46, H - 44, W - 36, H - 44, VERDE, 0.7f);
        }

        void Piede(PdfContentByte cb, float W, int pagina) {
            Linea(cb, 46, 40, W - 36, 40, new Color(0xE2, 0xE2, 0xE2), 0.6f);
            Testo(cb, "Generato da " + VarStatiche.Titolo + VarStatiche.RiferimentoStampe(),
                    bfRegular, 6.5f, GRIGIO_TENUE, 46, 28, Element.ALIGN_LEFT, 0f);
            Testo(cb, "Pagina " + pagina, bfRegular, 7, GRIGIO_TESTO, W - 36, 28, Element.ALIGN_RIGHT, 0f);
            if (!Contribuente.isEmpty()) {
                Testo(cb, Contribuente, bfRegular, 6.5f, GRIGIO_TENUE, 46, 18, Element.ALIGN_LEFT, 0f);
            }
        }
    }

    /**
     * Tabella nel font del programma: intestazione in grassetto su fondo tenue, ripetuta se la tabella continua
     * sulla pagina dopo. Pensata per i prospetti con la veste grafica ({@link #AttivaVesteProspetto}).
     *
     * @param Larghezze pesi relativi delle colonne, uno per titolo
     * @param ADestra {@code true} per le colonne da allineare a destra (importi), {@code null} = nessuna
     * @param Righe le righe, ognuna con almeno tante celle quanti i titoli
     * @param InGrassetto indici delle righe da scrivere in grassetto (totali), {@code null} = nessuna
     */
    public void AggiungiTabellaReport(String[] Titoli, float[] Larghezze, boolean[] ADestra, List<String[]> Righe,
            java.util.Set<Integer> InGrassetto) {
        CaricaFont();
        Font intestazione = new Font(bfBold, 7.5f, Font.NORMAL, NERO);
        Font normale = new Font(bfRegular, 7.5f, Font.NORMAL, NERO);
        Font grassetto = new Font(bfBold, 7.5f, Font.NORMAL, NERO);
        PdfPTable table = new PdfPTable(Titoli.length);
        table.setWidthPercentage(100);
        table.setWidths(Larghezze);
        table.setHeaderRows(1);
        table.setSpacingAfter(8f);
        for (int c = 0; c < Titoli.length; c++) {
            PdfPCell cell = CellaReport(Titoli[c], intestazione, ADestra != null && ADestra[c]);
            cell.setBackgroundColor(FASCIA_MARGINE);
            table.addCell(cell);
        }
        for (int r = 0; r < Righe.size(); r++) {
            Font f = InGrassetto != null && InGrassetto.contains(r) ? grassetto : normale;
            String[] riga = Righe.get(r);
            for (int c = 0; c < Titoli.length; c++) {
                table.addCell(CellaReport(c < riga.length && riga[c] != null ? riga[c] : "", f,
                        ADestra != null && ADestra[c]));
            }
        }
        doc.add(table);
    }

    /**
     * I numeri in evidenza di una pagina di testo, uno accanto all'altro: il nome, il numero grande e una spiegazione sotto.
     *
     * @param Riquadri per ognuno {@code {nome, numero, spiegazione}}
     */
    public void AggiungiRiquadriReport(List<String[]> Riquadri) {
        if (Riquadri.isEmpty()) return;
        CaricaFont();
        PdfPTable table = new PdfPTable(Riquadri.size());
        table.setWidthPercentage(100);
        table.setSpacingBefore(2f);
        table.setSpacingAfter(4f);
        for (String[] r : Riquadri) {
            PdfPCell cell = new PdfPCell();
            cell.setBorderColor(GRIGIO_FILO);
            cell.setBackgroundColor(FONDO_RIQUADRO);
            cell.setPadding(9f);
            cell.setPaddingTop(4f);
            cell.addElement(new Paragraph(11f, r[0], new Font(bfRegular, 8.5f, Font.NORMAL, GRIGIO_TESTO)));
            cell.addElement(new Paragraph(21f, r[1], new Font(bfBold, 16f, Font.NORMAL, NERO)));
            Paragraph sotto = new Paragraph(10.5f, r[2], new Font(bfRegular, 7.5f, Font.NORMAL, GRIGIO_TESTO));
            sotto.setSpacingBefore(3f);
            cell.addElement(sotto);
            table.addCell(cell);
        }
        doc.add(table);
    }

    /** Il titolo di una sezione dentro una pagina di testo, che resta attaccato a quello che segue. */
    private static Paragraph SottotitoloReport(String Titolo) {
        Paragraph par = new Paragraph(15f, Titolo, new Font(bfBold, 11.5f, Font.NORMAL, NERO));
        par.setSpacingAfter(4f);
        return par;
    }

    /**
     * Una sezione di una pagina di testo per chi non conosce i righi: il titolo, una tabella (facoltativa) in cui la prima colonna ha il nome in grassetto e la sua
     * spiegazione sotto, e un testo (facoltativo). Se ci sta in una pagina non si divide fra due.
     *
     * @param Titoli    i titoli della tabella, vuoto se non c'è
     * @param Larghezze pesi relativi delle colonne, uno per titolo
     * @param Righe     per ognuna {@code {nome, spiegazione, altre colonne...}}
     * @param Importi   le colonne dopo la prima sono importi, da allineare a destra
     * @param ConTotale l'ultima riga è il totale
     * @param Testo     una frase per riga, vuoto se non c'è
     */
    public void AggiungiSezioneReport(String Titolo, String[] Titoli, float[] Larghezze, List<String[]> Righe, boolean Importi, boolean ConTotale, String Testo) {
        CaricaFont();
        //una cella senza bordo tiene insieme titolo, tabella e testo
        PdfPCell tutto = new PdfPCell();
        tutto.setBorder(Rectangle.NO_BORDER);
        tutto.setPadding(0f);
        tutto.setPaddingBottom(8f);
        tutto.addElement(SottotitoloReport(Titolo));
        if (Titoli.length > 0) {
            PdfPTable table = new PdfPTable(Titoli.length);
            table.setWidthPercentage(100);
            table.setWidths(Larghezze);
            table.setHeaderRows(1);
            table.setSpacingAfter(5f);
            for (int c = 0; c < Titoli.length; c++) {
                PdfPCell cell = CellaReport(Titoli[c], new Font(bfBold, 8f, Font.NORMAL, NERO), Importi && c > 0);
                cell.setBackgroundColor(FASCIA_MARGINE);
                cell.setPadding(4f);
                table.addCell(cell);
            }
            for (int r = 0; r < Righe.size(); r++) {
                String[] riga = Righe.get(r);
                boolean totale = ConTotale && r == Righe.size() - 1;
                for (int c = 0; c < Titoli.length; c++) {
                    PdfPCell cell = new PdfPCell();
                    cell.setBorderColor(GRIGIO_FILO);
                    cell.setPadding(4f);
                    cell.setPaddingTop(1f);
                    Paragraph p = new Paragraph(11f, FunzioniDate.DataItaliana(riga[c == 0 ? 0 : c + 1]), new Font(totale || c == 0 ? bfBold : bfRegular, 8.5f, Font.NORMAL, NERO));
                    if (Importi && c > 0) p.setAlignment(Element.ALIGN_RIGHT);
                    cell.addElement(p);
                    if (c == 0 && !riga[1].isEmpty()) cell.addElement(new Paragraph(10f, FunzioniDate.DataItaliana(riga[1]), new Font(bfRegular, 7.5f, Font.NORMAL, GRIGIO_TESTO)));
                    table.addCell(cell);
                }
            }
            tutto.addElement(table);
        }
        if (!Testo.isEmpty()) {
            for (String frase : Testo.split("\n")) {
                Paragraph p = new Paragraph(12f, frase, new Font(bfRegular, 8.5f, Font.NORMAL, GRIGIO_TESTO));
                p.setSpacingAfter(1.5f);
                tutto.addElement(p);
            }
        }
        PdfPTable insieme = new PdfPTable(1);
        insieme.setWidthPercentage(100);
        insieme.setSplitLate(true);
        insieme.setSpacingBefore(4f);
        insieme.addCell(tutto);
        doc.add(insieme);
    }

    private static PdfPCell CellaReport(String Testo, Font f, boolean ADestra) {
        PdfPCell cell = new PdfPCell(new Phrase(FunzioniDate.DataItaliana(Testo), f));
        cell.setBorderColor(GRIGIO_FILO);
        cell.setPadding(3f);
        cell.setHorizontalAlignment(ADestra ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
        return cell;
    }

    /**
     * Paragrafo nel font del programma, per i prospetti con la veste grafica.
     *
     * @param Grassetto {@code true} per un sottotitolo
     * @param Dimensione corpo in punti
     */
    public void AggiungiParagrafoReport(String Testo, boolean Grassetto, float Dimensione) {
        CaricaFont();
        Paragraph par = new Paragraph(Testo, new Font(Grassetto ? bfBold : bfRegular, Dimensione, Font.NORMAL,
                Grassetto ? NERO : GRIGIO_TESTO));
        par.setSpacingBefore(Grassetto ? 6f : 0f);
        par.setSpacingAfter(4f);
        doc.add(par);
    }

    public void AggiungiTabella(String[] Titoli,List<String[]> Dettagli){
      Font font = new Font(Font.HELVETICA, 10, Font.BOLD);
      int NumeroColonne=Titoli.length;
      PdfPTable table = new PdfPTable(NumeroColonne);
      table.setWidthPercentage(100);
      //setto le larghezze delle colonne
      float[] larghezzacelle=new float[NumeroColonne];
      for (int i=0;i<NumeroColonne;i++){
          larghezzacelle[i]=6.0f;
      }
      //scrivo la riga dei titoli
      table.setWidths(larghezzacelle);
      PdfPCell cell = new PdfPCell();
      for (int i=0;i<NumeroColonne;i++){
          cell.setPhrase(new Phrase(Titoli[i], font));
          table.addCell(cell);
      }
      //scrivo la riga tabella
      font = new Font(Font.COURIER, 8, Font.NORMAL); 
      
      for(int i= 0; i < Dettagli.size(); i++){
          String Dati[]=Dettagli.get(i);
          if (Dati.length>=NumeroColonne)
          {
              for(int h= 0; h < NumeroColonne; h++){
                cell.setPhrase(new Phrase(FunzioniDate.DataItaliana(Dati[h]), font));
                //System.out.println(Dati[h]);
                table.addCell(cell);
              }
          }
          
      }
      doc.add(table);
      
      
     }
    
    /**
     * Aggiunge al PDF un blocco di contenuto HTML, convertito tramite {@link HTMLWorker}.
     * @param html markup HTML da aggiungere al documento
     */
    public void AggiungiHtml(String html){
          try {
              //Con la veste grafica attiva le note escono nel font del programma invece che in
              //Courier. La sostituzione e' qui e non nei chiamanti perche' le stringhe HTML sono
              //sparse in Principale e tutte scritte con la stessa face : un punto solo da tenere
              //allineato, e chi non attiva la veste non vede alcuna differenza.
              //Le due grafie con e senza spazio dopo la virgola sono entrambe presenti in Principale.
              if (cornice!=null) html=html.replaceAll("face=\"Courier New,\\s*Courier,\\s*mono\"", "face=\"Noto Sans\"");
              ArrayList<Element> htmlContetList = HTMLWorker.parseToList(new StringReader(html), null);
              Paragraph paragraph = new Paragraph();
              for (Element element : htmlContetList) {
              paragraph.add(element);
              }
              doc.add(paragraph);
          } catch (IOException ex) {
              Logger.getLogger(Stampe.class.getName()).log(Level.SEVERE, null, ex);
          }
             
    }
    
    /**
     * Aggiunge al PDF un paragrafo di testo semplice (font Courier), allineato a sinistra.
     * @param Testo testo da aggiungere
     * @param intfont stile del font (es. {@link Font#NORMAL}, {@link Font#BOLD})
     * @param size dimensione del font in punti
     */
    public void AggiungiTesto(String Testo, int intfont, float size) {
        //Element e =new Element(Testo,FontFactory.getFont(FontFactory.COURIER,size, intfont));
        Paragraph par = new Paragraph();
        par.setAlignment(Element.ALIGN_LEFT);
        par.add(new Chunk(Testo, FontFactory.getFont(FontFactory.COURIER, size, intfont)));              
        doc.add(par);
        //par.add(new Chunk(Testo,FontFactory.getFont(FontFactory.COURIER,size, intfont)));
        //  Paragraph par = new Paragraph(Testo,FontFactory.getFont(FontFactory.COURIER,size, intfont));

    }
    
    /**
     * Come {@link #AggiungiTesto}, ma con il paragrafo centrato orizzontalmente.
     * @param Testo testo da aggiungere
     * @param intfont stile del font (es. {@link Font#NORMAL}, {@link Font#BOLD})
     * @param size dimensione del font in punti
     */
    public void AggiungiTestoCentrato(String Testo,int intfont,float size){
              Paragraph par = new Paragraph(Testo,FontFactory.getFont(FontFactory.COURIER,size, intfont));
              par.setAlignment(Element.ALIGN_CENTER);
              doc.add(par);

 
     }






}
