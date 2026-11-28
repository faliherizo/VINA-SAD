package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier;
import ca.vinaitsolution.telesoin.application.piecejointe.PiecesJointesAuDossier;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.signature.ScellementDesArchives;
import ca.vinaitsolution.telesoin.infrastructure.donnees.ProducteurDePaquetZip;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Pièces jointes au dossier (critère 3.7, ADR-0061) : dépôt, export et contenus du paquet. L'entrepôt des contenus
 * se choisit par configuration, dans {@link ConfigurationDeLEntrepotDeDocuments} (ADR-0161).
 */
@Configuration
public class ConfigurationDesPiecesJointes {

    /**
     * Les contenus que le paquet d'export verse en clair (critère 3.7, ADR-0061), le sceau de son manifeste et le
     * dossier clinique de chaque usager en FHIR R4 (critères 20.2, 22.1, 22.2, ADR-0113).
     */
    @Bean
    public ProducteurDePaquetZip.Contenus contenusDuPaquet(EntrepotDeDocuments entrepot,
                                                          ChiffrementDesDonnees chiffrement,
                                                          ScellementDesArchives scellement,
                                                          ca.vinaitsolution.telesoin.application.chronologie
                                                                  .ExporterLeDossier exporter,
                                                          org.springframework.transaction.PlatformTransactionManager
                                                                  transactions) {
        // Chaque dossier se produit dans sa propre transaction : le paquet est lu en lecture seule, et un dossier qui
        // ne se produit pas (fiche illisible, module inactif) ne doit pas faire échouer tout le paquet.
        org.springframework.transaction.support.TransactionTemplate parDossier =
                new org.springframework.transaction.support.TransactionTemplate(transactions);
        parDossier.setPropagationBehavior(org.springframework.transaction.TransactionDefinition
                .PROPAGATION_REQUIRES_NEW);
        return new ProducteurDePaquetZip.Contenus(entrepot, chiffrement, scellement, (etablissement, usager, auteur) ->
                parDossier.execute(etat -> exporter.bundlePourLePaquet(ca.vinaitsolution.telesoin.application
                        .chronologie.ExporterLeDossier.contexteDExport(etablissement, auteur), usager)));
    }

    /** Joindre au dossier, après le contrôle antivirus configuré par {@link ConfigurationAntivirus} (ADR-0094). */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public JoindreAuDossier joindreAuDossier(DepotPiecesJointes depot, EntrepotDeDocuments entrepot,
                                             ChiffrementDesDonnees chiffrement, ControleAntivirus antivirus,
                                             DepotUsagers usagers, PorteeDuDossier portee,
                                             ConsulterLesReferentiels referentiels, Clock horloge) {
        return new JoindreAuDossier(new JoindreAuDossier.Stockage(depot, entrepot, chiffrement, antivirus),
                new JoindreAuDossier.Dossiers(usagers, portee, referentiels), horloge, UUID::randomUUID);
    }

    /** Les pièces jointes dans l'export du dossier (critère 3.8, ADR-0130), sous la garde de leur consultation. */
    @Bean
    public PiecesJointesAuDossier piecesJointesAuDossier(DepotPiecesJointes depot, EntrepotDeDocuments entrepot,
                                                         ChiffrementDesDonnees chiffrement, PorteeDuDossier portee,
                                                         ConsulterLesReferentiels referentiels) {
        return new PiecesJointesAuDossier(depot, new PiecesJointesAuDossier.Contenus(entrepot, chiffrement), portee,
                referentiels);
    }
}
