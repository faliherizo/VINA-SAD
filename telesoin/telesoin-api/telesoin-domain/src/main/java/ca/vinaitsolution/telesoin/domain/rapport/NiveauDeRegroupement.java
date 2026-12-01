package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import java.util.Optional;

/**
 * Les regroupements d'un indicateur d'attente (addenda 1, Q33; ADR-0175) : l'établissement entier, puis chaque
 * programme-service, chaque service — dont la liste d'attente est celle du critère 2.5 — et chaque priorité.
 *
 * <p>Chaque niveau, hormis l'établissement, est une liste de l'établissement (ADR-0004) : la valeur d'un regroupement
 * est une valeur de ce référentiel, jamais un code écrit ici.
 */
public enum NiveauDeRegroupement {

    ETABLISSEMENT(null),
    PROGRAMME(ReferentielsDeLOrganisation.PROGRAMME),
    SERVICE(ReferentielsDeLOrganisation.SERVICE_OFFERT),
    PRIORITE(ReferentielsDesDemandes.PRIORITE);

    private final String referentiel;

    NiveauDeRegroupement(String referentiel) {
        this.referentiel = referentiel;
    }

    /** Le référentiel dont une valeur désigne le regroupement; aucun pour l'établissement entier. */
    public Optional<String> referentiel() {
        return Optional.ofNullable(referentiel);
    }
}
