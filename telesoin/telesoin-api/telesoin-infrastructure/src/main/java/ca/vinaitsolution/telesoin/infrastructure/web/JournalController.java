package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournal;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S02 — journal détaillé de l'établissement.
 *
 * <p>Les bornes sont des <em>jours du calendrier</em> de l'établissement, inclus : « du 3 au 5 »
 * couvre le 5 en entier, ce qu'attend une personne qui reconstitue une journée.
 */
@RestController
@RequestMapping("/api/utilisation/journal")
public class JournalController {

    private final ConsulterLeJournal consulterLeJournal;
    private final FournisseurContexte fournisseurContexte;
    private final ZoneId fuseau;

    public JournalController(ConsulterLeJournal consulterLeJournal,
                             FournisseurContexte fournisseurContexte,
                             @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        this.consulterLeJournal = consulterLeJournal;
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
        Instant depuis = du == null ? null : du.atStartOfDay(fuseau).toInstant();
        Instant jusqua = au == null ? null : au.plusDays(1).atStartOfDay(fuseau).toInstant();
        return consulterLeJournal.executer(fournisseurContexte.depuis(requete), depuis, jusqua,
                Pagination.de(page, taille));
    }
}
