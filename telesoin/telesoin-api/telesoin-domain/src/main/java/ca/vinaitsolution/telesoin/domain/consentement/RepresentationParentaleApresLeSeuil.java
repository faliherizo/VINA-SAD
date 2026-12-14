package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une qualité liée à la minorité — l'autorité parentale — ne représente plus l'usager qui a atteint le seuil d'âge,
 * quand l'établissement l'a ainsi réglé (US-646, DYN-05 {@code accesDuParentApresLeSeuil}, ADR-0263).
 */
public class RepresentationParentaleApresLeSeuil extends RegleMetierViolee {

    public RepresentationParentaleApresLeSeuil() {
        super("refus.domaine.consentement.representation-parentale-apres-le-seuil",
                "L'usager a atteint le seuil d'âge : l'établissement ne maintient pas la représentation au titre de "
                        + "l'autorité parentale.");
    }
}
