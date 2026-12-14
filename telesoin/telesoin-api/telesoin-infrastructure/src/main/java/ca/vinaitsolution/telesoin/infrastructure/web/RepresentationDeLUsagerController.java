package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.ConsignerLInaptitude;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaRepresentation;
import ca.vinaitsolution.telesoin.application.usager.DesignerUnRepresentant;
import ca.vinaitsolution.telesoin.application.usager.TenirLaRepresentation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * La représentation de l'usager, au dossier, pour le personnel (US-646, ADR-0263) : l'inaptitude consignée et levée,
 * le représentant désigné par son compte ou invité, la revue de son titre et sa fin. Les droits et les règles se
 * décident dans les cas d'utilisation; le code de l'invitation ne sort qu'une fois, dans la réponse de l'émission.
 */
@RestController
@RequestMapping("/api/registre-usagers/{identifiant}/representation")
public class RepresentationDeLUsagerController {

    private final ConsulterLaRepresentation consulter;
    private final ConsignerLInaptitude inaptitude;
    private final DesignerUnRepresentant designer;
    private final TenirLaRepresentation tenir;
    private final FournisseurContexte fournisseurContexte;

    public RepresentationDeLUsagerController(ConsulterLaRepresentation consulter, ConsignerLInaptitude inaptitude,
                                             DesignerUnRepresentant designer, TenirLaRepresentation tenir,
                                             FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.inaptitude = inaptitude;
        this.designer = designer;
        this.tenir = tenir;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'inaptitude constatée : le jour du constat, et sur quel fondement. */
    public record DemandeInaptitude(@NotNull LocalDate constateeLe, @NotBlank @Size(max = 500) String precision) {
    }

    /** Le titre du représentant : la qualité du référentiel, la pièce, l'échéance de revue (nulle : celle proposée). */
    public record DemandeTitre(@NotNull UUID qualite, @Size(max = 200) String natureDeLaPiece,
                               @Size(max = 200) String referenceDeLaPiece, LocalDate echeanceDeRevue) {

        DesignerUnRepresentant.CommandeTitre commande() {
            return new DesignerUnRepresentant.CommandeTitre(qualite, natureDeLaPiece, referenceDeLaPiece,
                    echeanceDeRevue);
        }
    }

    /** Le représentant qui a déjà son compte de proche, par son identifiant de connexion. */
    public record DemandeDesignation(@NotBlank @Size(max = 128) String compte, @NotNull @Valid DemandeTitre titre) {
    }

    /**
     * Le nouveau représentant, invité au portail (US-642, US-644) : sans canaux, tout se remet à l'écran; la remise à
     * distance part aux coordonnées de la fiche.
     */
    public record DemandeInvitation(@NotBlank @Size(max = 128) String nom, @NotNull @Valid DemandeTitre titre,
                                    CanalDeRemise canalDuLien, CanalDeRemise canalDuCode,
                                    @Pattern(regexp = "(?i)(fr|en)(-CA)?") String langue) {

        CommandeDeRemise remise() {
            if (canalDuLien == null && canalDuCode == null) {
                return CommandeDeRemise.EN_PERSONNE;
            }
            return new CommandeDeRemise(new RemiseDeLInvitation(canalDuLien, canalDuCode),
                    LangueDeLInvitation.depuisEtiquette(langue));
        }
    }

    /** L'identifiant de l'inaptitude consignée. */
    public record Inaptitude(String inaptitude) {
    }

    @GetMapping
    public ConsulterLaRepresentation.VueRepresentation lireLaRepresentation(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager) {
        return consulter.consulter(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager));
    }

    /** Consigne l'inaptitude : l'usager n'est plus invitable, son compte est suspendu. */
    @PostMapping("/inaptitude")
    @ResponseStatus(HttpStatus.CREATED)
    public Inaptitude consignerLInaptitude(HttpServletRequest requete, @PathVariable("identifiant") UUID usager,
                                           @Valid @RequestBody DemandeInaptitude demande) {
        return new Inaptitude(inaptitude.consigner(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new ConsignerLInaptitude.CommandeInaptitude(demande.constateeLe(), demande.precision())).toString());
    }

    /** Lève l'inaptitude en vigueur, et la suspension du compte qu'elle avait causée. */
    @PostMapping("/inaptitude/levee")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leverLInaptitude(HttpServletRequest requete, @PathVariable("identifiant") UUID usager) {
        inaptitude.lever(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager));
    }

    @PostMapping("/representants")
    @ResponseStatus(HttpStatus.CREATED)
    public DesignerUnRepresentant.Designation designerUnRepresentant(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @Valid @RequestBody DemandeDesignation demande) {
        return designer.designer(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new DesignerUnRepresentant.CommandeDesignation(demande.compte(), demande.titre().commande()));
    }

    @PostMapping("/representants/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public DesignerUnRepresentant.InvitationDuRepresentant inviterUnRepresentant(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @Valid @RequestBody DemandeInvitation demande) {
        return designer.inviter(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new DesignerUnRepresentant.CommandeInvitation(demande.nom(), demande.titre().commande(),
                        demande.remise()));
    }

    @PostMapping("/representants/{representation}/revue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reviserLeTitre(HttpServletRequest requete, @PathVariable("identifiant") UUID usager,
                        @PathVariable UUID representation, @Valid @RequestBody DemandeTitre demande) {
        tenir.reviser(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), representation,
                demande.commande());
    }

    @PostMapping("/representants/{representation}/fin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void mettreFinALaRepresentation(HttpServletRequest requete, @PathVariable("identifiant") UUID usager,
                          @PathVariable UUID representation) {
        tenir.mettreFin(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), representation);
    }
}
