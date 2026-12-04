package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.planification.LireUneOccurrence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Une occurrence de l'agenda lue par son identifiant (US-575, maquette E09, Q-E01-2; ADR-0181, note 8) : seul ajout
 * d'API de l'agenda refondu. L'agenda s'ouvre ainsi sur l'occurrence que porte son adresse; 404 hors de la portée de
 * la personne, comme pour une occurrence qui n'existe pas.
 */
@RestController
@RequestMapping("/api/planification/occurrences/{occurrence}")
public class OccurrenceDeLAgendaController {

    private final LireUneOccurrence lire;
    private final FournisseurContexte fournisseurContexte;

    public OccurrenceDeLAgendaController(LireUneOccurrence lire, FournisseurContexte fournisseurContexte) {
        this.lire = lire;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public VuesDeLaPlanification.VueOccurrence occurrenceDeLAgenda(HttpServletRequest requete,
                                                                   @PathVariable String occurrence) {
        return lire.lire(fournisseurContexte.depuis(requete), occurrence);
    }

    /** Ses déplacements consignés, avec leur motif et leurs conflits acceptés (ADR-0184); mêmes droits. */
    @GetMapping("/deplacements")
    public List<VuesDeLaPlanification.VueDeplacementConsigne> deplacements(HttpServletRequest requete,
                                                                    @PathVariable String occurrence) {
        return lire.deplacements(fournisseurContexte.depuis(requete), occurrence);
    }
}
