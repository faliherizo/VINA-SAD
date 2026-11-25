package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.billetterie.DemanderDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.VueDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demandes de soutien de l'établissement (Devis 14.1, 14.2; ADR-0105) : consigner une demande, obtenir son numéro de
 * référence et en suivre l'état jusqu'à sa fermeture. Les droits se décident dans le cas d'utilisation (permission
 * {@code plateforme.billetterie.demander}); l'établissement est celui de la session, jamais celui de la requête.
 */
@RestController
public class DemandesDeSoutienController {

    private final DemanderDuSoutien demander;
    private final FournisseurContexte contexte;

    public DemandesDeSoutienController(DemanderDuSoutien demander, FournisseurContexte contexte) {
        this.demander = demander;
        this.contexte = contexte;
    }

    /** Ce que le demandeur écrit; la gravité qu'il perçoit oriente la qualification sans la lier. */
    public record Demande(@NotNull CategorieDeDemande categorie,
                          @NotBlank @Size(max = SaisieDeLaDemande.LONGUEUR_DE_L_OBJET) String objet,
                          @NotBlank @Size(max = SaisieDeLaDemande.LONGUEUR_DE_LA_DESCRIPTION) String description,
                          @NotNull PrioriteDeSoutien graviteDeclaree) {
    }

    /** Un commentaire ou un motif de réouverture. */
    public record Texte(@NotBlank @Size(max = EvenementDuBillet.LONGUEUR_DU_TEXTE) String texte) {
    }

    @PostMapping("/api/soutien/demandes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ouvrir une demande de soutien",
            description = "Consigne la demande et rend son numéro de référence (SOU-AAAA-NNNNNN), son état et "
                    + "l'échéance de prise en charge. Permission plateforme.billetterie.demander (403 sinon); 400 si "
                    + "la saisie est incomplète.")
    public VueDuBillet ouvrir(HttpServletRequest requete, @Valid @RequestBody Demande demande) {
        return demander.ouvrir(contexte.depuis(requete), new SaisieDeLaDemande(demande.categorie(), demande.objet(),
                demande.description(), demande.graviteDeclaree()));
    }

    @GetMapping("/api/soutien/demandes")
    @Operation(summary = "Mes demandes de soutien",
            description = "Les demandes de l'appelant, ou de tout l'établissement avec plateforme.billetterie.suivre, "
                    + "de la plus récente à la plus ancienne, avec leurs échéances. Sans les notes internes du soutien.")
    public List<VueDuBillet> lister(HttpServletRequest requete) {
        return demander.lister(contexte.depuis(requete));
    }

    @GetMapping("/api/soutien/demandes/{demande}")
    @Operation(summary = "Suivre une demande de soutien",
            description = "La demande, son état, ses échéances et son historique public. 404 si elle n'est pas "
                    + "visible de l'appelant.")
    public VueDuBillet consulter(HttpServletRequest requete, @PathVariable UUID demande) {
        return demander.consulter(contexte.depuis(requete), demande);
    }

    @PostMapping("/api/soutien/demandes/{demande}/commentaires")
    @Operation(summary = "Commenter une demande de soutien", description = "422 si la demande est fermée.")
    public VueDuBillet commenter(HttpServletRequest requete, @PathVariable UUID demande,
                                 @Valid @RequestBody Texte texte) {
        return demander.commenter(contexte.depuis(requete), demande, texte.texte());
    }

    @PostMapping("/api/soutien/demandes/{demande}/reouverture")
    @Operation(summary = "Rouvrir une demande de soutien résolue",
            description = "Le motif est exigé. 422 si la demande n'est pas résolue, ou si le délai de réouverture "
                    + "paramétré est écoulé.")
    public VueDuBillet rouvrir(HttpServletRequest requete, @PathVariable UUID demande,
                               @Valid @RequestBody Texte motif) {
        return demander.rouvrir(contexte.depuis(requete), demande, motif.texte());
    }

    @PostMapping("/api/soutien/demandes/{demande}/fermeture")
    @Operation(summary = "Fermer une demande de soutien résolue",
            description = "L'accord du demandeur à la fermeture. 422 si la demande n'est pas résolue.")
    public VueDuBillet fermer(HttpServletRequest requete, @PathVariable UUID demande) {
        return demander.fermer(contexte.depuis(requete), demande);
    }
}
