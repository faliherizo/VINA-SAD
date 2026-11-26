package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce qu'un tiers est autorisé à faire dans le dossier d'un usager.
 *
 * <p>Chaque permission est explicite : un proche aidant peut être autorisé à recevoir des rappels
 * sans pour autant consulter les mesures. Une portée vide n'a pas de sens et est refusée — donner
 * un accès qui n'autorise rien traduit une erreur de saisie, pas une intention.
 */
public record PorteeConsentement(
        boolean consultationMesures,
        boolean saisieMesures,
        boolean receptionNotifications) {

    public PorteeConsentement {
        if (!consultationMesures && !saisieMesures && !receptionNotifications) {
            throw new RegleMetierViolee("refus.domaine.consentement.consentement-doit-accorder-moins-permission",
                    "Un consentement doit accorder au moins une permission.");
        }
    }

    public static PorteeConsentement consultationSeule() {
        return new PorteeConsentement(true, false, false);
    }

    public static PorteeConsentement soutienComplet() {
        return new PorteeConsentement(true, true, true);
    }
}
