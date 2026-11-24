package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Set;
import java.util.UUID;

/**
 * Port de l'effacement des contenus rangés hors de la base — documents et médias joints aux dossiers (critère 3.7,
 * ADR-0061) — que la destruction efface après les lignes qui les décrivent (FONC-S06, FONC-S07).
 */
public interface EffacementDesContenus {

    /** Aucun contenu hors de la base : rien à effacer. */
    EffacementDesContenus AUCUN = new EffacementDesContenus() {
        @Override
        public int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
            return 0;
        }

        @Override
        public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
            return 0;
        }

        @Override
        public int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                    Set<UUID> pieces) {
            return 0;
        }
    };

    /** Efface les contenus de l'usager; rend leur nombre. */
    int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager);

    /** Efface les contenus de l'établissement; rend leur nombre. */
    int effacerLEtablissement(IdentifiantEtablissement etablissement);

    /**
     * Efface les contenus de ces pièces de l'usager, et d'elles seules (ADR-0091); rend le nombre effacé. Une pièce
     * dont le contenu est déjà absent ne lève pas : l'effacement se rejoue sans dommage.
     */
    int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager, Set<UUID> pieces);
}
