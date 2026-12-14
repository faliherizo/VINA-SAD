package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.identite.ContratDesGroupesDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Le contrat des ports des groupes du fournisseur, commun au double en mémoire, joué sur Oracle réel contre
 * les dépôts JPA (ADR-0249, ADR-0260) : chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA des groupes du fournisseur sur Oracle : contrat commun aux SGBD")
class DepotsDesGroupesDuFournisseurJpaSurOracleTest extends ContratJpaSurOracle {

    @Autowired private DepotCorrespondancesDeGroupes correspondances;
    @Autowired private DepotPropositionsDeRoles propositions;

    @Nested
    @DisplayName("Contrat des groupes du fournisseur")
    class Contrat extends ContratDesGroupesDuFournisseur {

        @Override
        protected DepotCorrespondancesDeGroupes correspondances() {
            return sousLaPortee(DepotCorrespondancesDeGroupes.class, correspondances);
        }

        @Override
        protected DepotPropositionsDeRoles propositions() {
            return sousLaPortee(DepotPropositionsDeRoles.class, propositions);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }
    }
}
