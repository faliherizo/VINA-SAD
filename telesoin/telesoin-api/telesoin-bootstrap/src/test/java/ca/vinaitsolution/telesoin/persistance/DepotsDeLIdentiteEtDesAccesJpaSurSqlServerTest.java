package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.application.donnees.ComptesSubsistants;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.libelle.DepotPreferencesDeLangue;
import ca.vinaitsolution.telesoin.infrastructure.journal.RegistreDesTentativesInconnues;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA de l'identité, des accès et de la sécurité applicative, sur SQL Server réel (US-609-h7,
 * ADR-0229) : comptes en vigueur, langue, accès locaux, fédération, liaisons, clients externes, rôles et leur
 * historique, champs d'exercice, incompatibilités, sels, registre des clés et tentatives sur compte inconnu, chaque
 * appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA de l'identité et des accès sur SQL Server : contrat commun aux SGBD")
class DepotsDeLIdentiteEtDesAccesJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesComptesEtDeLaFederation, ContratDesRolesEtDesCles {

    @Autowired private ComptesEnVigueur enVigueur;
    @Autowired private ComptesSubsistants subsistants;
    @Autowired private DepotPreferencesDeLangue preferences;
    @Autowired private DepotAccesLocaux accesLocaux;
    @Autowired private DepotConfigurationsDeFederation federations;
    @Autowired private DepotLiaisonsInstitutionnelles liaisons;
    @Autowired private DepotClientsExternes clientsExternes;
    @Autowired private DepotRolesDEtablissement roles;
    @Autowired private DepotAttributionsDeRoles attributions;
    @Autowired private DepotChampsDExercice champs;
    @Autowired private DepotIncompatibilitesDePermissions incompatibilites;
    @Autowired private DepotSelsEnveloppes sels;
    @Autowired private RegistreDesCles cles;
    @Autowired private RegistreDesTentativesInconnues tentatives;

    @Override
    public ComptesEnVigueur comptesEnVigueur() {
        return enVigueur;
    }

    @Override
    public ComptesSubsistants comptesSubsistants() {
        return subsistants;
    }

    @Override
    public DepotPreferencesDeLangue depotDesPreferences() {
        return preferences;
    }

    @Override
    public DepotAccesLocaux depotDesAccesLocaux() {
        return accesLocaux;
    }

    @Override
    public DepotConfigurationsDeFederation depotDesFederations() {
        return federations;
    }

    @Override
    public DepotLiaisonsInstitutionnelles depotDesLiaisons() {
        return liaisons;
    }

    @Override
    public DepotClientsExternes depotDesClientsExternes() {
        return clientsExternes;
    }

    @Override
    public DepotRolesDEtablissement depotDesRoles() {
        return roles;
    }

    @Override
    public DepotAttributionsDeRoles depotDesAttributions() {
        return attributions;
    }

    @Override
    public DepotChampsDExercice depotDesChampsDExercice() {
        return champs;
    }

    @Override
    public DepotIncompatibilitesDePermissions depotDesIncompatibilites() {
        return incompatibilites;
    }

    @Override
    public DepotSelsEnveloppes depotDesSels() {
        return sels;
    }

    @Override
    public RegistreDesCles registreDesCles() {
        return cles;
    }

    @Override
    public RegistreDesTentativesInconnues registreDesTentatives() {
        return tentatives;
    }
}
