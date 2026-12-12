package ca.vinaitsolution.telesoin.infrastructure.web.externe;

import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.DemandeDeReleve;
import ca.vinaitsolution.telesoin.infrastructure.web.PointDeReleveDesHoraires;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Relevé quotidien des horaires, version 1 (critère 17.6 du Devis, addenda no 3; ADR-0231) : un système de l'organisme
 * — le client de relevé fourni, ou le sien — récupère les rendez-vous en vigueur et planifiés de l'établissement,
 * en JSON ou en CSV, au format publié par le schéma servi ici.
 *
 * <p>Une façade, sans logique propre : chaque adresse exige le scope {@code telesoin.horaires.relever}, puis passe au
 * point de relevé, qui l'exige de nouveau et le transmet au cas d'utilisation. L'établissement vient de
 * l'enregistrement du client, jamais de la requête.
 */
@RestController
@RequestMapping("/api/externe/v1")
@Tag(name = "Relevé des horaires v1", description = "Relevé quotidien et automatisé des horaires de rendez-vous en "
        + "vigueur et planifiés — affectations, dates, heures, adresse des usagers, tâches associées —, par jeton "
        + "OAuth2 au scope telesoin.horaires.relever (critère 17.6, ADR-0231)")
@SecurityRequirement(name = "jetonOAuth2")
public class ApiExterneDuReleveController {

    private static final String DU = "Premier jour couvert (AAAA-MM-JJ); par défaut la veille";
    private static final String AU = "Dernier jour couvert (AAAA-MM-JJ); par défaut dans 14 jours. 93 jours au plus";
    private static final String PAGE = "Rang de la page, à partir de 0";
    private static final String TAILLE = "Rendez-vous par page, de 1 à 5000; par défaut 1000";

    private final PointDeReleveDesHoraires releve;

    public ApiExterneDuReleveController(PointDeReleveDesHoraires releve) {
        this.releve = releve;
    }

    @GetMapping(path = "/releve/horaires", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(ScopesExiges.HORAIRES_RELEVER)
    @Operation(summary = "Une page du relevé des horaires, en JSON",
            description = "Format telesoin.releve-des-horaires 1.x, décrit par GET /api/externe/v1/releve/horaires/"
                    + "schema. Lire les pages tant que « page.suivante » est vrai. Chaque page relevée est journalisée.")
    @ApiResponse(responseCode = "200", description = "La page demandée")
    @ApiResponse(responseCode = "401", description = "Jeton absent, invalide, expiré ou client révoqué")
    @ApiResponse(responseCode = "403", description = "Le client n'a pas le scope telesoin.horaires.relever")
    @ApiResponse(responseCode = "422", description = "Fenêtre ou page hors bornes")
    public ReleveDesHoraires json(
            @Parameter(description = DU) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @Parameter(description = AU) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @Parameter(description = PAGE) @RequestParam(required = false) Integer page,
            @Parameter(description = TAILLE) @RequestParam(required = false) Integer taille) {
        return releve.json(new DemandeDeReleve(du, au, page, taille));
    }

    @GetMapping(path = "/releve/horaires.csv", produces = "text/csv")
    @PreAuthorize(ScopesExiges.HORAIRES_RELEVER)
    @Operation(summary = "Une page du relevé des horaires, en CSV",
            description = "UTF-8 avec marque d'ordre, séparateur « ; », RFC 4180. En-têtes X-Releve-Page, "
                    + "X-Releve-Pages et X-Releve-Total. Chaque page relevée est journalisée.")
    @ApiResponse(responseCode = "200", description = "La page demandée, une ligne par rendez-vous")
    @ApiResponse(responseCode = "403", description = "Le client n'a pas le scope telesoin.horaires.relever")
    public ResponseEntity<String> csv(
            @Parameter(description = DU) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @Parameter(description = AU) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @Parameter(description = PAGE) @RequestParam(required = false) Integer page,
            @Parameter(description = TAILLE) @RequestParam(required = false) Integer taille) {
        return releve.csv(new DemandeDeReleve(du, au, page, taille));
    }

    @GetMapping(path = "/releve/horaires/schema", produces = "application/schema+json")
    @PreAuthorize(ScopesExiges.HORAIRES_RELEVER)
    @Operation(summary = "Le schéma JSON du format du relevé (JSON Schema 2020-12)",
            description = "Le contrat du format, versionné : une version 1.x n'ajoute que des champs facultatifs.")
    @ApiResponse(responseCode = "200", description = "Le schéma publié")
    public ResponseEntity<String> schema() {
        return releve.schema();
    }
}
