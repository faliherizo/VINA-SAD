package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.GererLeSecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Second facteur d'authentification — inscription, confirmation, retrait.
 *
 * <p>Sous « /api/second-facteur » et non sous « /api/session » : ce n'est pas une étape de
 * connexion mais un réglage de compte, qu'on fait une fois, à froid, depuis « Mon compte ». La
 * seconde étape de la connexion, elle, vit avec la session — c'est un moment, non un réglage.
 *
 * <p>Aucune adresse ne rend le secret après l'inscription. Il est montré une fois, au moment où la
 * personne l'enregistre dans son application ; le relire plus tard reviendrait à distribuer la
 * clef du facteur à quiconque emprunte une session ouverte.
 */
@RestController
@RequestMapping("/api/second-facteur")
public class SecondFacteurController {

    private final GererLeSecondFacteur gererLeSecondFacteur;
    private final FournisseurContexte fournisseurContexte;

    public SecondFacteurController(GererLeSecondFacteur gererLeSecondFacteur,
                                   FournisseurContexte fournisseurContexte) {
        this.gererLeSecondFacteur = gererLeSecondFacteur;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeConfirmation(@NotBlank String code) {
    }

    @GetMapping
    public GererLeSecondFacteur.EtatDuFacteur etat(HttpServletRequest requete) {
        return gererLeSecondFacteur.etat(contexte(requete));
    }

    /** Amorce : rend le secret et l'adresse que lit un code graphique. Rien n'est encore exigé. */
    @PostMapping
    public GererLeSecondFacteur.Amorce amorcer(HttpServletRequest requete) {
        return gererLeSecondFacteur.amorcer(contexte(requete));
    }

    /**
     * Confirme l'inscription et rend les codes de secours.
     *
     * <p>Ces codes ne sont rendus qu'ici, une seule fois. L'écran doit donc les faire imprimer ou
     * recopier avant de poursuivre : les redemander plus tard n'est pas possible, seulement les
     * renouveler — ce qui annule les précédents.
     */
    @PostMapping("/confirmation")
    public List<String> confirmer(HttpServletRequest requete,
                                  @Valid @RequestBody DemandeConfirmation demande) {
        List<String> codesDeSecours = gererLeSecondFacteur.confirmer(contexte(requete), demande.code());
        // Devis 18.5 : le facteur imposé est désormais actif; la session cesse d'être limitée à
        // son enrôlement.
        EtablirLaSessionHttp.constaterLEnrolement(requete.getSession(false));
        return codesDeSecours;
    }

    @PostMapping("/codes-de-secours")
    public List<String> renouvelerLesCodesDeSecours(HttpServletRequest requete) {
        return gererLeSecondFacteur.renouvelerLesCodesDeSecours(contexte(requete));
    }

    @DeleteMapping
    public void retirer(HttpServletRequest requete) {
        gererLeSecondFacteur.retirer(contexte(requete));
    }

    /**
     * Retrait par l'administration : le téléphone perdu, cassé, ou la personne partie.
     *
     * <p>Nécessaire — sans lui, un appareil perdu enfermerait quelqu'un hors de son compte pour
     * toujours — et c'est le point faible du dispositif, puisqu'il ramène le compte au mot de passe
     * seul. D'où la journalisation, et d'où le fait qu'il n'existe pas d'adresse symétrique pour
     * <em>inscrire</em> un facteur à la place d'autrui.
     */
    @DeleteMapping("/comptes/{identifiantCompte}")
    public void retirerPourAutrui(HttpServletRequest requete,
                                  @PathVariable String identifiantCompte) {
        gererLeSecondFacteur.retirerPourAutrui(contexte(requete), identifiantCompte);
    }

    /**
     * Le contexte de la personne, nommée par l'identifiant de connexion de sa session (US-643) : c'est sous lui que la
     * connexion cherche le facteur. Pour un usager, l'identité du contexte est l'UUID de sa fiche, non son compte; sans
     * cette substitution, son facteur s'inscrivait sous un nom que la connexion ne lit jamais.
     */
    private ContexteAutorisation contexte(HttpServletRequest requete) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return EtablirLaSessionHttp.compteDeConnexion(requete.getSession(false))
                .filter(compte -> !compte.equals(contexte.identifiantUtilisateur()))
                .map(compte -> new ContexteAutorisation(compte, contexte.etablissement(), contexte.equipes(),
                        contexte.roles(), contexte.permissions(), contexte.permissionsDEquipe()))
                .orElse(contexte);
    }
}
