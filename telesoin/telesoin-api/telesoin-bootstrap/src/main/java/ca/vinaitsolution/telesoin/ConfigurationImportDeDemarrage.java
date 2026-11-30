package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.demarrage.ImporterLesDonneesDeDemarrage;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.EcritureAtomique;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Importation initiale des dossiers de démarrage (critère 19.13, ADR-0128). */
@Configuration
public class ConfigurationImportDeDemarrage {

    /** Seule la télésurveillance ouvre un protocole; l'import en tient compte (ADR-0166). */
    private static final CleDeModule TELESURVEILLANCE = new CleDeModule("telesurveillance");

    @Bean
    public ImporterLesDonneesDeDemarrage importerLesDonneesDeDemarrage(
            DepotUsagers usagers, DepotEpisodesSuivi suivis, DepotArchives archives,
            DepotRedactionProtocoles protocoles, DepotOrganisation organisation, DepotRapportsDeDemarrage rapports,
            TransactionUnique transaction, CalendrierDesEtablissements calendrier, GardeDesModules garde) {
        return new ImporterLesDonneesDeDemarrage(
                new ImporterLesDonneesDeDemarrage.Registres(usagers, suivis, archives),
                new ImporterLesDonneesDeDemarrage.Referentiels(
                        (contexte, code, version) -> protocoles.version(contexte, code, version).isPresent(), organisation,
                        contexte -> garde.estActif(contexte, TELESURVEILLANCE)),
                new ImporterLesDonneesDeDemarrage.Ecriture(rapports, ecritureAtomique(transaction), UUID::randomUUID),
                calendrier);
    }

    /** La transaction unique de la base (ADR-0044) sert aussi l'import : le port du démarrage n'en est qu'un nom. */
    static EcritureAtomique ecritureAtomique(TransactionUnique transaction) {
        return new EcritureAtomique() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return transaction.executer(travail);
            }
        };
    }
}
