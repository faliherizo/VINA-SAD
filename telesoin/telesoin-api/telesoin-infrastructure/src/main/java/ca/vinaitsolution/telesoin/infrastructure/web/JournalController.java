package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournal;
import ca.vinaitsolution.telesoin.application.journal.ExporterLeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S02 — journal détaillé de l'établissement, à l'écran et en export.
 *
 * <p>Les bornes sont des <em>jours du calendrier</em> de l'établissement, inclus : « du 3 au 5 »
 * couvre le 5 en entier, ce qu'attend une personne qui reconstitue une journée.
 */
@RestController
@RequestMapping("/api/utilisation/journal")
public class JournalController {

    private final ConsulterLeJournal consulterLeJournal;
    private final ExporterLeJournal exporterLeJournal;
    private final FournisseurContexte fournisseurContexte;
    private final ZoneId fuseau;

    public JournalController(ConsulterLeJournal consulterLeJournal, ExporterLeJournal exporterLeJournal,
                             FournisseurContexte fournisseurContexte,
                             @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        this.consulterLeJournal = consulterLeJournal;
        this.exporterLeJournal = exporterLeJournal;
        this.fournisseurContexte = fournisseurContexte;
        this.fuseau = fuseau;
    }

    @GetMapping
    public Page<ConsulterLeJournal.VueEntree> consulter(
            HttpServletRequest requete,
            @RequestParam(required = false) LocalDate du,
            @RequestParam(required = false) LocalDate au,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {
        return consulterLeJournal.executer(fournisseurContexte.depuis(requete), debut(du), fin(au),
                Pagination.de(page, taille));
    }

    /**
     * Contrat 10.12.02 — le journal de la période, en CSV, pour le remettre à l'organisme.
     *
     * <p>Écrit au fil de la lecture : un export de plusieurs mois ne passe jamais tout entier en
     * mémoire.
     */
    @GetMapping("/export")
    public void exporter(HttpServletRequest requete, HttpServletResponse reponse,
                         @RequestParam(required = false) LocalDate du,
                         @RequestParam(required = false) LocalDate au) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        RedactionCsvDuJournal redaction = new RedactionCsvDuJournal(reponse,
                nomDeFichier(contexte, du, au), fuseau);
        exporterLeJournal.executer(contexte, debut(du), fin(au), redaction::ecrire);
        redaction.terminer();
    }

    private Instant debut(LocalDate du) {
        return du == null ? null : du.atStartOfDay(fuseau).toInstant();
    }

    private Instant fin(LocalDate au) {
        return au == null ? null : au.plusDays(1).atStartOfDay(fuseau).toInstant();
    }

    private static String nomDeFichier(ContexteAutorisation contexte, LocalDate du, LocalDate au) {
        return "journal-%s%s%s.csv".formatted(contexte.etablissement().code(),
                du == null ? "" : "-du-" + du, au == null ? "" : "-au-" + au);
    }
}
