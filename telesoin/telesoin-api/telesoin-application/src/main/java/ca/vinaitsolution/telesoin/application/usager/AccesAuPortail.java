package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerDejaOuvert;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerSuspendu;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.Comparator;
import java.util.Optional;

/**
 * Les deux gardes communes aux gestes du portail de l'usager (US-642, ADR-0244) : la permission d'inviter, tenue par
 * les rôles de départ d'inscription et d'intervenant, et une fiche lisible dans l'établissement. Le refus vient avant
 * toute lecture : il ne dit rien de la fiche.
 */
final class AccesAuPortail {

    /** Inviter au portail, et tenir les accès de l'usager et de ses proches. */
    static final String INVITER = "usager.comptes.inviter";

    /** Lier un proche recueille le consentement de l'usager : la permission des consentements s'y ajoute. */
    static final String GERER_LES_CONSENTEMENTS = "usager.consentements.gerer";

    private AccesAuPortail() {
    }

    static void exigerLaPermission(ContexteAutorisation contexte) {
        contexte.exigerPermission(INVITER, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);
    }

    static void exigerLesPermissionsDeLiaison(ContexteAutorisation contexte) {
        exigerLaPermission(contexte);
        contexte.exigerPermission(GERER_LES_CONSENTEMENTS, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);
    }

    /** Le compte de l'usager porte l'UUID de sa fiche pour identité métier (ADR-0244) : un seul compte actif. */
    static void exigerAucunCompte(DepotComptes comptes, ContexteAutorisation contexte, IdentifiantUsager usager) {
        boolean dejaOuvert = comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                .anyMatch(compte -> compte.estActif() && compte.roles().contains(Role.ROLE_TS_USAGER)
                        && usager.toString().equals(compte.identifiantMetier()));
        if (dejaOuvert) {
            throw new CompteDUsagerDejaOuvert();
        }
    }

    /**
     * Le compte d'usager de cette fiche dans l'établissement du contexte, actif ou non (US-645) : l'actif d'abord, s'il
     * en est un.
     */
    static Optional<CompteUtilisateur> compteDeLaFiche(DepotComptes comptes, ContexteAutorisation contexte,
                                                       IdentifiantUsager usager) {
        return comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> compte.roles().contains(Role.ROLE_TS_USAGER)
                        && usager.toString().equals(compte.identifiantMetier()))
                .min(Comparator.comparing(compte -> compte.estActif() ? 0 : 1));
    }

    /** Un compte suspendu ne se rouvre ni par une invitation ni par une réémission (US-645). */
    static void exigerAucunCompteSuspendu(DepotComptes comptes, ContexteAutorisation contexte,
                                          IdentifiantUsager usager) {
        if (compteDeLaFiche(comptes, contexte, usager).filter(compte -> !compte.estActif()).isPresent()) {
            throw new CompteDUsagerSuspendu();
        }
    }

    static Usager exigerLaFiche(DepotUsagers usagers, ContexteAutorisation contexte, IdentifiantUsager usager) {
        return usagers.parIdentifiant(contexte, usager).orElseThrow(() -> new RessourceIntrouvable(
                "refus.application.usager.usager-introuvable", "Usager introuvable."));
    }
}
