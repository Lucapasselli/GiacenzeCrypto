package com.giacenzecrypto.giacenze_crypto;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.FinalText;
import com.lowagie.text.pdf.parser.ParsedText;
import com.lowagie.text.pdf.parser.ParsedTextImpl;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.lowagie.text.pdf.parser.TextAssembler;
import com.lowagie.text.pdf.parser.Word;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Il testo di un PDF, pagina per pagina e riga per riga. Gli spazi si ricavano dalla distanza fra i pezzi: l'estrattore di OpenPDF ne mette uno fra un pezzo e l'altro e spezza le parole
 * («appl icaz ione»), e mette tutta la pagina in una riga sola. Le tabelle non si ricostruiscono: di loro resta il testo, cella dopo cella (27/12/2026).
 */
final class LettorePdf implements TextAssembler {

    /** Quanto due pezzi devono essere lontani perché in mezzo ci sia uno spazio, in parti dell'altezza della riga e della larghezza di uno spazio. Misurati contro pdftotext sull'archivio. */
    private static final float DISTANZA = 0.2f, PARTE_DI_SPAZIO = 0.6f;

    private record Pezzo(String testo, float da, float a, float y, float alto, float spazio, boolean stacca) {
    }

    private final List<Pezzo> pezzi = new ArrayList<>();

    private LettorePdf() {
    }

    /** @param file il contenuto del PDF: mai il percorso, che su Windows terrebbe il file bloccato */
    static List<String> Pagine(byte[] file) throws IOException {
        List<String> l = new ArrayList<>();
        try (PdfReader r = new PdfReader(file)) {
            for (int i = 1; i <= r.getNumberOfPages(); i++) {
                LettorePdf a = new LettorePdf();
                new PdfTextExtractor(r, a).getTextFromPage(i);
                l.add(a.Testo());
            }
        }
        return l;
    }

    private void Aggiungi(ParsedTextImpl t, boolean stacca) {
        String s = t.getText();
        if (s == null || s.isEmpty()) return;
        float alto = Math.abs(t.getAscent()) + Math.abs(t.getDescent());
        pezzi.add(new Pezzo(s, t.getStartPoint().get(0), t.getEndPoint().get(0), t.getStartPoint().get(1), alto <= 0 ? 8 : alto, t.getSingleSpaceWidth(), stacca));
    }

    private String Testo() {
        StringBuilder b = new StringBuilder();
        Pezzo p = null;
        for (Pezzo q : pezzi) {
            if (p != null) {
                float alto = Math.max(p.alto, q.alto), giu = p.y - q.y, salto = q.da - p.a;
                //una riga vuota dove c'è più di un'interlinea, o dove si torna in alto (una nota, un'altra colonna)
                if (Math.abs(giu) > alto * 0.5f) b.append(giu > alto * 1.9f || giu < 0 ? "\n\n" : "\n");
                else if (salto > alto * 6) b.append('\n');
                else if ((q.stacca || salto > Math.max(alto * DISTANZA, q.spazio * PARTE_DI_SPAZIO)) && !Spazio(b, q.testo)) b.append(' ');
            }
            b.append(q.testo);
            p = q;
        }
        return b.toString().replaceAll("[ \\t\\u00a0]+", " ").replaceAll(" ?\\n ?", "\n");
    }

    private static boolean Spazio(StringBuilder prima, String dopo) {
        return prima.length() == 0 || Character.isWhitespace(prima.charAt(prima.length() - 1)) || dopo.startsWith(" ");
    }

    @Override
    public void process(ParsedText t, String contesto) {
        boolean primo = true;
        for (Word w : t.getAsPartialWords()) {
            Aggiungi(w, !primo || w.breakBefore());
            primo = false;
        }
    }

    @Override
    public void process(Word t, String contesto) {
        Aggiungi(t, t.breakBefore());
    }

    @Override
    public void process(FinalText t, String contesto) {
        //il testo si raccoglie dai pezzi
    }

    @Override
    public void renderText(FinalText t) {
        //idem
    }

    @Override
    public void renderText(ParsedTextImpl t) {
        //idem
    }

    @Override
    public FinalText endParsingContext(String contesto) {
        return new FinalText("");
    }

    @Override
    public String getWordId() {
        return "";
    }

    @Override
    public void setPage(int pagina) {
        //una istanza per pagina
    }

    @Override
    public void reset() {
        //idem
    }
}
