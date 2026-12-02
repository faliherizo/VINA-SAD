package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Le seuil de durée d'un type d'absence (US-584, ADR-0186) : au-delà de ce nombre de jours, la continuité propose
 * le transfert temporaire de la charge de l'intervenant absent; jusqu'à ce nombre, la réaffectation occurrence par
 * occurrence. L'établissement le règle par type, comme attribut du référentiel « type-d-absence ».
 */
public record SeuilDeTransfertTemporaire(int jours) {

    public SeuilDeTransfertTemporaire {
        if (jours < ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MINIMAL
                || jours > ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.continuite.seuil-transfert-entre-bornes",
                    "Le seuil de transfert d'un type d'absence compte de {{minimum}} à {{maximum}} jours.",
                    ParametreDeRefus.nombre("minimum", ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MINIMAL),
                    ParametreDeRefus.nombre("maximum", ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MAXIMAL));
        }
    }

    /**
     * Le seuil que porte l'attribut d'un type, ou celui par défaut si la valeur n'en porte pas : une valeur créée
     * avant l'attribut ne bloque pas la proposition. Le schéma du référentiel valide l'attribut à la saisie; une
     * valeur hors bornes n'arrive donc que d'une écriture directe en base, et elle est refusée.
     */
    public static SeuilDeTransfertTemporaire selon(Optional<String> attribut) {
        return new SeuilDeTransfertTemporaire(attribut.map(String::strip).filter(texte -> texte.matches("\\d{1,4}"))
                .map(Integer::parseInt).orElse(ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_PAR_DEFAUT));
    }

    /** Vrai si une absence de tant de jours va au-delà du seuil. */
    public boolean estDepassePar(long joursDAbsence) {
        return joursDAbsence > jours;
    }
}
