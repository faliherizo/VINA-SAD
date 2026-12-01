package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.evaluation.ConsulterDictionnaire;
import ca.vinaitsolution.telesoin.application.evaluation.ExtraireJeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.JeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.PeriodeExtraction;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import com.lowagie.text.Document;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * Extraction des jeux de données d'évaluation (section 16 de l'avis, question 14).
 *
 * <p>La réponse est écrite <strong>au fil de la lecture</strong> : aucune collection intermédiaire,
 * aucune taille de contenu annoncée à l'avance. Deux millions de lignes traversent le serveur sans
 * jamais y tenir en mémoire.
 */
@RestController
@RequestMapping("/api/extraction")
public class ExtractionController {

    /** Lignes gardées en mémoire par le classeur ; au-delà, elles sont purgées sur disque. */
    private static final int FENETRE_DE_LIGNES = 200;

    /** Au-delà, le PDF cesse d'être une pièce lisible et devient un fichier que personne n'ouvre. */
    private static final int LIGNES_MAXIMUM_EN_PDF = 2_000;

    private final ExtraireJeuDeDonnees extraireJeuDeDonnees;
    private final ConsulterDictionnaire consulterDictionnaire;
    private final FournisseurContexte fournisseurContexte;

    public ExtractionController(ExtraireJeuDeDonnees extraireJeuDeDonnees,
                                ConsulterDictionnaire consulterDictionnaire,
                                FournisseurContexte fournisseurContexte) {
        this.extraireJeuDeDonnees = extraireJeuDeDonnees;
        this.consulterDictionnaire = consulterDictionnaire;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le contexte de la requête, refusé avant que la réponse en flux ne parte (403 et non 200 tronqué). */
    private ContexteAutorisation autoriser(HttpServletRequest requete) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        extraireJeuDeDonnees.verifierLAcces(contexte);
        return contexte;
    }

    /** Dictionnaire des données, engendré depuis le catalogue des jeux. */
    @GetMapping("/dictionnaire")
    public List<ConsulterDictionnaire.JeuDecrit> dictionnaire(HttpServletRequest requete) {
        return consulterDictionnaire.executer(fournisseurContexte.depuis(requete));
    }

    @GetMapping(value = "/{nomDuJeu}.csv", produces = "text/csv")
    public ResponseEntity<StreamingResponseBody> extraireEnCsv(
            HttpServletRequest requete,
            @PathVariable String nomDuJeu,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant debut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fin) {

        ContexteAutorisation contexte = autoriser(requete);
        JeuDeDonnees jeu = JeuDeDonnees.parNom(nomDuJeu);
        PeriodeExtraction periode = new PeriodeExtraction(debut, fin);

        StreamingResponseBody corps = flux -> {
            Writer redacteur = new BufferedWriter(
                    new OutputStreamWriter(flux, StandardCharsets.UTF_8));
            try {
                ecrireLigne(redacteur, jeu.entetes());
                extraireJeuDeDonnees.executer(contexte, jeu, periode,
                        valeurs -> ecrireLigne(redacteur, valeurs));
            } finally {
                redacteur.flush();
            }
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"%s-%s.csv\"".formatted(jeu.nom(), debut))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(corps);
    }

    /**
     * Même extraction, en classeur.
     *
     * <p>Le XLSX n'apporte rien au CSV pour qui programme : il sert ceux qui ouvrent le fichier
     * dans un tableur, et à qui le CSV pose trois pièges à chaque fois — le séparateur, l'encodage,
     * et les colonnes de chiffres qu'Excel transforme en dates. Un classeur porte ses types, et
     * l'analyste n'a rien à deviner.
     *
     * <p>Écrit en flux comme les autres formats : {@code SXSSFWorkbook} ne garde qu'une fenêtre de
     * lignes en mémoire, et l'extraction est purgée sur disque au fur et à mesure. Une extraction
     * de quatorze mois ne tiendrait pas autrement.
     */
    @GetMapping(value = "/{nomDuJeu}.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<StreamingResponseBody> extraireEnClasseur(
            HttpServletRequest requete,
            @PathVariable String nomDuJeu,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant debut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fin) {

        ContexteAutorisation contexte = autoriser(requete);
        JeuDeDonnees jeu = JeuDeDonnees.parNom(nomDuJeu);
        PeriodeExtraction periode = new PeriodeExtraction(debut, fin);

        StreamingResponseBody corps = flux -> {
            try (SXSSFWorkbook classeur = new SXSSFWorkbook(FENETRE_DE_LIGNES)) {
                // Les fichiers temporaires portent les données d'usagers : les laisser derrière soi
                // les exposerait bien après la fin de la requête.
                classeur.setCompressTempFiles(true);
                Sheet feuille = classeur.createSheet(jeu.nom());

                CellStyle entete = classeur.createCellStyle();
                Font gras = classeur.createFont();
                gras.setBold(true);
                entete.setFont(gras);

                ecrireLaLigne(feuille, 0, jeu.entetes(), entete);
                int[] rang = {1};
                extraireJeuDeDonnees.executer(contexte, jeu, periode,
                        valeurs -> ecrireLaLigne(feuille, rang[0]++, valeurs, null));

                classeur.write(flux);
                classeur.dispose();
            }
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"%s-%s.xlsx\"".formatted(jeu.nom(), debut))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(corps);
    }

    private static void ecrireLaLigne(Sheet feuille, int rang, List<String> valeurs,
                                      CellStyle style) {
        Row ligne = feuille.createRow(rang);
        for (int colonne = 0; colonne < valeurs.size(); colonne++) {
            Cell cellule = ligne.createCell(colonne);
            // Tout est écrit en texte, délibérément : laisser le tableur deviner transformerait un
            // numéro d'appareil en notation scientifique et une date ISO en date locale.
            cellule.setCellValue(valeurs.get(colonne) == null ? "" : valeurs.get(colonne));
            if (style != null) {
                cellule.setCellStyle(style);
            }
        }
    }

    /**
     * Même extraction, en PDF.
     *
     * <p>Le PDF ne sert pas l'analyse — il ne se recharge pas dans un outil. Il sert la
     * <strong>remise</strong> : une pièce qu'on dépose à un dossier, qu'on annexe à un rapport ou
     * qu'on présente à un comité, et dont la mise en page ne dépend pas du logiciel qui l'ouvre.
     *
     * <p>Il est donc <strong>borné</strong> : au-delà, la pièce cesse d'être lisible et devient un
     * fichier que personne n'ouvre. Le refus renvoie explicitement au CSV, qui n'a pas cette borne
     * — mieux vaut nommer le bon outil que produire mille pages illisibles.
     */
    @GetMapping(value = "/{nomDuJeu}.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<StreamingResponseBody> extraireEnPdf(
            HttpServletRequest requete,
            @PathVariable String nomDuJeu,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant debut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fin) {

        ContexteAutorisation contexte = autoriser(requete);
        JeuDeDonnees jeu = JeuDeDonnees.parNom(nomDuJeu);
        PeriodeExtraction periode = new PeriodeExtraction(debut, fin);

        StreamingResponseBody corps = flux -> {
            Document document = new Document(PageSize.LETTER.rotate(), 24, 24, 32, 24);
            PdfWriter.getInstance(document, flux);
            document.open();
            try {
                document.add(new Paragraph(jeu.nom() + " — " + jeu.description(),
                        FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12)));
                document.add(new Paragraph("Période : du %s au %s".formatted(debut, fin),
                        FontFactory.getFont(FontFactory.HELVETICA, 9)));
                document.add(new Paragraph(" "));

                PdfPTable table = new PdfPTable(jeu.entetes().size());
                table.setWidthPercentage(100);
                jeu.entetes().forEach(entete -> table.addCell(
                        new Phrase(entete, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7))));
                table.setHeaderRows(1);

                int[] lignes = {0};
                extraireJeuDeDonnees.executer(contexte, jeu, periode, valeurs -> {
                    if (lignes[0]++ >= LIGNES_MAXIMUM_EN_PDF) {
                        throw new RegleMetierViolee("refus.infrastructure.web.extraction-depasse-lignes-dela-desquelles-pdf-cesse",
                                "Cette extraction dépasse {{lignesMaximumEnPdf}} lignes, au-delà desquelles un PDF cesse d'être lisible. Demandez le CSV, qui n'a pas cette limite, ou resserrez la période.",
                                ParametreDeRefus.texte("lignesMaximumEnPdf", String.valueOf(LIGNES_MAXIMUM_EN_PDF)));
                    }
                    valeurs.forEach(valeur -> table.addCell(new Phrase(
                            valeur == null ? "" : valeur,
                            FontFactory.getFont(FontFactory.HELVETICA, 7))));
                });

                document.add(table);
            } finally {
                document.close();
            }
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"%s-%s.pdf\"".formatted(jeu.nom(), debut))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_PDF)
                .body(corps);
    }

    /**
     * Même extraction, en JSON.
     *
     * <p>La section 16 de l'avis demande des formats « courants et exploitables, notamment CSV,
     * XLSX, JSON ». Le CSV se charge dans un tableur ; le JSON se consomme par programme sans
     * qu'un analyste ait à deviner un séparateur, un encodage ou une convention de guillemets — les
     * trois pièges qui font qu'une extraction se lit mal une fois sur deux.
     *
     * <p>Écrit en <strong>flux</strong>, comme le CSV : une extraction de quatorze mois de mesures
     * tiendrait mal en mémoire, et la construire entièrement avant de l'envoyer ferait attendre
     * l'analyste sans rien afficher.
     *
     * <p>Chaque ligne est un objet dont les clés sont les en-têtes du jeu — non un tableau de
     * valeurs positionnelles. Un tableau obligerait à relire l'ordre des colonnes ailleurs, et une
     * colonne insérée un jour décalerait silencieusement toutes les lectures déjà écrites.
     */
    @GetMapping(value = "/{nomDuJeu}.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StreamingResponseBody> extraireEnJson(
            HttpServletRequest requete,
            @PathVariable String nomDuJeu,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant debut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fin) {

        ContexteAutorisation contexte = autoriser(requete);
        JeuDeDonnees jeu = JeuDeDonnees.parNom(nomDuJeu);
        PeriodeExtraction periode = new PeriodeExtraction(debut, fin);
        List<String> entetes = jeu.entetes();

        StreamingResponseBody corps = flux -> {
            Writer redacteur = new BufferedWriter(
                    new OutputStreamWriter(flux, StandardCharsets.UTF_8));
            try {
                redacteur.write("[");
                boolean[] premiere = {true};
                extraireJeuDeDonnees.executer(contexte, jeu, periode, valeurs -> {
                    try {
                        if (!premiere[0]) {
                            redacteur.write(",");
                        }
                        premiere[0] = false;
                        redacteur.write(objetJson(entetes, valeurs));
                    } catch (IOException echec) {
                        throw new UncheckedIOException(echec);
                    }
                });
                redacteur.write("]");
            } finally {
                redacteur.flush();
            }
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"%s-%s.json\"".formatted(jeu.nom(), debut))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps);
    }

    /**
     * Compose un objet JSON à partir des en-têtes et d'une ligne.
     *
     * <p>Une valeur absente devient {@code null}, non la chaîne vide : en analyse, « pas de donnée »
     * et « donnée vide » ne se traitent pas de la même façon, et les confondre fausse toute moyenne.
     */
    static String objetJson(List<String> entetes, List<String> valeurs) {
        StringBuilder objet = new StringBuilder("{");
        for (int rang = 0; rang < entetes.size(); rang++) {
            if (rang > 0) {
                objet.append(',');
            }
            String valeur = rang < valeurs.size() ? valeurs.get(rang) : null;
            objet.append(chaineJson(entetes.get(rang))).append(':');
            objet.append(valeur == null || valeur.isEmpty() ? "null" : chaineJson(valeur));
        }
        return objet.append('}').toString();
    }

    /** Échappement JSON conforme à la RFC 8259 — y compris les caractères de contrôle. */
    static String chaineJson(String valeur) {
        StringBuilder sortie = new StringBuilder("\"");
        for (int index = 0; index < valeur.length(); index++) {
            char caractere = valeur.charAt(index);
            switch (caractere) {
                case '"' -> sortie.append("\\\"");
                case '\\' -> sortie.append("\\\\");
                case '\n' -> sortie.append("\\n");
                case '\r' -> sortie.append("\\r");
                case '\t' -> sortie.append("\\t");
                case '\b' -> sortie.append("\\b");
                case '\f' -> sortie.append("\\f");
                default -> {
                    if (caractere < 0x20) {
                        sortie.append(String.format("\\u%04x", (int) caractere));
                    } else {
                        sortie.append(caractere);
                    }
                }
            }
        }
        return sortie.append('"').toString();
    }

    /**
     * Échappement CSV conforme à la RFC 4180 : les guillemets sont doublés, et tout champ contenant
     * un séparateur, un guillemet ou un saut de ligne est encadré. Un motif d'alerte comportant une
     * virgule — le cas courant — décalerait sinon toutes les colonnes suivantes.
     */
    private void ecrireLigne(Writer redacteur, List<String> valeurs) {
        try {
            StringBuilder ligne = new StringBuilder();
            for (int rang = 0; rang < valeurs.size(); rang++) {
                if (rang > 0) {
                    ligne.append(',');
                }
                ligne.append(echapper(valeurs.get(rang)));
            }
            redacteur.write(ligne.append('\n').toString());
        } catch (java.io.IOException ecritureImpossible) {
            throw new java.io.UncheckedIOException(ecritureImpossible);
        }
    }

    /**
     * Échappement d'une cellule CSV selon la RFC 4180 : une valeur contenant une virgule, un
     * guillemet ou un saut de ligne est encadrée de guillemets, et ses guillemets sont doublés.
     */
    static String echapper(String valeur) {
        if (valeur == null) {
            return "";
        }
        if (valeur.indexOf(',') < 0 && valeur.indexOf('"') < 0
                && valeur.indexOf('\n') < 0 && valeur.indexOf('\r') < 0) {
            return valeur;
        }
        return '"' + valeur.replace("\"", "\"\"") + '"';
    }
}
