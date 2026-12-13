package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche;
import ca.vinaitsolution.telesoin.application.usager.ReinitialiserLeSecondFacteurDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.RevoquerLInvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.identite.ModeDeVerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDIdentite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Le portail de l'usager, au dossier, pour le personnel (US-642, ADR-0244) : invitations de l'usager et de ses proches,
 * leur révocation, et la liaison des comptes de proches aidants; la réémission de l'invitation de l'usager et la
 * réinitialisation de son second facteur après vérification d'identité (US-645). Les droits se décident dans les cas
 * d'utilisation; le jeton et le code ne sortent qu'une fois, dans la réponse de l'émission.
 */
@RestController
@RequestMapping("/api/registre-usagers/{identifiant}/portail")
public class PortailDeLUsagerController {

    private final InviterAuPortail inviter;
    private final RevoquerLInvitationAuPortail revoquer;
    private final ConsulterLePortailDeLUsager consulter;
    private final LierUnProche lier;
    private final ReinitialiserLeSecondFacteurDeLUsager secondFacteur;
    private final FournisseurContexte fournisseurContexte;

    public PortailDeLUsagerController(InviterAuPortail inviter, RevoquerLInvitationAuPortail revoquer,
                                      ConsulterLePortailDeLUsager consulter, LierUnProche lier,
                                      ReinitialiserLeSecondFacteurDeLUsager secondFacteur,
                                      FournisseurContexte fournisseurContexte) {
        this.inviter = inviter;
        this.revoquer = revoquer;
        this.consulter = consulter;
        this.lier = lier;
        this.secondFacteur = secondFacteur;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * L'invitation à émettre : l'usager, ou un nouveau proche avec la portée que l'usager lui accorde; et sa remise
     * (US-644). Sans canaux, tout se remet à l'écran; sans langue, les messages partent en français. Aucune adresse
     * ni aucun numéro ne se saisit ici : la remise à distance part aux coordonnées de la fiche.
     */
    public record DemandeInvitation(@NotNull NatureDInvitation nature, @Size(max = 128) String nomDuProche,
                                    boolean consultation, boolean saisie, boolean notifications,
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

    /** La remise d'une invitation réémise (US-645) : les mêmes canaux et la même langue qu'une invitation. */
    public record DemandeReemission(CanalDeRemise canalDuLien, CanalDeRemise canalDuCode,
                                    @Pattern(regexp = "(?i)(fr|en)(-CA)?") String langue) {

        CommandeDeRemise remise() {
            return new DemandeInvitation(NatureDInvitation.USAGER, null, false, false, false, canalDuLien, canalDuCode,
                    langue).remise();
        }
    }

    /**
     * La vérification d'identité qui précède la réinitialisation du second facteur (US-645) : en personne, la pièce
     * attestée; par questions, les réponses dans l'ordre des énoncés.
     */
    public record DemandeReinitialisation(@NotNull ModeDeVerificationDIdentite verification, boolean pieceVerifiee,
                                          @Size(max = 5) List<@NotNull @Size(max = 256) String> reponses) {

        /** Masqué : les réponses ne vont dans aucun journal. */
        @Override
        public String toString() {
            return "DemandeReinitialisation[" + verification + ", réponses masquées]";
        }
    }

    /** Le compte de proche à lier, par son identifiant de connexion, et sa portée. */
    public record DemandeLiaison(@NotBlank @Size(max = 128) String identifiant, boolean consultation, boolean saisie,
                                 boolean notifications) {
    }

    /** L'identifiant du consentement qui lie le proche. */
    public record Liaison(String consentement) {
    }

    @GetMapping
    public ConsulterLePortailDeLUsager.VuePortail portail(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager) {
        return consulter.consulter(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager));
    }

    @PostMapping("/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InviterAuPortail.InvitationRemise inviter(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @Valid @RequestBody DemandeInvitation demande) {
        CommandeDeRemise remise = demande.remise();
        if (demande.nature() == NatureDInvitation.USAGER) {
            return inviter.inviterLUsager(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), remise);
        }
        return inviter.inviterUnProche(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new InviterAuPortail.CommandeProche(demande.nomDuProche(), demande.consultation(), demande.saisie(),
                        demande.notifications()), remise);
    }

    /** Réémet l'invitation de l'usager (US-645) : la précédente est révoquée une fois la nouvelle remise. */
    @PostMapping("/invitations/reemission")
    @ResponseStatus(HttpStatus.CREATED)
    public InviterAuPortail.InvitationRemise reemettre(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @Valid @RequestBody DemandeReemission demande) {
        return inviter.reemettreALUsager(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                demande.remise());
    }

    /** Les énoncés des questions de récupération du compte de l'usager, à lui poser (US-645). */
    @GetMapping("/compte/questions")
    public ReinitialiserLeSecondFacteurDeLUsager.Enonces questions(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager) {
        return secondFacteur.enonces(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager));
    }

    /** Réinitialise le second facteur du compte de l'usager après vérification de son identité (US-645). */
    @PostMapping("/compte/second-facteur/reinitialisation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reinitialiserLeSecondFacteur(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @Valid @RequestBody DemandeReinitialisation demande) {
        secondFacteur.reinitialiser(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new VerificationDIdentite(demande.verification(), demande.pieceVerifiee(), demande.reponses()));
    }

    @PostMapping("/invitations/{invitation}/revocation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoquer(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @PathVariable UUID invitation) {
        revoquer.revoquer(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), invitation);
    }

    @PostMapping("/proches")
    @ResponseStatus(HttpStatus.CREATED)
    public Liaison lier(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @Valid @RequestBody DemandeLiaison demande) {
        return new Liaison(lier.lier(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new LierUnProche.CommandeLiaison(demande.identifiant(), demande.consultation(), demande.saisie(),
                        demande.notifications())).toString());
    }

    @DeleteMapping("/proches/{consentement}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delier(HttpServletRequest requete,
            @PathVariable("identifiant") UUID usager, @PathVariable UUID consentement) {
        lier.delier(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), consentement);
    }
}
