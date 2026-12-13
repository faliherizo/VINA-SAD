package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.analytique.DepotRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.DepotTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.dictionnaire.DepotDictionnaire;
import ca.vinaitsolution.telesoin.domain.rapport.DepotVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.rapport.FaitsDesDemandesEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DelaisDesDemandesJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDeLActiviteCliniqueJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDeLAdhesionJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDeLUtilisationJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDesAlertesJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDesDelaisDesDemandesJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DetailDuParcJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDesDemandesEnAttenteJpa;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA des rapports, des indicateurs, du détail et du soutien, sur SQL Server réel (US-609-h10,
 * ADR-0229) : sources du détail, délais et attente des demandes, dictionnaire, rapports construits, tableaux de bord,
 * vues enregistrées, accès de soutien et leurs actes — mêmes valeurs exactes sur les deux SGBD.
 */
@DisplayName("Dépôts JPA des rapports, des indicateurs et du soutien sur SQL Server : contrat commun aux SGBD")
class DepotsDesRapportsEtDuSoutienJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesRapportsEtDesIndicateurs, ContratDesDefinitionsDeRapportsEtDuSoutien {

    @Autowired private DetailDeLActiviteCliniqueJpa activiteClinique;
    @Autowired private DetailDeLAdhesionJpa adhesion;
    @Autowired private DetailDeLUtilisationJpa utilisation;
    @Autowired private DetailDesAlertesJpa alertes;
    @Autowired private DetailDuParcJpa parc;
    @Autowired private DetailDesDelaisDesDemandesJpa detailDesDelais;
    @Autowired private DelaisDesDemandesJpa delais;
    @Autowired private FaitsDesDemandesEnAttenteJpa attente;
    @Autowired private DepotDictionnaire dictionnaire;
    @Autowired private DepotRapportsAnalytiques rapports;
    @Autowired private DepotTableauxDeBord tableaux;
    @Autowired private DepotVuesEnregistrees vues;
    @Autowired private DepotAccesDeSoutien soutien;
    @Autowired private RegistreDesActesDeSoutien actes;

    @Override
    public SourceDuDetail detailDeLActiviteClinique() {
        return activiteClinique;
    }

    @Override
    public SourceDuDetail detailDeLAdhesion() {
        return adhesion;
    }

    @Override
    public SourceDuDetail detailDeLUtilisation() {
        return utilisation;
    }

    @Override
    public SourceDuDetail detailDesAlertes() {
        return alertes;
    }

    @Override
    public SourceDuDetail detailDuParc() {
        return parc;
    }

    @Override
    public SourceDuDetail detailDesDelaisDesDemandes() {
        return detailDesDelais;
    }

    @Override
    public DelaisDesDemandesJpa delaisDesDemandes() {
        return delais;
    }

    @Override
    public FaitsDesDemandesEnAttente faitsDesDemandesEnAttente() {
        return attente;
    }

    @Override
    public DepotDictionnaire depotDuDictionnaire() {
        return dictionnaire;
    }

    @Override
    public DepotRapportsAnalytiques depotDesRapportsAnalytiques() {
        return rapports;
    }

    @Override
    public DepotTableauxDeBord depotDesTableauxDeBord() {
        return tableaux;
    }

    @Override
    public DepotVuesEnregistrees depotDesVuesEnregistrees() {
        return vues;
    }

    @Override
    public DepotAccesDeSoutien depotDesAccesDeSoutien() {
        return soutien;
    }

    @Override
    public RegistreDesActesDeSoutien registreDesActesDeSoutien() {
        return actes;
    }
}
