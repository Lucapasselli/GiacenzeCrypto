package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Scheda «Versamenti» di Dichiarazioni, scritta a mano: in cima le scadenze, poi una sezione per anno d'imposta con da dove vengono gli
 * importi, che cosa si versa con il modello F24 e i versamenti già fatti (a sezioni dal 22/12/2026). Informativa: legge le dichiarazioni
 * archiviate e scrive solo gli importi e i versamenti che l'utente scrive qui. Le regole sono in {@link Principale_Versamenti}, quello che
 * si mostra in {@link Principale_VersamentiVista}, le sezioni in {@link PannelloASezioni}.
 */
public class GUI_Versamenti_Pannello extends PannelloASezioni {

    private static final long serialVersionUID = 1L;

    /** La chiave della sezione dei versamenti che non corrispondono a nessuna riga. */
    private static final String ALTRI = "altri";

    private final IntConsumer ApriRiporti;
    /** Le sezioni dell'ultima lettura: sono quelle che i pulsanti usano. */
    private List<Principale_VersamentiVista.Anno> Ultimi = List.of();

    /**
     * @param apriRiporti porta alla scheda Riporti sull'anno dato
     */
    public GUI_Versamenti_Pannello(IntConsumer apriRiporti) {
        super("Versamenti", DocumentiAiuto.VERSAMENTI, "Rilegge le dichiarazioni archiviate, gli importi e i versamenti");
        this.ApriRiporti = apriRiporti;
    }

    /** Apre la sezione di un anno e la porta a vista, chiamata dalle altre schede. */
    void ImpostaAnno(int anno) {
        Mostra(String.valueOf(anno));
    }

    /** @return le sezioni dell'ultima lettura: serve alle prove */
    List<Principale_VersamentiVista.Anno> Anni() {
        return Ultimi;
    }

    @Override
    protected void Costruisci() {
        Principale_MieDichiarazioni.Dati dati = Principale_MieDichiarazioni.Leggi(Oggi());
        Principale_DichiarazioneAnno.AggiornaPdf(dati);
        Ultimi = Principale_VersamentiVista.Leggi(dati);
        Aggiungi(Descrizione());
        List<Principale_VersamentiVista.Scadenza> scadenze = Principale_VersamentiVista.Scadenze(Ultimi, Oggi());
        if (!scadenze.isEmpty()) Aggiungi(Scadenze(scadenze));
        //Nasce aperta la sezione più recente in cui resta qualcosa da versare
        Integer daAprire = null;
        for (Principale_VersamentiVista.Anno a : Ultimi) {
            if (daAprire == null && a.Resta().signum() > 0) daAprire = a.anno();
        }
        for (Principale_VersamentiVista.Anno a : Ultimi) Aggiungi(SezioneAnno(a, daAprire != null && daAprire == a.anno()));
        List<Principale_Versamenti.Versamento> altri = Principale_VersamentiVista.SenzaRiga(Ultimi, dati.versamenti());
        if (!altri.isEmpty()) Aggiungi(SezioneAltri(altri));
    }

    /** I versamenti che nessun anno mostra: senza, uno con l'anno di riferimento sbagliato non si potrebbe né vedere né correggere. */
    private SezioneEspandibile SezioneAltri(List<Principale_Versamenti.Versamento> altri) {
        SezioniUI.Corpo c = new SezioniUI.Corpo(1);
        c.Intera(SezioniUI.Nota("Il codice e l'anno di riferimento di questi versamenti non corrispondono a nessuna riga degli anni dal " + Principale_Versamenti.ANNO_MINIMO
                + " al " + Principale_Versamenti.ANNO_MASSIMO + ".\nSe sono sbagliati si correggono con Modifica."), 0, 0, 6);
        c.Intera(Pagamenti(ALTRI, altri, List.of()), 0, 0, 4);
        return Sezione(ALTRI, SezioniUI.Titolo("Versamenti senza una riga", altri.size() == 1 ? "Un versamento da controllare" : altri.size() + " versamenti da controllare"), null, c, true);
    }

    /** La descrizione della scheda, chiusa finché l'utente non la apre. */
    private SezioneEspandibile Descrizione() {
        SezioniUI.Corpo c = new SezioniUI.Corpo(1);
        c.Intera(GUI_Dashboard.TestoACapo("Questa scheda dice quanto si versa con il modello F24 per le imposte sulle cripto-attività, entro quando, e che cosa resta."
                + "\nGli importi partono dalle dichiarazioni archiviate e dai righi che scrivi tu, i versamenti già fatti si tolgono da quello che è dovuto."), 0, 0, 2);

        c.Intera(SezioniUI.Sottotitolo("Da dove vengono gli importi"), 12, 0, 2);
        c.Punto("•", "Il bollo dell'anno è il totale IC del W/RW archiviato, e su quello si calcolano anche gli acconti dell'anno dopo.");
        c.Punto("•", "L'imposta sulle plusvalenze (rigo RT90) e quella sui redditi finanziari, per esempio i derivati (rigo RT74), le scrivi tu dalla dichiarazione presentata.\nLa scheda Riporti le calcola e le può scrivere qui.");
        c.Punto("•", "Il credito del bollo dell'anno prima (RW8 colonna 2) e la parte già usata con il modello F24 (colonna 3) le scrivi tu.\nPer la colonna 2 la scheda ha una proposta, che parte dal W/RW dell'anno prima.");
        c.Punto("•", "Accanto a ogni importo l'icona Info spiega il rigo.\nModifica lo corregge, e un campo lasciato vuoto cancella il valore scritto.");

        c.Intera(SezioniUI.Sottotitolo("Gli stati"), 12, 0, 2);
        c.Stato("Da versare", SezioniUI.Colore.BLU, "La scadenza non è ancora passata.");
        c.Stato("Con lo 0,40%", SezioniUI.Colore.ARANCIO, "La scadenza è passata da meno di 30 giorni: si versa ancora aggiungendo lo 0,40%.\nVale per i saldi e per il primo acconto, non per il secondo acconto di novembre.");
        c.Stato("Oltre la scadenza", SezioniUI.Colore.ROSSO, "Anche quel termine è passato e risulta un residuo.\nSe il versamento è stato fatto basta scriverlo, altrimenti Prepara l'F24 calcola il ravvedimento.");
        c.Stato("Versato", SezioniUI.Colore.VERDE, "I versamenti scritti qui coprono l'importo dovuto.");
        c.Stato("Versato in più", SezioniUI.Colore.BLU, "I versamenti scritti qui superano l'importo dovuto.");
        c.Stato("Non dovuto", SezioniUI.Colore.GRIGIO, "Per questo rigo non c'è niente da versare.");
        c.Stato("Da definire", SezioniUI.Colore.GRIGIO, "Manca un dato, oppure il residuo è sotto il minimo di un rigo del modello F24.\nLa riga sotto dice quale.");

        c.Intera(SezioniUI.Sottotitolo("Come si scrive un versamento"), 12, 0, 2);
        c.Punto("1.", "Prepara l'F24 crea il PDF del modello con i righi da versare, sopra il modulo ufficiale.\nPer un rigo in ritardo calcola anche la maggiorazione o il ravvedimento.");
        c.Punto("2.", "Dopo il pagamento premi Ho pagato accanto alla riga: codice, anno e importo sono già scritti.\nControlla il giorno, perché da quello dipende la maggiorazione dello 0,40%.");
        c.Punto("3.", "Se vuoi collega la quietanza, che resta conservata tra i documenti e nei backup.");
        c.Punto("4.", "Aggiungi un versamento serve per quelli che non corrispondono a una riga da versare, per esempio un acconto versato in due volte.");

        c.Intera(SezioniUI.Sottotitolo("Da sapere"), 12, 0, 2);
        c.Punto("•", "La maggiorazione dello 0,40% compresa in un versamento non conta come imposta versata.");
        c.Punto("•", "Non sono considerati le compensazioni nel modello F24, il metodo previsionale, le rate, il prospetto 730-3 del modello 730 e l'IVAFE.");
        c.Punto("•", "La scheda copre gli anni dal " + Principale_Versamenti.ANNO_MINIMO + " al " + Principale_Versamenti.ANNO_MASSIMO + ".\nNon cambia i movimenti né le dichiarazioni già presentate. I PDF di quelle in preparazione seguono quello che scrivi qui.");
        c.Punto("•", "Il programma non dà consulenza fiscale.\nPrima di un versamento conviene riscontrare gli importi con un professionista.\nIl manuale completo si apre con Guida, in alto.");
        return Sezione("descrizione", SezioniUI.Titolo("Come funziona questa scheda", "Da dove vengono gli importi, che cosa vogliono dire gli stati e come si scrive un versamento"), null, c, false);
    }

    // ------------------------------------------------------------------------------------------------ scadenze
    private static JPanel Scadenze(List<Principale_VersamentiVista.Scadenza> scadenze) {
        JPanel p = new JPanel(new BorderLayout(0, 6)) {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Dimension getMaximumSize() {
                return new java.awt.Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        p.setOpaque(false);
        JPanel titolo = SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Sottotitolo(scadenze.get(0).Passata() ? "Scadenze" : "Prossime scadenze"));
        p.add(titolo, BorderLayout.NORTH);
        p.add(SezioniUI.Affiancati(2, 8, scadenze.stream().map(GUI_Versamenti_Pannello::SchedaScadenza).toArray(JComponent[]::new)), BorderLayout.CENTER);
        return p;
    }

    private static JComponent SchedaScadenza(Principale_VersamentiVista.Scadenza s) {
        JPanel p = SezioniUI.Riquadro();
        JPanel sx = new JPanel();
        sx.setOpaque(false);
        sx.setLayout(new BoxLayout(sx, BoxLayout.Y_AXIS));
        String quando = s.Passata() ? "da " + (-s.giorni()) + (s.giorni() == -1 ? " giorno" : " giorni")
                : s.giorni() == 0 ? "oggi" : s.giorni() == 1 ? "domani" : "fra " + s.giorni() + " giorni";
        SezioniUI.Colore colore = s.Passata() ? SezioniUI.Colore.ROSSO : s.giorni() <= 30 ? SezioniUI.Colore.ARANCIO : SezioniUI.Colore.BLU;
        JPanel riga = SezioniUI.Fila(FlowLayout.LEFT, 8, SezioniUI.Grassetto(s.Passata() ? "Oltre la scadenza" : "Entro il " + s.entro().format(GUI_VersamentoF24.FORMATO_DATA), 1f),
                SezioniUI.Pillola(quando, colore), MascheraUI.EtichettaPiccola("dichiarazione del " + s.anno()));
        riga.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        for (JComponent c : new JComponent[]{riga, GUI_Dashboard.TestoACapo(s.cosa()), SezioniUI.Nota(s.nota())}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            if (sx.getComponentCount() > 0) sx.add(Box.createVerticalStrut(3));
            sx.add(c);
        }
        p.add(sx, BorderLayout.CENTER);
        JPanel dx = new JPanel(new GridBagLayout());
        dx.setOpaque(false);
        dx.add(SezioniUI.Grassetto(SezioniUI.ConSimbolo(s.importo()), 5f));
        p.add(dx, BorderLayout.EAST);
        return p;
    }

    // ------------------------------------------------------------------------------------------------ anno
    private static SezioniUI.Colore ColoreAnno(Principale_VersamentiVista.Stato s) {
        return switch (s) {
            case SCADUTO -> SezioniUI.Colore.ROSSO;
            case DA_VERSARE -> SezioniUI.Colore.ARANCIO;
            case MANCA_UN_DATO -> SezioniUI.Colore.BLU;
            case TUTTO_VERSATO -> SezioniUI.Colore.VERDE;
            case NIENTE, MANCA_DICHIARAZIONE -> SezioniUI.Colore.GRIGIO;
        };
    }

    private static SezioniUI.Colore ColoreRiga(Principale_Versamenti.Stato s) {
        return switch (s) {
            case DA_VERSARE, IN_CREDITO -> SezioniUI.Colore.BLU;
            case IN_PROROGA -> SezioniUI.Colore.ARANCIO;
            case SCADUTO -> SezioniUI.Colore.ROSSO;
            case VERSATO -> SezioniUI.Colore.VERDE;
            case NON_DOVUTO, DA_DEFINIRE -> SezioniUI.Colore.GRIGIO;
        };
    }

    private SezioneEspandibile SezioneAnno(Principale_VersamentiVista.Anno a, boolean apertaDiPartenza) {
        JPanel sinistra = SezioniUI.Testa(String.valueOf(a.anno()), Principale_VersamentiVista.Riassunto(a),
                SezioniUI.Pillola(a.stato().testo, ColoreAnno(a.stato())), MascheraUI.EtichettaPiccola("si versa nel " + (a.anno() + 1)));
        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0));
        if (a.stato() != Principale_VersamentiVista.Stato.MANCA_DICHIARAZIONE) {
            boolean resta = a.Resta().signum() > 0;
            destra.add(SezioniUI.Numero("Dovuto", a.Dovuto(), null));
            destra.add(SezioniUI.Numero("Versato", a.Versato(), null));
            destra.add(SezioniUI.Numero("Resta", a.Resta(), resta ? SezioniUI.Colore.ARANCIO : null));
            if (resta) {
                JButton Prepara = SezioniUI.Bottone("Prepara l'F24", "PDF", "Crea il PDF del modello F24 con i righi da versare, sopra il modulo ufficiale");
                Prepara.addActionListener(e -> new GUI_PreparaF24(Proprietario(), a.anno(), a.righe(), Oggi()).setVisible(true));
                destra.add(Prepara);
            }
        }

        SezioniUI.Corpo c = new SezioniUI.Corpo(1);
        c.Intera(SezioniUI.Sottotitolo("Da dove vengono gli importi"), 0, 0, 4);
        c.Intera(Importi(a), 0, 0, 0);
        c.Intera(SezioniUI.Sottotitolo("Che cosa si versa con il modello F24"), 14, 0, 4);
        c.Intera(Righe(a), 0, 0, 0);
        c.Intera(SezioniUI.Sottotitolo("Versamenti già fatti"), 14, 0, 4);
        c.Intera(Pagamenti(a), 0, 0, 0);
        JButton Nuovo = SezioniUI.Bottone("Aggiungi un versamento", "Nuovo", "Scrive un versamento già fatto con il modello F24");
        Nuovo.addActionListener(e -> Nuovo(a.anno(), null));
        JButton Riporti = SezioniUI.Bottone("Apri Riporti", "Documento", "Porta alla scheda Riporti, che calcola l'imposta dell'anno e le minusvalenze da usare");
        Riporti.addActionListener(e -> ApriRiporti.accept(a.anno()));
        c.Intera(SezioniUI.Fila(FlowLayout.LEFT, 8, Nuovo, Riporti), 12, 4, 0);
        return Sezione(String.valueOf(a.anno()), sinistra, destra, c, apertaDiPartenza);
    }

    /** I righi da cui partono gli importi: nome in parole semplici, rigo, valore, spiegazione e quello che si può fare. */
    private JPanel Importi(Principale_VersamentiVista.Anno a) {
        int anno = a.anno();
        Principale_Versamenti.Dati d = a.dati();
        SezioniUI.Corpo c = new SezioniUI.Corpo(5);
        RigaImporto(c, anno, "Imposta sulle plusvalenze", SpiegazioniRighi.Voce.RT90, d.rt90(),
                Modifica(d.rt90(), () -> Scrivi(anno, "Imposta sulle plusvalenze", SpiegazioniRighi.Voce.RT90, VersamentiF24.CHIAVE_RT90, d.rt90())));
        //il quadro del 2023 ha un'altra numerazione per i redditi finanziari, e la scheda Riporti non lo calcola
        if (Principale_RedditiFinanziari.AnnoCalcolabile(anno) || d.rt74() != null) {
            RigaImporto(c, anno, "Imposta sui redditi finanziari", SpiegazioniRighi.Voce.RT74, d.rt74(),
                    Modifica(d.rt74(), () -> Scrivi(anno, "Imposta sui redditi finanziari", SpiegazioniRighi.Voce.RT74, VersamentiF24.CHIAVE_RT74, d.rt74())));
        }
        RigaImporto(c, anno, "Bollo dell'anno", SpiegazioniRighi.Voce.RW8_COL1, d.rw8Colonna1(),
                MascheraUI.EtichettaPiccola("  " + (d.rw8Colonna1() == null ? "manca il W/RW archiviato" : "dal W/RW archiviato, " + FunzioniDate.DataItaliana(d.fonteRW()))));
        if (anno > Principale_Versamenti.ANNO_MINIMO || d.rw8Colonna2() != null) {
            JPanel azioni = SezioniUI.Fila(FlowLayout.LEFT, 2, Modifica(d.rw8Colonna2(),
                    () -> Scrivi(anno, "Credito del bollo dell'anno prima", SpiegazioniRighi.Voce.RW8_COL2, VersamentiF24.CHIAVE_RW8_COL2, d.rw8Colonna2())));
            boolean conCredito = a.creditoPrima() != null && a.creditoPrima().signum() > 0;
            boolean proposta = a.proposta() != null && a.proposta().importo() != null && (conCredito || d.rw8Colonna2() == null);
            if (proposta) {
                //già scritta: resta la strada per cambiare la parte chiesta a rimborso
                boolean giaUsata = d.rw8Colonna2() != null && d.rw8Colonna2().compareTo(a.proposta().importo()) == 0;
                azioni.add(giaUsata ? SezioniUI.Leggero("Cambia il rimborso", "Modifica", "Il credito scritto è quello proposto: qui si cambia la parte chiesta a rimborso in RX27 colonna 4", () -> UsaProposta(a))
                        : SezioniUI.Leggero("Usa la proposta: " + SezioniUI.ConSimbolo(a.proposta().importo()), "Conferma",
                                "Scrive come colonna 2 il credito dell'anno prima, meno la parte chiesta a rimborso", () -> UsaProposta(a)));
            }
            RigaImporto(c, anno, "Credito del bollo dell'anno prima", SpiegazioniRighi.Voce.RW8_COL2, d.rw8Colonna2(), azioni);
            //la nota serve quando c'è un credito da valutare o quando manca il dato da cui ricavarlo, non per dire che è zero
            boolean daDire = conCredito || (d.rw8Colonna2() == null && a.proposta() != null && a.proposta().importo() == null);
            if (daDire && a.proposta() != null) c.Intera(SezioniUI.Nota(a.proposta().nota().replace(". ", ".\n")), 0, 24, 4);
        }
        //la parte già usata ha senso solo se c'è un credito
        if (d.rw8Colonna3() != null || (d.rw8Colonna2() != null && d.rw8Colonna2().signum() > 0)) {
            RigaImporto(c, anno, "Parte del credito già usata in F24", SpiegazioniRighi.Voce.RW8_COL3, d.rw8Colonna3(), Modifica(d.rw8Colonna3(),
                    () -> Scrivi(anno, "Parte del credito già usata in F24", SpiegazioniRighi.Voce.RW8_COL3, VersamentiF24.CHIAVE_RW8_COL3, d.rw8Colonna3())));
        }
        if (anno > Principale_Versamenti.ANNO_MINIMO) {
            RigaImporto(c, anno, "Acconti del bollo già versati", SpiegazioniRighi.Voce.RW8_COL4,
                    Principale_Versamenti.AccontiBollo(VersamentiF24.Leggi(), anno), MascheraUI.EtichettaPiccola("  dai versamenti scritti nella sezione del " + (anno - 1)));
        }
        return c;
    }

    private static void RigaImporto(SezioniUI.Corpo c, int anno, String nome, SpiegazioniRighi.Voce voce, BigDecimal valore, Component azione) {
        String rigo = SpiegazioniRighi.Nome(voce, anno);
        c.Riga(2, Set.of(2), new JLabel(nome), MascheraUI.EtichettaPiccola(rigo),
                valore == null ? MascheraUI.EtichettaPiccola("non scritto") : new JLabel(SezioniUI.ConSimbolo(valore)),
                InfoRigo.Icona(nome + ", " + rigo, SpiegazioniRighi.Testo(voce, anno)), azione);
    }

    private static JButton Modifica(BigDecimal valore, Runnable azione) {
        return valore == null ? SezioniUI.Leggero("Scrivi", "Modifica", "Scrive questo importo dalla dichiarazione presentata", azione)
                : SezioniUI.Leggero("Modifica", "Modifica", "Corregge o cancella questo importo", azione);
    }

    /**
     * Le righe del modello F24. Sotto una riga da definire o versata in più c'è il motivo, una volta sola se è lo stesso della riga dopo;
     * per quelle in ritardo c'è una frase sola in fondo. Il resto sta nell'icona Info.
     */
    private JPanel Righe(Principale_VersamentiVista.Anno a) {
        Set<Integer> destra = Set.of(5, 6, 7);
        SezioniUI.Corpo c = new SezioniUI.Corpo(9);
        List<JLabel> titoli = new ArrayList<>();
        for (String t : new String[]{"Stato", "Imposta", "Codice", "Anno", "Entro il", "Dovuto", "Versato", "Resta"}) titoli.add(MascheraUI.EtichettaPiccola(t));
        titoli.get(2).setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.CODICE_TRIBUTO, a.anno())));
        titoli.get(3).setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.ANNO_RIFERIMENTO, a.anno())));
        titoli.get(6).setToolTipText("I versamenti scritti qui con quel codice e quell'anno, senza la maggiorazione dello 0,40%");
        titoli.add(new JLabel(" "));
        c.Riga(2, destra, titoli.toArray(Component[]::new));
        c.Filo();
        for (int i = 0; i < a.righe().size(); i++) {
            Principale_Versamenti.Riga r = a.righe().get(i);
            String nome = Principale_VersamentiVista.Maiuscola(Principale_VersamentiVista.Nome(r, a.righe()));
            boolean siVersa = Principale_VersamentiVista.SiVersa(r);
            String resta = SezioniUI.ConSimbolo(r.residuo());
            c.Riga(3, destra, SezioniUI.Pillola(Principale_VersamentiVista.StatoBreve(r.stato()), ColoreRiga(r.stato())),
                    SezioniUI.Fila(FlowLayout.LEFT, 4, new JLabel(nome), InfoRigo.Icona(nome + ", codice " + r.voce().codice, SpiegazioneRiga(r))),
                    new JLabel(r.voce().codice), new JLabel(String.valueOf(r.annoRiferimento())),
                    new JLabel(Principale_VersamentiVista.Entro(r).format(GUI_VersamentoF24.FORMATO_DATA)),
                    r.dovuto() == null ? MascheraUI.EtichettaPiccola("da definire") : new JLabel(SezioniUI.ConSimbolo(r.dovuto())),
                    new JLabel(SezioniUI.ConSimbolo(r.versato())), siVersa ? SezioniUI.Grassetto(resta, 0) : new JLabel(resta),
                    siVersa ? SezioniUI.Leggero("Ho pagato", "Conferma", "Scrive il versamento di questa riga, con codice, anno e importo già pronti", () -> Nuovo(a.anno(), r))
                            : new JLabel(" "));
            String nota = Motivo(r);
            if (!nota.isBlank() && (i == a.righe().size() - 1 || !nota.equals(Motivo(a.righe().get(i + 1))))) c.Intera(SezioniUI.Nota(nota), 0, 24, 4);
        }
        List<String> inRitardo = new ArrayList<>();
        a.righe().stream().filter(r -> r.stato() == Principale_Versamenti.Stato.IN_PROROGA).findFirst().ifPresent(r -> inRitardo.add(
                "Le righe con lo 0,40% si versano entro il " + r.scadenzaLunga().format(GUI_VersamentoF24.FORMATO_DATA)
                + " con la maggiorazione, che non è compresa nella colonna Resta.\nHo pagato e Prepara l'F24 la aggiungono."));
        if (a.stato() == Principale_VersamentiVista.Stato.SCADUTO) {
            inRitardo.add("Per le righe oltre la scadenza, se hai già versato scrivilo con Ho pagato, altrimenti Prepara l'F24 calcola il ravvedimento.");
        }
        if (!inRitardo.isEmpty()) c.Intera(SezioniUI.Nota(String.join("\n", inRitardo)), 6, 12, 0);
        return c;
    }

    private static String Motivo(Principale_Versamenti.Riga r) {
        return r.stato() == Principale_Versamenti.Stato.IN_CREDITO || r.stato() == Principale_Versamenti.Stato.DA_DEFINIRE ? r.nota().trim() : "";
    }

    /** Che cosa versa una riga, come si compilano i campi del modello e da dove viene l'importo di questo anno. */
    private static String SpiegazioneRiga(Principale_Versamenti.Riga r) {
        String codice = SpiegazioniRighi.Codice(r.voce().codice);
        return codice + "\nNel campo anno di riferimento va " + r.annoRiferimento() + "."
                + (codice.contains("rateazione") ? "" : r.voce().rateazione.isEmpty() ? "\nIl campo rateazione non si compila." : "\nNel campo rateazione va " + r.voce().rateazione + ", cioè un versamento senza rate.")
                + (r.nota().isBlank() ? "" : "\nPer questo anno: " + r.nota());
    }

    private JPanel Pagamenti(Principale_VersamentiVista.Anno a) {
        return Pagamenti(String.valueOf(a.anno()), a.versamenti(), a.righe());
    }

    private JPanel Pagamenti(String sezione, List<Principale_Versamenti.Versamento> versamenti, List<Principale_Versamenti.Riga> righe) {
        SezioniUI.Corpo c = new SezioniUI.Corpo(7);
        if (versamenti.isEmpty()) {
            c.Intera(SezioniUI.Nota("Per questo anno non è scritto nessun versamento."), 0, 12, 0);
            return c;
        }
        for (Principale_Versamenti.Versamento v : versamenti) {
            String nome = righe.stream().filter(r -> r.voce().codice.equals(v.codice())).findFirst().map(r -> Principale_VersamentiVista.Nome(r, righe) + " ").orElse("anno di riferimento ");
            boolean maggiorato = v.maggiorazione() != null && v.maggiorazione().signum() > 0;
            c.Riga(1, Set.of(2), new JLabel(v.data() == null ? "" : v.data().format(GUI_VersamentoF24.FORMATO_DATA)),
                    new JLabel(v.codice() + ", " + nome + v.annoRiferimento()), new JLabel(SezioniUI.ConSimbolo(v.importo())),
                    MascheraUI.EtichettaPiccola(maggiorato ? "di cui " + SezioniUI.ConSimbolo(v.maggiorazione()) + " di maggiorazione" : ""),
                    v.documento() > 0 ? SezioniUI.Leggero("Quietanza", "Documento", "Apre la quietanza di questo versamento", () -> ApriQuietanza(v)) : new JLabel(" "),
                    SezioniUI.Leggero("Modifica", "Modifica", "Corregge questo versamento", () -> ModificaVersamento(sezione, v)),
                    SezioniUI.Leggero("Elimina", "Cestino", "Toglie questo versamento, la quietanza resta tra i documenti", () -> Elimina(sezione, v)));
            if (v.nota() != null && !v.nota().isBlank()) c.Intera(SezioniUI.Nota(v.nota()), 0, 24, 3);
        }
        return c;
    }

    // ------------------------------------------------------------------------------------------------ azioni
    private void ErroreDatabase(String cosa) {
        Messaggi.WarningMessage("Versamenti", cosa, "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
    }

    /** Rilegge lasciando la sezione dell'anno com'è: senza, si chiuderebbe da sola quando non resta più niente da versare. */
    private void Rileggi(int anno) {
        Rileggi(String.valueOf(anno));
    }

    private void Rileggi(String sezione) {
        TieniComE(sezione);
        Ricarica();
    }

    /** Chiede l'importo di un rigo e lo scrive: vuoto lo cancella, zero è un valore. */
    private void Scrivi(int anno, String nome, SpiegazioniRighi.Voce voce, String chiave, BigDecimal valore) {
        BigDecimal[] v = GUI_ImportiRigo.Chiedi(Proprietario(), nome + " del " + anno,
                "L'importo della dichiarazione del " + anno + ", in euro.\nZero se non c'è, vuoto cancella quello scritto.",
                List.of(new GUI_ImportiRigo.Campo(nome, SpiegazioniRighi.Nome(voce, anno), SpiegazioniRighi.Testo(voce, anno), valore, false)), "Salva", null);
        if (v == null) return;
        if (!VersamentiF24.ScriviDichiarato(chiave, anno, v[0])) ErroreDatabase("L'importo non si è potuto salvare.");
        Rileggi(anno);
    }

    /**
     * Scrive come colonna 2 il credito dell'anno prima meno la parte chiesta a rimborso nel rigo RX27 colonna 4, che chiede nello stesso
     * dialogo delle domande dell'archiviazione.
     */
    private void UsaProposta(Principale_VersamentiVista.Anno a) {
        int anno = a.anno();
        BigDecimal rimborso = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, anno - 1);
        //Il credito è quello dell'anno prima: senza la colonna 2 già scritta (null) la domanda si fa anche per correggere una risposta
        Principale_RiportiGuida.Domanda domanda = Principale_RiportiGuida.DomandaRimborsoBollo(anno, VersamentiF24.Leggi(),
                Principale_Versamenti.LeggiDati(anno - 1, VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, anno - 1)), null,
                rimborso == null ? BigDecimal.ZERO : rimborso);
        if (domanda == null) {
            //Nessun credito da riportare: la colonna 2 è zero
            if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_COL2, anno, a.proposta().importo().setScale(0, java.math.RoundingMode.HALF_UP))) {
                ErroreDatabase("L'importo non si è potuto salvare.");
            }
            Rileggi(anno);
            return;
        }
        List<Principale_RiportiGuida.Risposta> risposte = GUI_RiportiGuida.Chiedi(Proprietario(), "Proposta per RW8 colonna 2",
                a.proposta().nota(), List.of(domanda), "Scrivi come colonna 2");
        if (risposte == null) return;
        if (!Principale_RiportiGuida.Applica(risposte)) ErroreDatabase("L'importo non si è potuto salvare.");
        Rileggi(anno);
    }

    /**
     * Scrive un versamento nuovo.
     *
     * @param riga la riga da pagare, con i suoi dati già scritti nella finestra, {@code null} per un versamento qualunque
     */
    private void Nuovo(int anno, Principale_Versamenti.Riga riga) {
        GUI_VersamentoF24.Risultato r = (riga == null ? new GUI_VersamentoF24(Proprietario(), anno, null)
                : GUI_VersamentoF24.PerRiga(Proprietario(), anno, riga, Oggi())).Mostra();
        if (r == null) return;
        if (VersamentiF24.Aggiungi(r.codice(), r.annoRiferimento(), r.data(), r.importo(), r.maggiorazione(), r.nota(), r.documento()) < 0) {
            ErroreDatabase("Il versamento non si è potuto salvare.");
        }
        Rileggi(anno);
    }

    private void ModificaVersamento(String sezione, Principale_Versamenti.Versamento v) {
        int anno = ALTRI.equals(sezione) ? Principale_Versamenti.ANNO_MASSIMO : Integer.parseInt(sezione);
        GUI_VersamentoF24.Risultato r = new GUI_VersamentoF24(Proprietario(), anno, v).Mostra();
        if (r == null) return;
        if (!VersamentiF24.Modifica(v.id(), r.codice(), r.annoRiferimento(), r.data(), r.importo(), r.maggiorazione(), r.nota(), r.documento())) {
            ErroreDatabase("Il versamento non si è potuto salvare.");
        }
        Rileggi(anno);
    }

    private void Elimina(String sezione, Principale_Versamenti.Versamento v) {
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Elimina il versamento").bodyTitle("Toglie il versamento dalla scheda")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details("Il versamento di " + SezioniUI.Euro(v.importo()) + " euro con il codice " + v.codice() + " del "
                        + v.data().format(GUI_VersamentoF24.FORMATO_DATA) + " non conta più nel residuo."
                        + (v.documento() > 0 ? "<br>La quietanza resta tra i documenti." : ""))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("elimina")) return;
        if (!VersamentiF24.Elimina(v.id())) ErroreDatabase("Il versamento non si è potuto eliminare.");
        Rileggi(sezione);
    }

    private void ApriQuietanza(Principale_Versamenti.Versamento v) {
        if (!DocumentiFonte.Apri(v.documento())) {
            Messaggi.WarningMessage("Versamenti", "La quietanza non si è potuta aprire.", "Il documento potrebbe essere stato eliminato dalla Gestione Documentale.", Proprietario());
        }
    }
}
