package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;

/**
 * Ce que la rédaction et la lecture des plans lisent des gabarits (ADR-0142) : le gabarit qu'un type suit à
 * l'ouverture d'un plan, et la version qu'une version de plan cite. Chaque lecture est bornée à l'établissement.
 */
public interface LectureDesGabaritsDePlan {

    /** Sans gabarit : chaque type reste en forme libre, comme avant ADR-0142. */
    LectureDesGabaritsDePlan AUCUN = new LectureDesGabaritsDePlan() {
        @Override
        public Optional<GabaritDePlan> applicable(IdentifiantEtablissement etablissement, IdentifiantValeur type) {
            return Optional.empty();
        }

        @Override
        public Optional<GabaritDePlan> version(IdentifiantEtablissement etablissement, ReferenceDeGabarit reference) {
            return Optional.empty();
        }
    };

    /** La version du gabarit que l'activation la plus récente de ce type désigne, s'il y en a une. */
    Optional<GabaritDePlan> applicable(IdentifiantEtablissement etablissement, IdentifiantValeur type);

    /** Cette version précise du gabarit. */
    Optional<GabaritDePlan> version(IdentifiantEtablissement etablissement, ReferenceDeGabarit reference);
}
