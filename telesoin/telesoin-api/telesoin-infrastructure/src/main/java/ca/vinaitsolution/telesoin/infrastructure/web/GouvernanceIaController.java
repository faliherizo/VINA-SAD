package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ChoisirLeMoteurIa;
import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLaGouvernanceDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.ExporterLInventaireDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesAutorisationsIa;
import ca.vinaitsolution.telesoin.application.plateforme.PerimetreDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.VueAutorisationIa;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S13 (Contrat 10.26) — registre des autorisations d'utiliser l'IA et registre des usages.
 *
 * <p>L'exploitation le tient, sous {@code /api/exploitation} (réservé au super-administrateur par la
 * sécurité); l'établissement le consulte sous {@code /api/gouvernance-ia}, la permission décidant
 * dans le cas d'utilisation. L'établissement y retient aussi le moteur de chaque système, et en exporte
 * l'inventaire (Devis 20.3, 21.1, 21.2, 21.4; ADR-0027).
 */
@RestController
public class GouvernanceIaController {

    private static final String REGISTRE = "/api/exploitation/etablissements/{code}/autorisations-ia";

    private final GererLesAutorisationsIa gerer;
    private final ConsulterLaGouvernanceDeLIa consulter;
    private final ChoisirLeMoteurIa choisir;
    private final ExporterLInventaireDeLIa exporter;
    private final FournisseurContexte fournisseurContexte;

    public GouvernanceIaController(GererLesAutorisationsIa gerer, ConsulterLaGouvernanceDeLIa consulter,
                                   ChoisirLeMoteurIa choisir, ExporterLInventaireDeLIa exporter,
                                   FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.consulter = consulter;
        this.choisir = choisir;
        this.exporter = exporter;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping(REGISTRE)
    public ConsulterLaGouvernanceDeLIa.VueGouvernanceIa registre(HttpServletRequest requete,
                                                                 @PathVariable String code,
                                                                 @RequestHeader(name = "Accept-Language",
                                                                         required = false) String langue) {
        return consulter.pourLExploitation(fournisseurContexte.depuis(requete), code,
                LangueDeLibelle.depuisEtiquette(langue));
    }

    @PostMapping(REGISTRE)
    @ResponseStatus(HttpStatus.CREATED)
    public VueAutorisationIa inscrire(HttpServletRequest requete, @PathVariable String code,
                                      @RequestBody GererLesAutorisationsIa.DemandeDAutorisationIa demande) {
        return gerer.inscrire(fournisseurContexte.depuis(requete), code, demande);
    }

    @PostMapping(REGISTRE + "/{autorisation}/decisions")
    public VueAutorisationIa decider(HttpServletRequest requete, @PathVariable String code,
                                     @PathVariable UUID autorisation,
                                     @RequestBody GererLesAutorisationsIa.DemandeDeDecisionIa demande) {
        return gerer.decider(fournisseurContexte.depuis(requete), code, autorisation, demande);
    }

    @GetMapping("/api/gouvernance-ia")
    public ConsulterLaGouvernanceDeLIa.VueGouvernanceIa pourLEtablissement(HttpServletRequest requete,
                                                                           @RequestHeader(name = "Accept-Language",
                                                                                   required = false) String langue) {
        // Critère 1.2 (ADR-0122) : la fiche des systèmes dans la langue de l'écran; l'inventaire exporté reste français.
        return consulter.pourLEtablissement(fournisseurContexte.depuis(requete), LangueDeLibelle.depuisEtiquette(langue));
    }

    @PostMapping("/api/gouvernance-ia/systemes/{systeme}/moteur")
    @ResponseStatus(HttpStatus.CREATED)
    public PerimetreDeLIa.VueChoixDeMoteurIa choisirLeMoteur(HttpServletRequest requete, @PathVariable String systeme,
                                                             @RequestBody ChoisirLeMoteurIa.DemandeDeChoix demande) {
        return choisir.choisir(fournisseurContexte.depuis(requete), systeme, demande);
    }

    /** En pièce jointe : l'inventaire se remet tel quel à l'organisme (Devis 21.1, 21.2, 21.4). */
    @GetMapping("/api/gouvernance-ia/inventaire")
    public ResponseEntity<ExporterLInventaireDeLIa.InventaireDeLIa> inventaire(HttpServletRequest requete) {
        ExporterLInventaireDeLIa.InventaireDeLIa inventaire = exporter.exporter(fournisseurContexte.depuis(requete));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"inventaire-ia-%s-%s.json\""
                        .formatted(inventaire.etablissement(), inventaire.jour()))
                .body(inventaire);
    }
}
