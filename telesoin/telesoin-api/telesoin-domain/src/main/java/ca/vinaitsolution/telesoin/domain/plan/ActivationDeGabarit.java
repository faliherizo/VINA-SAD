package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Objects;
import java.util.Optional;

/**
 * Le gabarit qu'un type de plan suit dans l'établissement (ADR-0142) : une version précise, ou aucun. Comme le
 * ciblage du type, l'activation se redéfinit en ajout seul; la plus récente fait foi, et une activation sans gabarit
 * rend le type à sa forme libre pour les plans qui s'ouvriront.
 *
 * @param gabarit la version du gabarit que suivront les plans de ce type ouverts dès maintenant, ou aucune
 */
public record ActivationDeGabarit(IdentifiantEtablissement etablissement, IdentifiantValeur type,
                                  Optional<ReferenceDeGabarit> gabarit, SignatureDeVersion definition) {

    public ActivationDeGabarit {
        if (etablissement == null || type == null || definition == null) {
            throw new RegleMetierViolee("refus.domaine.plan.activation-designe-etablissement-type",
                    "Une activation de gabarit désigne son établissement, son type de plan et son auteur.");
        }
        gabarit = Objects.requireNonNullElse(gabarit, Optional.empty());
    }

    public boolean estActive() {
        return gabarit.isPresent();
    }
}
