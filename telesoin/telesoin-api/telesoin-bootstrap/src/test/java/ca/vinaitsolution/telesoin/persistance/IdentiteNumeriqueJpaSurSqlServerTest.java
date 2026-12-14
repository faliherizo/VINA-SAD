package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.identite.ContratDeLIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des deux ports de l'identité numérique citoyenne sur SQL Server réel (US-649, ADR-0264, Liquibase 398) : le
 * même que celui du double en mémoire. Chaque appel s'exécute restreint à l'établissement qu'il vise; la liste des
 * fournisseurs actifs, lue par l'écran de connexion avant toute session, sous le contournement nommé
 * {@code authentification}, comme sous {@code @HorsCloisonnement} en service.
 */
@DisplayName("Identité numérique citoyenne sur SQL Server : contrat commun aux SGBD (US-649)")
class IdentiteNumeriqueJpaSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private DepotFederationsCitoyennes federations;
    @Autowired private DepotLiaisonsALIdentiteNumerique liaisons;

    @Nested
    @DisplayName("Contrat de l'identité numérique")
    class Contrat extends ContratDeLIdentiteNumerique {

        @Override
        protected DepotFederationsCitoyennes federations() {
            DepotFederationsCitoyennes restreint = sousLaPortee(DepotFederationsCitoyennes.class, federations);
            return new DepotFederationsCitoyennes() {
                @Override
                public Optional<FederationCitoyenne> de(IdentifiantEtablissement etablissement) {
                    return restreint.de(etablissement);
                }

                @Override
                public List<FederationCitoyenne> actives() {
                    return cloisonnement().contourner(MotifDeContournement.AUTHENTIFICATION, federations::actives);
                }

                @Override
                public void enregistrer(FederationCitoyenne federation) {
                    restreint.enregistrer(federation);
                }
            };
        }

        @Override
        protected DepotLiaisonsALIdentiteNumerique liaisons() {
            return sousLaPortee(DepotLiaisonsALIdentiteNumerique.class, liaisons);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }
    }
}
