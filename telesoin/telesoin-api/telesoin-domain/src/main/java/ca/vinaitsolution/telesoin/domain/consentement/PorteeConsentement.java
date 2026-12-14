package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce qu'un tiers est autorisé à faire dans le dossier d'un usager.
 *
 * <p>Chaque permission est explicite : un proche aidant peut être autorisé à recevoir des rappels
 * sans pour autant consulter les mesures. Une portée vide n'a pas de sens et est refusée — donner
 * un accès qui n'autorise rien traduit une erreur de saisie, pas une intention.
 *
 * <p>La portée « représentation » (US-646, ADR-0263) est celle du représentant de l'usager — tuteur, mandataire,
 * titulaire de l'autorité parentale, proche aidant désigné — qui agit <em>pour</em> lui, par son propre compte. Elle
 * suppose les trois autres : un représentant qui ne verrait pas le dossier ne pourrait pas agir à la place de
 * l'usager, et une représentation partielle n'en est pas une.
 */
public record PorteeConsentement(
        boolean consultationMesures,
        boolean saisieMesures,
        boolean receptionNotifications,
        boolean representation) {

    public PorteeConsentement {
        if (!consultationMesures && !saisieMesures && !receptionNotifications) {
            throw new RegleMetierViolee("refus.domaine.consentement.consentement-doit-accorder-moins-permission",
                    "Un consentement doit accorder au moins une permission.");
        }
        if (representation && !(consultationMesures && saisieMesures && receptionNotifications)) {
            throw new RegleMetierViolee("refus.domaine.consentement.representation-exige-portee-complete",
                    "Une portée de représentation accorde la consultation, la saisie et les notifications.");
        }
    }

    /** Une portée de tiers ordinaire, sans représentation. */
    public PorteeConsentement(boolean consultationMesures, boolean saisieMesures, boolean receptionNotifications) {
        this(consultationMesures, saisieMesures, receptionNotifications, false);
    }

    public static PorteeConsentement consultationSeule() {
        return new PorteeConsentement(true, false, false);
    }

    public static PorteeConsentement soutienComplet() {
        return new PorteeConsentement(true, true, true);
    }

    /** La portée du représentant de l'usager (US-646) : tout ce que l'usager ferait lui-même. */
    public static PorteeConsentement deRepresentation() {
        return new PorteeConsentement(true, true, true, true);
    }
}
