package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ConsulterLesTentativesSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registre des tentatives d'authentification sur un compte inconnu (Devis 18.13, 16.13; US-508, ADR-0130), en lecture
 * par l'exploitation de la plateforme.
 */
@RestController
public class TentativesSurCompteInconnuController {

    private final ConsulterLesTentativesSurCompteInconnu consulter;
    private final FournisseurContexte contexte;

    public TentativesSurCompteInconnuController(ConsulterLesTentativesSurCompteInconnu consulter,
                                                FournisseurContexte contexte) {
        this.consulter = consulter;
        this.contexte = contexte;
    }

    /** {@code du} et {@code au} au format AAAA-MM-JJ, bornes comprises; {@code page} à partir de 0. */
    @GetMapping("/api/exploitation/tentatives-sur-compte-inconnu")
    @Operation(summary = "Registre des tentatives sur compte inconnu, par période",
            description = "Tentatives d'authentification sur un identifiant qu'aucun compte ne porte, consignées par "
                    + "la plateforme sans établissement : instant, voie, empreinte HMAC-SHA256 de l'identifiant saisi "
                    + "(jamais l'identifiant), et nombre de tentatives de la période portant la même empreinte. "
                    + "Période en jours civils au fuseau de la plateforme, bornes comprises : les 30 derniers jours "
                    + "par défaut, 400 jours au plus; les plus récentes d'abord, paginées (taille 25 par défaut, 200 "
                    + "au plus). Réservé à l'exploitation (403 sinon); la lecture est journalisée. 422 si la période "
                    + "est inversée ou trop longue; 400 si une date est malformée.")
    public ConsulterLesTentativesSurCompteInconnu.VueDesTentatives pendant(
            HttpServletRequest requete,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {
        return consulter.pendant(contexte.depuis(requete), du, au, Pagination.de(page, taille));
    }
}
