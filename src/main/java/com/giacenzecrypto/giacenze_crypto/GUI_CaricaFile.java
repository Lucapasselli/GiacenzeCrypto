package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Importazioni_Gestione.VoceImport;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.Contenitore;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.Controllo;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.FileScelto;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.Stato;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * La finestra <i>Carica un file</i> (26/12/2026, prima <i>Import da File</i>): si trascinano i file, il programma dice da dove arrivano e che cosa cambierebbe, e solo con
 * <i>Importa</i> si scrive. Regole, riconoscimento e conteggi in {@link Principale_CaricaFile}, importazione in {@link EsecuzioneImport}.
 *
 * <p>Senza file mostra le piattaforme e i loro tipi di file, con i file mostra l'elenco e la scheda di quello scelto. <b>La lettura gira su un thread solo</b>, un file
 * alla volta: usa i contatori statici di {@link Importazioni}, e il secondo file deve sapere che cosa porta il primo.</p>
 */
final class GUI_CaricaFile extends JDialog {
    private static final long serialVersionUID = 1L;

    /** Quello che la finestra chiede al resto del programma, sostituibile nei test. */
    interface Azioni {
        /** @return i file scelti, vuoto se l'utente ha rinunciato */
        List<File> ScegliFile();

        /** @return {@code true} se la finestra ha finito */
        boolean Importa(List<FileScelto> file, boolean sovrascrivi);

        void Chiudi();

        /** @return {@code true} se le configurazioni sono cambiate */
        boolean Community();

        void Prova(VoceImport v);

        void Guida(String pagina, String fornitore);
    }

    final Pannello pannello;
    private final ExecutorService lettore = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "CaricaFile-lettura");
        t.setDaemon(true);
        return t;
    });

    GUI_CaricaFile(Window owner) {
        super(owner, "Carica un file", ModalityType.APPLICATION_MODAL);
        pannello = new Pannello(Importazioni_Gestione.RaccogliEstrazioni(), new Azioni() {
            @Override
            public List<File> ScegliFile() {
                return Scegli();
            }

            @Override
            public boolean Importa(List<FileScelto> file, boolean sovrascrivi) {
                return ImportaDavvero(file, sovrascrivi);
            }

            @Override
            public void Chiudi() {
                dispose();
            }

            @Override
            public boolean Community() {
                return GUI_ConfigurazioniCommunity.Mostra(GUI_CaricaFile.this);
            }

            @Override
            public void Prova(VoceImport v) {
                ProvaConfigurazione(v);
            }

            @Override
            public void Guida(String pagina, String fornitore) {
                DocumentiAiuto.Apri(pagina, fornitore == null ? null : DocumentiAiuto.AncoraFornitore(fornitore));
            }
        }, lettore, SwingUtilities::invokeLater);
        ImportUI.Prepara(this, pannello, ImportUI.LARGA, ImportUI.ALTA, owner, this::dispose);
        SwingUtilities.invokeLater(pannello.avanti::requestFocusInWindow);
    }

    @Override
    public void dispose() {
        lettore.shutdownNow();
        super.dispose();
    }

    /** Apre la finestra con questo exchange già scelto. Un exchange senza un formato suo lascia la scelta com'è. */
    void ProponiFornitore(String exchange) {
        pannello.Proponi(exchange);
    }

    private List<File> Scegli() {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi("Directory_ImportazioniGestione"));
        fc.setDialogTitle("Scegli i file da caricare");
        fc.setMultiSelectionEnabled(true);
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION || fc.getSelectedFiles().length == 0) return List.of();
        DatabaseH2.Pers_Opzioni_Scrivi("Directory_ImportazioniGestione", fc.getSelectedFiles()[0].getParent());
        return Arrays.asList(fc.getSelectedFiles());
    }

    private boolean ImportaDavvero(List<FileScelto> file, boolean sovrascrivi) {
        EsecuzioneImport.Esito e = EsecuzioneImport.Esegui(this, file.stream().map(FileScelto::DaImportare).toList(), sovrascrivi);
        if (!e.fatto()) return false;
        if (e.uscita() == Principale_ResocontoImport.Uscita.ALTRO_FILE) return true;
        dispose();
        Principale.DopoImportazione(e.uscita(), e.dati());
        return true;
    }

    /** Una configurazione JSON su un CSV, senza scrivere niente: quella scelta, o un file anche fuori dalle cartelle del programma. */
    private void ProvaConfigurazione(VoceImport v) {
        File json = null;
        if (v != null && v.isJson() && v.fileJson.exists()) {
            Object[] opzioni = {"Usa la configurazione scelta", "Scegli un altro file JSON", "Annulla"};
            int s = Dialoghi.showOptionDialog(this, "Provare la configurazione scelta (" + v.fileJson.getName() + ")\noppure un altro file JSON?", "Prova della configurazione",
                    javax.swing.JOptionPane.DEFAULT_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE, null, opzioni, opzioni[0]);
            if (s == 0) json = v.fileJson;
            else if (s != 1) return;
        }
        if (json == null) {
            String cartella = DatabaseH2.Pers_Opzioni_Leggi("Directory_ProvaConfigurazione");
            JFileChooser fc = new JFileChooser(cartella != null && !cartella.isBlank() ? cartella : VarStatiche.getCartella_ConfigImport());
            fc.setDialogTitle("Configurazione JSON da provare");
            fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Configurazioni JSON", "json"));
            if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) return;
            json = fc.getSelectedFile();
            DatabaseH2.Pers_Opzioni_Scrivi("Directory_ProvaConfigurazione", json.getParent());
        }
        List<File> csv = Scegli();
        if (!csv.isEmpty()) GUI_ProvaConfigurazione.Avvia(this, json, csv.get(0));
    }

    // ================================================================================================ il contenuto

    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private Map<String, List<VoceImport>> estrazioni;
        private final Azioni azioni;
        private final Executor lettore, video;
        /** Quando è stato caricato l'ultimo file di ogni tipo, e fin dove arrivano i movimenti nati dai file di ogni piattaforma. */
        private final Map<String, Long> caricati = Principale_CaricaFile.UltimiCaricamenti();
        private final Map<String, String> ultimoDaFile = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER), ultimoMovimento = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        final List<FileScelto> file = new ArrayList<>();
        FileScelto scelto;
        String fornitore;
        VoceImport tipo;
        /** Le scelte fatte prima di scegliere i file, per i formati che non dicono di chi sono i movimenti. */
        private final FileScelto modello = new FileScelto(new File(""));
        private boolean cambiaTipo = false;

        private final JLabel sotto = MascheraUI.EtichettaPiccola(" ");
        private final JPanel alto = SchedaUI.Bordo(0, 0), centro = SchedaUI.Bordo(0, 0);
        private final JPanel elencoPiattaforme = SchedaUI.Bordo(0, 0), scheda = SchedaUI.Bordo(0, 0), elencoFile = SchedaUI.Bordo(0, 0), dettaglio = SchedaUI.Bordo(0, 0);
        private final JTextField cerca = new JTextField();
        final Interruttore sovrascrivi = new Interruttore("Sovrascrivi i movimenti già presenti", false);
        private final JTextArea nota = OpzioniUI.Spento(" ");
        final JButton annulla, avanti;
        private ImportUI.Zona zona;

        Pannello(Map<String, List<VoceImport>> estrazioni, Azioni azioni, Executor lettore, Executor video) {
            super(new BorderLayout());
            this.estrazioni = estrazioni;
            this.azioni = azioni;
            this.lettore = lettore;
            this.video = video;
            LeggiArchivio();
            JButton configurazioni = ImportUI.DiTestata("Configurazioni", "Modifica", "Le configurazioni della community, e la prova di una scritta da te", () -> { });
            JButton guida = ImportUI.DiTestata("Guida", "Libro", null, () -> { });
            configurazioni.addActionListener(e -> MenuConfigurazioni().show(configurazioni, 0, configurazioni.getHeight()));
            guida.addActionListener(e -> MenuGuida().show(guida, 0, guida.getHeight()));
            annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, azioni::Chiudi);
            avanti = ImportUI.Pulsante("Scegli i file", "Documento", true, 38, this::Avanti);
            JPanel su = SchedaUI.Bordo(0, 12);
            su.add(ImportUI.Testata("Carica un file", sotto, configurazioni, guida), BorderLayout.NORTH);
            su.add(alto, BorderLayout.CENTER);
            add(ImportUI.Finestra(su, centro, ImportUI.Piede(nota, annulla, avanti)), BorderLayout.CENTER);
            cerca.putClientProperty("JTextField.placeholderText", "Cerca una piattaforma");
            cerca.setPreferredSize(new Dimension(10, 34));
            cerca.getDocument().addDocumentListener(AlCambiare(() -> Piattaforme(false)));
            ImportUI.Pronto(this);
            MascheraUI.CaratteriDaDialogo(cerca);
            sovrascrivi.addActionListener(e -> File());
            setTransferHandler(new Trascinati());
            Set<String> usate = Usate();
            fornitore = usate.isEmpty() ? estrazioni.keySet().stream().findFirst().orElse(null) : usate.iterator().next();
            tipo = Primo(fornitore);
            Mostra();
        }

        private static DocumentListener AlCambiare(Runnable r) {
            return new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    r.run();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    r.run();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    r.run();
                }
            };
        }

        /** Una passata sola sui movimenti: l'ultimo di ogni exchange, e l'ultimo nato da un file. */
        private void LeggiArchivio() {
            Map<Integer, String> origini = new java.util.HashMap<>();
            for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) if (!DocumentiFonte.TIPO_NDJSON.equals(d.Tipo)) origini.put(d.Id, d.Origine);
            Map<String, String> diChi = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            estrazioni.forEach((f, l) -> l.forEach(v -> diChi.put(Principale_CaricaFile.Origine(v), f)));
            for (String[] v : Principale.MappaCryptoWallet.values()) {
                if (v[3] == null || v[1] == null || v[1].length() < 10) continue;
                String giorno = v[1].substring(0, 10);
                ultimoMovimento.merge(v[3].trim(), giorno, (a, b) -> a.compareTo(b) >= 0 ? a : b);
                String origine = origini.get(DocumentiFonte.IdDaCampo41(v[41]));
                String f = origine == null ? null : diChi.get(origine);
                if (f != null) ultimoDaFile.merge(f, giorno, (a, b) -> a.compareTo(b) >= 0 ? a : b);
            }
        }

        /** Le piattaforme che sono già nei movimenti o di cui si è già caricato un file, in ordine alfabetico. */
        private Set<String> Usate() {
            Set<String> s = new LinkedHashSet<>();
            for (String f : estrazioni.keySet()) {
                boolean mov = ultimoMovimento.keySet().stream().anyMatch(w -> w.equalsIgnoreCase(f) || w.toLowerCase(Locale.ROOT).startsWith(f.toLowerCase(Locale.ROOT) + " app") || w.equalsIgnoreCase(f + " Exchange"));
                if (mov || UltimoCaricamento(f) != null) s.add(f);
            }
            return s;
        }

        private Long UltimoCaricamento(String f) {
            return estrazioni.getOrDefault(f, List.of()).stream().map(v -> caricati.get(Principale_CaricaFile.Origine(v))).filter(x -> x != null).max(Long::compare).orElse(null);
        }

        private static String Giorno(long istante) {
            return new java.text.SimpleDateFormat("dd/MM/yyyy").format(new java.util.Date(istante));
        }

        /** I tipi di file di una piattaforma nell'ordine in cui si caricano: prima quello principale, in fondo i formati storici e le configurazioni di altri. */
        private List<VoceImport> Tipi(String f) {
            List<VoceImport> l = new ArrayList<>(estrazioni.getOrDefault(f == null ? "" : f, List.of()));
            l.sort(java.util.Comparator.comparingInt((VoceImport v) -> v.community ? 5 : v.personalizzata ? 4 : Principale_CaricaFile.DiVoce(v).nome().contains("storico") ? 3 : Principale_CaricaFile.DiVoce(v).ordine())
                    .thenComparingInt(v -> v.isJson() ? 0 : 1));
            return l;
        }

        private VoceImport Primo(String f) {
            List<VoceImport> l = Tipi(f);
            return l.isEmpty() ? null : l.get(0);
        }

        void Proponi(String exchange) {
            if (exchange == null) return;
            String e = exchange.toLowerCase(Locale.ROOT), trovato = null, resto = "";
            for (String f : estrazioni.keySet()) if (f.equalsIgnoreCase(exchange)) trovato = f;
            for (String f : estrazioni.keySet()) {
                if (trovato != null || !e.startsWith(f.toLowerCase(Locale.ROOT) + " ")) continue;
                trovato = f;
                resto = e.substring(f.length() + 1);
            }
            if (trovato == null) return;
            fornitore = trovato;
            tipo = Primo(trovato);
            for (VoceImport v : Tipi(trovato)) {
                if (!resto.isEmpty() && v.estrazione.toLowerCase(Locale.ROOT).startsWith(resto)) {
                    tipo = v;
                    break;
                }
            }
            Mostra();
        }

        /** La piattaforma e il tipo di file scelti, per i test. */
        String Scelta() {
            return tipo == null ? "" : tipo.fornitore + " - " + Principale_CaricaFile.DiVoce(tipo).nome();
        }

        // -------------------------------------------------------------------------------------------- menu

        private static JMenuItem Voce(String testo, String icona, Runnable azione) {
            JMenuItem m = new JMenuItem(testo);
            Icone.Imposta(m, icona);
            m.addActionListener(e -> azione.run());
            return m;
        }

        private JPopupMenu MenuConfigurazioni() {
            JPopupMenu m = new JPopupMenu();
            m.add(Voce("Configurazioni della community", "Condividi", () -> {
                if (azioni.Community()) Ricarica();
            }));
            m.add(Voce("Prova una configurazione su un file", "Tabella", () -> azioni.Prova(scelto != null ? scelto.voce : tipo)));
            m.add(Voce("Come se ne scrive una", "Libro", () -> azioni.Guida(DocumentiAiuto.CREAZIONE_JSON_IMPORTAZIONI, null)));
            Icone.AdattaIconeAlTema(m);
            return m;
        }

        private JPopupMenu MenuGuida() {
            JPopupMenu m = new JPopupMenu();
            String f = scelto != null && scelto.voce != null ? scelto.voce.fornitore : fornitore;
            m.add(Voce("Come si scaricano e si caricano i file", "Libro", () -> azioni.Guida(DocumentiAiuto.EXPORT_IMPORT_CSV, null)));
            if (f != null) m.add(Voce("Quali file di " + DocumentiAiuto.NomeFornitore(f) + " e in che ordine", "Info", () -> azioni.Guida(DocumentiAiuto.PARTICOLARITA_EXCHANGE, f)));
            m.add(Voce("Un video che lo mostra", "ApriLink", () -> Funzioni.ApriWeb("https://youtu.be/ZwYyV0-LbXk?si=Jb1jfk0ofNazshn3")));
            Icone.AdattaIconeAlTema(m);
            return m;
        }

        private void Ricarica() {
            estrazioni = Importazioni_Gestione.RaccogliEstrazioni();
            if (!estrazioni.containsKey(fornitore)) fornitore = estrazioni.keySet().stream().findFirst().orElse(null);
            tipo = Primo(fornitore);
            Mostra();
        }

        // -------------------------------------------------------------------------------------------- le due viste

        /** Rifà la finestra: con dei file scelti mostra loro, altrimenti le piattaforme. */
        void Mostra() {
            Runnable fuoco = ImportUI.RicordaFuoco(this, () -> avanti.isEnabled() ? avanti : annulla);
            alto.removeAll();
            centro.removeAll();
            boolean con = !file.isEmpty();
            alto.add(Zona(con), BorderLayout.CENTER);
            if (con) {
                JPanel c = SchedaUI.Bordo(14, 0), sx = SchedaUI.Bordo(0, 8);
                sx.add(ImportUI.Scorri(elencoFile), BorderLayout.CENTER);
                sx.add(Sovrascrivi(), BorderLayout.SOUTH);
                JScrollPane d = ImportUI.Scorri(dettaglio);
                d.setPreferredSize(new Dimension(416, 100));
                c.add(sx, BorderLayout.CENTER);
                c.add(d, BorderLayout.EAST);
                centro.add(c, BorderLayout.CENTER);
                File();
            } else {
                sotto.setText("I file scaricati da exchange, app e carte. Prima di scrivere vedi che cosa contengono.");
                JPanel c = SchedaUI.Bordo(14, 0), sx = SchedaUI.Bordo(0, 8);
                sx.add(cerca, BorderLayout.NORTH);
                sx.add(ImportUI.Colonna(elencoPiattaforme, 0), BorderLayout.CENTER);
                sx.setPreferredSize(new Dimension(300, 100));
                c.add(sx, BorderLayout.WEST);
                c.add(ImportUI.Scorri(scheda), BorderLayout.CENTER);
                centro.add(c, BorderLayout.CENTER);
                Piattaforme(true);
                Scheda();
            }
            revalidate();
            repaint();
            fuoco.run();
        }

        private JComponent Zona(boolean con) {
            JPanel r = SchedaUI.Bordo(16, 0), t = SchedaUI.Bordo(0, 3);
            t.add(SchedaUI.Grande(con ? "Aggiungi altri file" : "Trascina qui uno o più file", 2f), BorderLayout.NORTH);
            t.add(GUI_Dashboard.TestoACapo(con ? "Trascinali qui, o sceglili dal computer." : "Il programma riconosce da solo da dove arrivano.\nSe non ci riesce, scegli la piattaforma qui sotto."), BorderLayout.CENTER);
            r.add(new JLabel(Icone.Colorata("Upload", Interruttore.Blu())), BorderLayout.WEST);
            r.add(t, BorderLayout.CENTER);
            r.add(ImportUI.AlCentro(ImportUI.Pulsante("Scegli i file", "Documento", false, 36, () -> Aggiungi(azioni.ScegliFile(), null))), BorderLayout.EAST);
            zona = ImportUI.Pronto(new ImportUI.Zona(r));
            return zona;
        }

        // -------------------------------------------------------------------------------------------- piattaforme

        private void Piattaforme(boolean portaInVista) {
            String c = cerca.getText().trim().toLowerCase(Locale.ROOT);
            Set<String> usate = Usate();
            List<JComponent> l = new ArrayList<>();
            JComponent[] scelta = {null};
            for (boolean si : new boolean[] {true, false}) {
                List<String> f = estrazioni.keySet().stream().filter(x -> usate.contains(x) == si && x.toLowerCase(Locale.ROOT).contains(c)).toList();
                if (f.isEmpty()) continue;
                JLabel t = MascheraUI.EtichettaPiccola(si ? "Nei tuoi movimenti" : usate.isEmpty() ? "Tutte le piattaforme" : "Tutte le altre");
                t.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 4, 10));
                l.add(t);
                for (String x : f) {
                    JComponent r = Piattaforma(x);
                    if (x.equals(fornitore)) scelta[0] = r;
                    l.add(r);
                }
            }
            if (l.isEmpty()) {
                JTextArea t = OpzioniUI.Spento("Nessuna piattaforma con questo nome.\nPer le altre si può scrivere una configurazione, o cercarla fra quelle della community.");
                t.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 10, 12));
                l.add(t);
            }
            JPanel b = new JPanel(new SchedaUI.Pila(0));
            b.setBackground(MascheraUI.ColoreScheda());
            for (JComponent x : l) b.add(x);
            Runnable fuoco = ImportUI.RicordaFuoco(elencoPiattaforme, () -> cerca);
            elencoPiattaforme.removeAll();
            elencoPiattaforme.add(ImportUI.Pronto(b), BorderLayout.NORTH);
            elencoPiattaforme.revalidate();
            elencoPiattaforme.repaint();
            fuoco.run();
            if (portaInVista && scelta[0] != null) SwingUtilities.invokeLater(() -> scelta[0].scrollRectToVisible(new java.awt.Rectangle(0, 0, 10, scelta[0].getHeight())));
        }

        private JComponent Piattaforma(String f) {
            int n = estrazioni.get(f).size();
            Long u = UltimoCaricamento(f);
            JPanel r = SchedaUI.Bordo(10, 0);
            r.add(new JLabel(ImportUI.Logo(f, 26)), BorderLayout.WEST);
            r.add(ImportUI.DueRighe(DocumentiAiuto.NomeFornitore(f), (n == 1 ? "1 tipo di file" : n + " tipi di file") + (u == null ? "" : ", ultimo " + Giorno(u))), BorderLayout.CENTER);
            return ImportUI.Riga(r, f.equals(fornitore), false, 6, () -> {
                if (f.equals(fornitore)) return;
                fornitore = f;
                tipo = Primo(f);
                Piattaforme(false);
                Scheda();
            }, f);
        }

        /** A destra: i tipi di file della piattaforma scelta. */
        private void Scheda() {
            List<JComponent> l = new ArrayList<>();
            if (fornitore != null) {
                String nome = DocumentiAiuto.NomeFornitore(fornitore), daFile = ultimoDaFile.get(fornitore), mov = ultimoMovimento.get(fornitore);
                String s = daFile != null ? "I movimenti caricati da file arrivano al " + FunzioniDate.DataItaliana(daFile) : mov != null ? "I tuoi movimenti arrivano al " + FunzioniDate.DataItaliana(mov)
                        : estrazioni.get(fornitore).stream().anyMatch(Principale_CaricaFile::ChiedeWallet) ? "Il file può contenere più wallet: va esportato un wallet per volta" : "Non ne hai ancora caricato nessun file";
                l.add(ImportUI.Intestazione(nome, s, ImportUI.Pulsante("Quali file e in che ordine", "Libro", false, 32, () -> azioni.Guida(DocumentiAiuto.PARTICOLARITA_EXCHANGE, fornitore))));
                List<JComponent> righe = new ArrayList<>();
                List<VoceImport> tipi = Tipi(fornitore);
                ButtonGroup g = new ButtonGroup();
                for (int i = 0; i < tipi.size(); i++) righe.add(Tipo(tipi.get(i), i == tipi.size() - 1, g));
                l.add(ImportUI.Elenco(righe));
                if (tipo != null && Principale_CaricaFile.ChiedeWallet(tipo)) l.add(new SceltaWallet(modello, () -> { }));
            }
            Runnable fuoco = ImportUI.RicordaFuoco(scheda, () -> avanti);
            scheda.removeAll();
            scheda.add(ImportUI.Pronto(ImportUI.Pila(12, l.toArray(JComponent[]::new))), BorderLayout.NORTH);
            ImportUI.Testo(avanti, fornitore == null ? "Scegli i file" : "Scegli i file di " + DocumentiAiuto.NomeFornitore(fornitore));
            SchedaUI.IconaPrimario(avanti, "Documento");
            avanti.setEnabled(true);
            nota.setText("Lo stesso file caricato due volte non crea doppioni.");
            scheda.revalidate();
            scheda.repaint();
            fuoco.run();
        }

        private JComponent Tipo(VoceImport v, boolean ultima, ButtonGroup g) {
            Principale_CaricaFile.Testi t = Principale_CaricaFile.DiVoce(v);
            JPanel r = SchedaUI.Bordo(10, 0);
            JRadioButton s = new JRadioButton("", v == tipo);
            s.setOpaque(false);
            s.setFocusable(false);
            s.addActionListener(e -> ScegliTipo(v));
            g.add(s);
            r.add(ImportUI.AlCentro(s), BorderLayout.WEST);
            JPanel testi = SchedaUI.Bordo(0, 0);
            testi.add(SchedaUI.Testuale(SchedaUI.Grande(t.nome(), 0f)), BorderLayout.NORTH);
            JTextArea sottoNome = OpzioniUI.Spento(t.sotto());
            sottoNome.setFont(MascheraUI.EtichettaPiccola("").getFont());
            //il clic sulla spiegazione vale come quello sulla riga
            sottoNome.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    ScegliTipo(v);
                }
            });
            testi.add(sottoNome, BorderLayout.CENTER);
            r.add(testi, BorderLayout.CENTER);
            Long u = caricati.get(Principale_CaricaFile.Origine(v));
            List<JComponent> pillole = new ArrayList<>();
            if (u != null) pillole.add(SezioniUI.Pillola("Caricato il " + Giorno(u), SezioniUI.Colore.VERDE));
            if (v.community || v.personalizzata) pillole.add(SezioniUI.Pillola(v.community ? "Community" : "Tua", SezioniUI.Colore.BLU));
            else if (Principale_CaricaFile.InProva(v)) pillole.add(SezioniUI.Pillola("In prova", SezioniUI.Colore.ARANCIO));
            if (!pillole.isEmpty()) r.add(ImportUI.AlCentro(ImportUI.Fila(6, pillole.toArray(JComponent[]::new))), BorderLayout.EAST);
            return ImportUI.Riga(r, v == tipo, ultima, 6, () -> ScegliTipo(v), t.nome());
        }

        private void ScegliTipo(VoceImport v) {
            if (tipo == v) return;
            tipo = v;
            Scheda();
        }

        // -------------------------------------------------------------------------------------------- file

        /** Con dei file scelti importa, altrimenti li fa scegliere del tipo scelto. */
        void Avanti() {
            if (file.isEmpty()) {
                Aggiungi(azioni.ScegliFile(), tipo);
                return;
            }
            if (!avanti.isEnabled()) return;
            if (azioni.Importa(List.copyOf(file), sovrascrivi.isSelected())) {
                file.clear();
                scelto = null;
                sovrascrivi.setSelected(false);
                caricati.putAll(Principale_CaricaFile.UltimiCaricamenti());
                Mostra();
            }
        }

        /** @param detto il tipo scelto dall'utente prima dei file, {@code null} per farlo riconoscere */
        void Aggiungi(Collection<File> nuovi, VoceImport detto) {
            FileScelto primo = null;
            for (File f : nuovi) {
                if (!f.isFile() || file.stream().anyMatch(x -> x.file.equals(f))) continue;
                FileScelto s = new FileScelto(f);
                if (detto != null) {
                    s.voce = detto;
                    s.detto = true;
                }
                s.contenitore = modello.contenitore;
                s.scelta = modello.scelta;
                s.testo = modello.testo;
                file.add(s);
                if (primo == null) primo = s;
            }
            if (primo == null) return;
            boolean prima = scelto == null;
            if (prima) scelto = primo;
            cambiaTipo = false;
            Mostra();
            for (FileScelto s : List.copyOf(file)) if (s.inLettura) Leggi(s, true);
        }

        /** Riconosce il file, se serve, e conta che cosa porta. */
        private void Leggi(FileScelto f, boolean riconosci) {
            f.inLettura = true;
            List<VoceImport> voci = estrazioni.values().stream().flatMap(List::stream).toList();
            lettore.execute(() -> {
                List<VoceImport> possibili = f.possibili;
                VoceImport voce = f.voce;
                DocumentiFonte.Documento gia = f.gia;
                try {
                    if (riconosci) {
                        gia = DocumentiFonte.GiaConservato(f.file);
                        possibili = Principale_CaricaFile.Riconosci(f.file, voci);
                        if (!f.detto && possibili.size() == 1) voce = possibili.get(0);
                    }
                } catch (RuntimeException ex) {
                    LoggerGC.ScriviErrore(ex);
                }
                //i file già letti prima di questo: la seconda copia di un movimento non entra
                List<String[]> prima = new ArrayList<>();
                for (FileScelto x : List.copyOf(file)) {
                    if (x == f) break;
                    if (x.controllo != null) prima.addAll(x.controllo.nuovi());
                }
                f.possibili = possibili;
                f.voce = voce;
                f.gia = gia;
                try {
                    f.Controlla(prima);
                } catch (RuntimeException ex) {
                    LoggerGC.ScriviErrore(ex);
                    f.controllo = new Controllo(0, List.of(), 0, List.of(), List.of(), "", "", "", null, 0, "Errore durante la lettura: " + ex.getMessage());
                }
                video.execute(() -> {
                    f.inLettura = false;
                    if (file.contains(f)) File();
                });
            });
        }

        /** L'utente ha cambiato qualcosa di un file: si rilegge lui, e quelli dopo che potevano contare gli stessi movimenti. */
        private void Rileggi(FileScelto f) {
            int i = file.indexOf(f);
            for (FileScelto x : List.copyOf(file).subList(Math.max(0, i), file.size())) if (x == f || x.controllo != null) Leggi(x, false);
            File();
        }

        private void Togli(FileScelto f) {
            int i = file.indexOf(f);
            file.remove(f);
            if (scelto == f) scelto = file.isEmpty() ? null : file.get(Math.min(i, file.size() - 1));
            if (file.isEmpty()) {
                Mostra();
                return;
            }
            for (FileScelto x : List.copyOf(file).subList(Math.min(i, file.size()), file.size())) if (x.controllo != null) Leggi(x, false);
            File();
        }

        private JComponent Sovrascrivi() {
            JPanel r = SchedaUI.Bordo(10, 0);
            r.add(ImportUI.AlCentro(sovrascrivi), BorderLayout.WEST);
            r.add(ImportUI.DueRighe("Sovrascrivi i movimenti già presenti", "Spento: quelli che hai già restano come sono"), BorderLayout.CENTER);
            return ImportUI.Pronto(ImportUI.Contorno(ImportUI.Riga(r, false, true, 6, null, null)));
        }

        /** Rifà l'elenco dei file, la scheda di quello scelto e il pulsante. */
        void File() {
            Runnable fuoco = ImportUI.RicordaFuoco(this, () -> avanti.isEnabled() ? avanti : annulla);
            List<JComponent> l = new ArrayList<>();
            for (int i = 0; i < file.size(); i++) l.add(RigaFile(file.get(i), i == file.size() - 1));
            elencoFile.removeAll();
            elencoFile.add(ImportUI.Pronto(ImportUI.Elenco(l)), BorderLayout.NORTH);
            elencoFile.revalidate();
            elencoFile.repaint();
            Dettaglio();
            boolean lettura = file.stream().anyMatch(f -> f.inLettura), tutti = file.stream().allMatch(FileScelto::Pronto);
            sotto.setText((file.size() == 1 ? "Un file" : file.size() + " file") + (lettura ? " in lettura." : tutti ? file.size() == 1 ? " pronto." : " pronti." : ".") + " Per adesso non è stato scritto niente.");
            ImportUI.Testo(avanti, Principale_CaricaFile.Importa(file, sovrascrivi.isSelected()));
            SchedaUI.IconaPrimario(avanti, "Conferma");
            avanti.setEnabled(!file.isEmpty() && tutti);
            nota.setText(Principale_CaricaFile.Nota(file, sovrascrivi.isSelected()));
            fuoco.run();
        }

        private JComponent RigaFile(FileScelto f, boolean ultima) {
            JPanel r = SchedaUI.Bordo(12, 0), t = SchedaUI.Bordo(0, 1);
            r.add(new JLabel(f.voce == null && f.possibili.isEmpty() ? Icone.Colorata("Documento", MascheraUI.ColoreSecondario()) : ImportUI.Logo((f.voce == null ? f.possibili.get(0) : f.voce).fornitore, 30)), BorderLayout.WEST);
            t.add(SchedaUI.Testuale(SchedaUI.Grande(f.file.getName(), 0f)), BorderLayout.NORTH);
            t.add(SchedaUI.Testuale(MascheraUI.EtichettaPiccola(f.CheFile())), BorderLayout.CENTER);
            JLabel fatti = SchedaUI.Testuale(MascheraUI.EtichettaPiccola(f.Fatti().isEmpty() ? " " : f.Fatti()));
            t.add(fatti, BorderLayout.SOUTH);
            r.add(t, BorderLayout.CENTER);
            JPanel d = ImportUI.Fila(4, Pillola(f), SezioniUI.Leggero("", "Cestino", "Togli " + f.file.getName() + " dall'elenco", () -> Togli(f)));
            r.add(ImportUI.AlCentro(d), BorderLayout.EAST);
            return ImportUI.Riga(r, f == scelto, ultima, 9, () -> {
                if (scelto == f) return;
                scelto = f;
                cambiaTipo = false;
                File();
            }, f.file.getName());
        }

        private JLabel Pillola(FileScelto f) {
            return switch (f.Stato()) {
                case LETTURA -> SezioniUI.Pillola("In lettura", SezioniUI.Colore.BLU);
                case SCONOSCIUTO, SCEGLI, WALLET, FUSO -> SezioniUI.Pillola("Da scegliere", SezioniUI.Colore.ARANCIO);
                case FOGLIO -> SezioniUI.Pillola("Serve il CSV", SezioniUI.Colore.ROSSO);
                case ILLEGGIBILE -> SezioniUI.Pillola("Non si legge", SezioniUI.Colore.ROSSO);
                case ACCESSORIO -> SezioniUI.Pillola("Pronto", SezioniUI.Colore.VERDE);
                case PRONTO -> sovrascrivi.isSelected() && f.controllo.giaPresenti() > 0 ? SezioniUI.Pillola(Principale_CaricaFile.Quanti(f.controllo.nuovi().size() + (long) f.controllo.giaPresenti(), "movimento", "movimenti"), SezioniUI.Colore.BLU)
                        : f.controllo.nuovi().isEmpty() ? SezioniUI.Pillola(f.gia != null ? "Già caricato" : "Niente di nuovo", SezioniUI.Colore.GRIGIO)
                        : SezioniUI.Pillola(Principale_CaricaFile.Quanti(f.controllo.nuovi().size(), "nuovo", "nuovi"), SezioniUI.Colore.VERDE);
            };
        }

        // -------------------------------------------------------------------------------------------- il file scelto

        /** I tre posti della scheda: chi scrive il nome del wallet non deve perdere il fuoco quando la lettura finisce, quindi quel pezzo sta in cima e si cambia solo con il file. */
        private final JPanel primo = SchedaUI.Bordo(0, 0), wallet = SchedaUI.Bordo(0, 0), altro = SchedaUI.Bordo(0, 0);
        private FileScelto walletDi;

        private void Dettaglio() {
            if (dettaglio.getComponentCount() == 0) dettaglio.add(ImportUI.Pila(10, wallet, primo, altro), BorderLayout.NORTH);
            FileScelto f = scelto;
            Metti(primo, f == null ? List.of() : List.of(Contenuto(f)));
            boolean chiede = f != null && f.foglio == null && f.voce != null && Principale_CaricaFile.ChiedeWallet(f.voce);
            if (!chiede) {
                walletDi = null;
                Metti(wallet, List.of());
            } else if (walletDi != f) {
                walletDi = f;
                Metti(wallet, List.of(new SceltaWallet(f, () -> Rileggi(f))));
            }
            List<JComponent> l = new ArrayList<>();
            if (f != null) {
                if (!f.inLettura && f.foglio == null && f.voce != null && f.voce.isJson() && (f.fuso != null || Principale_CaricaFile.FusoDi(f.file, f.voce) == null)) l.add(Fuso(f));
                List<JComponent> a = new ArrayList<>();
                for (Principale_CaricaFile.Avviso x : Principale_CaricaFile.Avvisi(f, sovrascrivi.isSelected())) {
                    JTextArea t = OpzioniUI.Titolone(x.titolo(), 0f);
                    if (x.problema()) t.setForeground(SezioniUI.Colore.ARANCIO.Da());
                    a.add(MascheraUI.Colonna(1, t, GUI_Dashboard.TestoACapo(x.testo())));
                }
                if (!a.isEmpty()) l.add(MascheraUI.Scheda("Da sapere prima", MascheraUI.Colonna(9, a.toArray(JComponent[]::new)), null));
            }
            Metti(altro, l);
            dettaglio.revalidate();
            dettaglio.repaint();
        }

        private static void Metti(JPanel dove, List<JComponent> che) {
            dove.removeAll();
            dove.setVisible(!che.isEmpty());
            if (!che.isEmpty()) dove.add(ImportUI.Pronto(ImportUI.Pila(10, che.toArray(JComponent[]::new))), BorderLayout.CENTER);
        }

        private JComponent Contenuto(FileScelto f) {
            List<JComponent> l = new ArrayList<>();
            Stato s = f.Stato();
            if (s == Stato.FOGLIO) {
                //niente tendine: qualunque tipo si scelga il file non si legge
                l.add(OpzioniUI.Titolone(f.CheFile(), 3f));
                l.add(GUI_Dashboard.TestoACapo(Principale_CaricaFile.SPIEGA_FOGLIO));
                l.add(ConAltezza(ImportUI.Pulsante("Come si scaricano i file", "Libro", false, 34, () -> azioni.Guida(DocumentiAiuto.EXPORT_IMPORT_CSV, null))));
                return SchedaUI.Riquadro(MascheraUI.Colonna(9, l.toArray(JComponent[]::new)), 12);
            }
            l.add(OpzioniUI.Titolone(f.voce != null ? Principale_CaricaFile.NomeCompleto(f.voce) : f.file.getName(), 3f));
            if (s == Stato.LETTURA) l.add(OpzioniUI.Spento("Il programma sta leggendo il file."));
            else if (f.voce == null || cambiaTipo) l.add(CheFileE(f));
            if (s == Stato.ILLEGGIBILE) l.add(GUI_Dashboard.TestoACapo(f.Fatti()));
            if (s == Stato.PRONTO) {
                Controllo c = f.controllo;
                JPanel n = new JPanel(new GridLayout(1, 0, 10, 0));
                n.setOpaque(false);
                n.add(Numero("Nuovi", c.nuovi().size(), c.nuovi().isEmpty() ? null : SezioniUI.Colore.VERDE));
                n.add(Numero(sovrascrivi.isSelected() ? "Da riscrivere" : "Già presenti", c.giaPresenti(), null));
                n.add(Numero("Non riconosciuti", c.scarti().size(), c.scarti().isEmpty() ? null : SezioniUI.Colore.ARANCIO));
                l.add(n);
                if (!c.nuovi().isEmpty()) {
                    l.add(ImportUI.Conteggi("Che cosa entra", "Movimenti", Principale_CaricaFile.PerTipo(c.nuovi())));
                }
                if (!c.fuso().isBlank()) l.add(SchedaUI.Testuale(MascheraUI.EtichettaPiccola("Orari letti come " + c.fuso().replace("Europe/Rome", "ora italiana") + ".")));
                if (!c.nuovi().isEmpty()) l.add(ConAltezza(ImportUI.Pulsante("Guarda i movimenti", "Tabella", false, 34, () -> Guarda(f))));
            }
            if (f.voce != null && !cambiaTipo && s != Stato.LETTURA) {
                l.add(ImportUI.Fila(0, SezioniUI.Leggero("Non è questo file? Cambia", "Modifica", "Scegli da dove arriva e che cosa contiene", () -> {
                    cambiaTipo = true;
                    Dettaglio();
                })));
            }
            return SchedaUI.Riquadro(MascheraUI.Colonna(9, l.toArray(JComponent[]::new)), 12);
        }

        private static JComponent ConAltezza(JButton b) {
            JPanel p = SchedaUI.Bordo(0, 0);
            p.add(b, BorderLayout.CENTER);
            return p;
        }

        private static JComponent Numero(String nome, int quanti, SezioniUI.Colore colore) {
            JPanel x = SchedaUI.Bordo(0, 0);
            JLabel v = SchedaUI.Grande(Principale_CaricaFile.Numero(quanti), 7f);
            if (colore != null) v.setForeground(colore.Da());
            x.add(v, BorderLayout.NORTH);
            x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.CENTER);
            return x;
        }

        /** Le due tendine per dire a mano che file è. Con più possibilità la prima è già su quella piattaforma. */
        private JComponent CheFileE(FileScelto f) {
            JComboBox<String> p = new JComboBox<>(), t = new JComboBox<>();
            p.setRenderer(new LoghiImport.RenderComboConLogo());
            String di = f.voce != null ? f.voce.fornitore : f.possibili.isEmpty() ? null : f.possibili.get(0).fornitore;
            List<String> nomi = new ArrayList<>(estrazioni.keySet());
            if (di == null) nomi.add(0, "Scegli");
            p.setModel(new DefaultComboBoxModel<>(nomi.toArray(new String[0])));
            if (di != null) p.setSelectedItem(di);
            Runnable riempi = () -> {
                List<VoceImport> l = Tipi((String) p.getSelectedItem());
                List<String> n = new ArrayList<>(l.stream().map(v -> Principale_CaricaFile.DiVoce(v).nome()).toList());
                boolean scegli = f.voce == null || !l.contains(f.voce);
                if (scegli) n.add(0, "Scegli");
                t.setModel(new DefaultComboBoxModel<>(n.toArray(new String[0])));
                t.setEnabled(!l.isEmpty());
                if (!scegli) t.setSelectedIndex(l.indexOf(f.voce));
                //un tipo solo: non c'è niente da scegliere
                if (scegli && l.size() == 1) t.setSelectedIndex(1);
            };
            riempi.run();
            Consumer<Object> imposta = x -> {
                List<VoceImport> l = Tipi((String) p.getSelectedItem());
                int i = t.getSelectedIndex() - (t.getItemCount() > l.size() ? 1 : 0);
                if (i < 0 || i >= l.size() || l.get(i) == f.voce) return;
                f.voce = l.get(i);
                f.detto = true;
                f.fuso = null;
                cambiaTipo = false;
                Rileggi(f);
            };
            t.addActionListener(e -> imposta.accept(e));
            p.addActionListener(e -> {
                riempi.run();
                imposta.accept(e);
            });
            return MascheraUI.Colonna(8, MascheraUI.Campo("Da dove arriva", p), MascheraUI.Campo("Che cosa contiene", t));
        }

        private JComponent Fuso(FileScelto f) {
            JComboBox<String> c = new JComboBox<>();
            List<String> voci = new ArrayList<>(Principale_CaricaFile.FUSI);
            if (f.fuso == null) voci.add(0, "Scegli");
            c.setModel(new DefaultComboBoxModel<>(voci.toArray(new String[0])));
            if (f.fuso != null) c.setSelectedItem(f.fuso);
            c.addActionListener(e -> {
                String s = (String) c.getSelectedItem();
                if ("Scegli".equals(s) || s.equals(f.fuso)) return;
                f.fuso = s;
                Rileggi(f);
            });
            return MascheraUI.Scheda("In che fuso sono gli orari", MascheraUI.Colonna(8, c, GUI_Dashboard.TestoACapo("Il file non lo dice.\nDi solito gli exchange scrivono gli orari in UTC.")), null);
        }

        private void Guarda(FileScelto f) {
            Window w = SwingUtilities.getWindowAncestor(this);
            JDialog d = new JDialog(w, f.file.getName(), ModalityType.APPLICATION_MODAL);
            DefaultTableModel m = new DefaultTableModel(new Object[] {"Data", "Tipo", "Esce", "Entra"}, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int r, int c) {
                    return false;
                }
            };
            f.controllo.nuovi().stream().sorted((a, b) -> b[1].compareTo(a[1])).forEach(v -> m.addRow(new Object[] {v[1], v[5], Gamba(v, 8), Gamba(v, 11)}));
            JTable t = new JTable(m);
            Tabelle.Tabelle_ApplicaHeaderBoldCentrato(t);
            Tabelle.PreparaDate(t);
            Tabelle.ColoraTabellaSemplice(t);
            t.setRowHeight(24);
            int[] larghe = {150, 260, 210, 210};
            for (int i = 0; i < 4; i++) t.getColumnModel().getColumn(i).setPreferredWidth(larghe[i]);
            JPanel p = ImportUI.Finestra(ImportUI.Testata("I movimenti che entrerebbero", MascheraUI.EtichettaPiccola(Principale_CaricaFile.Quanti(m.getRowCount(), "movimento", "movimenti") + ", senza prezzi: li cerca l'importazione")),
                    new JScrollPane(t), ImportUI.Piede(null, ImportUI.Pulsante("Chiudi", "Annulla", false, 38, d::dispose)));
            ImportUI.Pronto(p);
            ImportUI.Prepara(d, p, 920, 600, w, () -> {
                Tabelle.Tabelle_Rilascia(t);
                d.dispose();
            });
            d.setVisible(true);
        }

        private static String Gamba(String[] v, int c) {
            if (Funzioni.noData(v[c]) || Funzioni.noData(v[c + 2])) return "";
            String q = v[c + 2].trim();
            return FormatoNumeri.Formatta(q.startsWith("-") ? q.substring(1) : q, FormatoNumeri.Tipo.QUANTITA) + " " + v[c];
        }

        // -------------------------------------------------------------------------------------------- trascinare

        private final class Trascinati extends TransferHandler {
            private static final long serialVersionUID = 1L;
            private final Timer spegni = new Timer(250, e -> zona.Accendi(false));

            {
                spegni.setRepeats(false);
            }

            @Override
            public boolean canImport(TransferSupport s) {
                if (!s.isDrop() || !s.isDataFlavorSupported(DataFlavor.javaFileListFlavor) && !s.isDataFlavorSupported(Uri())) return false;
                s.setDropAction(COPY);
                zona.Accendi(true);
                spegni.restart();
                return true;
            }

            @Override
            public boolean importData(TransferSupport s) {
                if (!canImport(s)) return false;
                List<File> f = Leggi(s.getTransferable());
                //la finestra da cui si trascina aspetta la risposta: il lavoro parte dopo
                if (!f.isEmpty()) SwingUtilities.invokeLater(() -> Aggiungi(f, null));
                return !f.isEmpty();
            }
        }

        /** Alcuni programmi di Linux danno solo l'elenco degli indirizzi. */
        private static DataFlavor Uri() {
            try {
                return new DataFlavor("text/uri-list;class=java.lang.String");
            } catch (ClassNotFoundException ex) {
                throw new IllegalStateException(ex);
            }
        }

        @SuppressWarnings("unchecked")
        static List<File> Leggi(Transferable t) {
            try {
                if (t.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return List.copyOf((List<File>) t.getTransferData(DataFlavor.javaFileListFlavor));
                List<File> l = new ArrayList<>();
                for (String r : ((String) t.getTransferData(Uri())).split("\\R")) if (r.startsWith("file:")) l.add(new File(java.net.URI.create(r.trim())));
                return l;
            } catch (java.awt.datatransfer.UnsupportedFlavorException | java.io.IOException | IllegalArgumentException ex) {
                LoggerGC.ScriviErrore(ex);
                return List.of();
            }
        }
    }

    // ================================================================================================ di chi sono i movimenti

    /** Per i file di CoinTracking e Tatax: l'exchange, il wallet o la rete e l'indirizzo, con il nome che i movimenti avranno. */
    private static final class SceltaWallet extends JPanel {
        private static final long serialVersionUID = 1L;
        private final FileScelto f;
        private final Runnable cambiato;
        private final JPanel campi = SchedaUI.Bordo(0, 0);
        private final JTextArea esito = GUI_Dashboard.TestoACapo(" ");
        private final Timer attesa;
        /** Il nome con cui il file è stato letto. */
        private String ultimo;

        SceltaWallet(FileScelto f, Runnable cambiato) {
            super(new BorderLayout());
            this.f = f;
            this.cambiato = cambiato;
            setOpaque(false);
            JToggleButton[] b = new JToggleButton[Contenitore.values().length];
            for (Contenitore c : Contenitore.values()) b[c.ordinal()] = new JToggleButton(c.nome, c == f.contenitore);
            JPanel s = SchedaUI.Selettore(b, i -> {
                if (f.contenitore.ordinal() == i) return;
                f.contenitore = Contenitore.values()[i];
                f.scelta = "";
                Campi(true);
                Cambia();
            });
            for (JToggleButton x : b) {
                x.setPreferredSize(null);
                x.putClientProperty("ImportUI.alto", 32);
            }
            //mentre si scrive l'indirizzo non si rilegge il file a ogni tasto
            attesa = new Timer(600, e -> Cambia());
            attesa.setRepeats(false);
            add(MascheraUI.Scheda("Di chi sono i movimenti di questo file", MascheraUI.Colonna(10, SezioniUI.Fila(java.awt.FlowLayout.LEFT, 0, s), campi, esito), null), BorderLayout.CENTER);
            ultimo = Principale_CaricaFile.NomeWallet(f.contenitore, f.scelta, f.testo);
            Campi(false);
            Esito();
        }

        private void Campi(boolean aVideo) {
            JComboBox<String> c = new JComboBox<>();
            c.setRenderer(new LoghiImport.RenderComboConLogo());
            Set<String> nomi = new LinkedHashSet<>();
            boolean rete = f.contenitore == Contenitore.BLOCKCHAIN;
            if (rete) {
                for (String x : Importazioni_Gestione.ordinaVoci(Reti.EtichetteImport())) if (!LoghiImport.isVoceSpeciale(x)) nomi.add(x);
            } else {
                //prima i nomi già usati, poi quelli noti
                Set<String> usati = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (String[] v : Principale.MappaCryptoWallet.values()) if (v[3] != null && !v[3].isBlank() && !v[3].trim().endsWith(")") && !v[3].startsWith("*")) usati.add(v[3].trim());
                nomi.addAll(usati);
                for (String x : Importazioni_Gestione.ordinaVoci(f.contenitore == Contenitore.EXCHANGE ? Importazioni_Gestione.Exchanges : Importazioni_Gestione.Wallets)) if (!LoghiImport.isVoceSpeciale(x)) nomi.add(x);
            }
            c.setModel(new DefaultComboBoxModel<>(nomi.toArray(new String[0])));
            c.setEditable(!rete);
            c.setSelectedItem(f.scelta.isEmpty() ? null : f.scelta);
            Runnable leggi = () -> {
                Object s = c.isEditable() ? c.getEditor().getItem() : c.getSelectedItem();
                f.scelta = s == null ? "" : s.toString().trim();
            };
            c.addActionListener(e -> {
                leggi.run();
                Cambia();
            });
            c.putClientProperty("JTextField.placeholderText", f.contenitore == Contenitore.EXCHANGE ? "Scegli un exchange o scrivi un nome" : "Scegli un wallet o scrivi un nome");
            if (c.getEditor().getEditorComponent() instanceof JTextField t && !rete) {
                t.getDocument().addDocumentListener(Pannello.AlCambiare(() -> {
                    f.scelta = t.getText().trim();
                    Esito();
                    attesa.restart();
                }));
            }
            JPanel g = new JPanel(new GridLayout(rete ? 2 : 1, 1, 0, 8));
            g.setOpaque(false);
            g.add(MascheraUI.Campo(rete ? "Rete" : f.contenitore == Contenitore.EXCHANGE ? "Exchange" : "Wallet", c));
            if (rete) {
                JTextField t = new JTextField(f.testo);
                t.putClientProperty("JTextField.placeholderText", "Indirizzo o nome del wallet");
                t.getDocument().addDocumentListener(Pannello.AlCambiare(() -> {
                    f.testo = t.getText().trim();
                    Esito();
                    attesa.restart();
                }));
                g.add(MascheraUI.Campo("Indirizzo o nome del wallet", t));
            }
            if (aVideo) ImportUI.Pronto(g);
            campi.removeAll();
            campi.add(g, BorderLayout.CENTER);
            revalidate();
            repaint();
        }

        private void Cambia() {
            attesa.stop();
            Esito();
            String n = Principale_CaricaFile.NomeWallet(f.contenitore, f.scelta, f.testo);
            if (java.util.Objects.equals(n, ultimo)) return;
            ultimo = n;
            cambiato.run();
        }

        private void Esito() {
            String n = Principale_CaricaFile.NomeWallet(f.contenitore, f.scelta, f.testo);
            if (n == null) {
                esito.setText("Il file non dice di chi sono: esporta e carica un exchange o un wallet per volta.");
                return;
            }
            long q = Principale_CaricaFile.Movimenti(n);
            String corto = n.length() > 40 ? n.substring(0, 14) + "..." + n.substring(n.length() - 14) : n;
            esito.setText("Il wallet si chiamerà " + corto + ".\n" + (q == 0 ? "Non è ancora fra i tuoi movimenti." : "Lo hai già, con " + Principale_CaricaFile.Quanti(q, "movimento", "movimenti") + "."));
        }
    }
}
