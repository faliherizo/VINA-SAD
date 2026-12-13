package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.plateforme.ContratDuDepotDesJoursFeries;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.JournalDeLExploitation;
import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDuRegistreDesIncidents;
import ca.vinaitsolution.telesoin.infrastructure.persistance.JoursFeriesJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDesIncidentsJpa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA du paramétrage de l'établissement et de la plateforme, sur SQL Server réel (US-609-h8,
 * ADR-0229) : moteurs d'IA, réglages des modules et leurs versions, contacts, cycles de vie, surcharges de libellés et
 * de paramètres, chaque appel sous la portée de l'établissement qu'il vise; notes de version, empreinte
 * d'environnement, journal de l'exploitation, registre des incidents et jours fériés, communs à la plateforme. Les
 * contrats communs aux doubles en mémoire (jours fériés, incidents) y sont joués tels quels.
 */
@DisplayName("Dépôts JPA du paramétrage et de la plateforme sur SQL Server : contrat commun aux SGBD")
class DepotsDuParametrageEtDeLaPlateformeJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDuParametrageDeLEtablissement, ContratDeLaPlateforme {

    @Autowired private DepotChoixDesMoteursIa moteursIa;
    @Autowired private DepotConfigurationsDesModules configurations;
    @Autowired private DepotContacts contacts;
    @Autowired private DepotCyclesDeVie cycles;
    @Autowired private DepotSurchargesDeLibelles libelles;
    @Autowired private DepotSurchargesDeParametres parametres;
    @Autowired private DepotNotesDeVersion notes;
    @Autowired private DepotEmpreinteDEnvironnement empreinte;
    @Autowired private DepotJournal journal;
    @Autowired private JournalDeLExploitation exploitation;
    @Autowired private RegistreDesIncidentsJpa incidents;
    @Autowired private JoursFeriesJpa joursFeries;

    @Override
    public DepotChoixDesMoteursIa depotDesMoteursIa() {
        return moteursIa;
    }

    @Override
    public DepotConfigurationsDesModules depotDesConfigurationsDesModules() {
        return configurations;
    }

    @Override
    public DepotContacts depotDesContacts() {
        return contacts;
    }

    @Override
    public DepotCyclesDeVie depotDesCyclesDeVie() {
        return cycles;
    }

    @Override
    public DepotSurchargesDeLibelles depotDesSurchargesDeLibelles() {
        return libelles;
    }

    @Override
    public DepotSurchargesDeParametres depotDesSurchargesDeParametres() {
        return parametres;
    }

    @Override
    public DepotNotesDeVersion depotDesNotesDeVersion() {
        return notes;
    }

    @Override
    public DepotEmpreinteDEnvironnement depotDeLEmpreinte() {
        return empreinte;
    }

    @Override
    public DepotJournal depotDuJournal() {
        return journal;
    }

    @Override
    public JournalDeLExploitation journalDeLExploitation() {
        return exploitation;
    }

    @Override
    public JournalDesSignauxDAlerte journalDesSignaux() {
        return incidents;
    }

    @Override
    public DepotJoursFeries depotDesJoursFeries() {
        return joursFeries;
    }

    @Nested
    @DisplayName("Contrat commun des jours fériés")
    class JoursFeriesDuContrat extends ContratDuDepotDesJoursFeries {

        @Override
        protected DepotJoursFeries depot() {
            return joursFeries;
        }

        @Override
        protected JoursFeries lecture() {
            return joursFeries;
        }
    }

    @Nested
    @DisplayName("Contrat commun du registre des incidents")
    class RegistreDesIncidentsDuContrat extends ContratDuRegistreDesIncidents {

        @Override
        protected JournalDesSignauxDAlerte journal() {
            return incidents;
        }

        @Override
        protected SourceDIncidents source() {
            return incidents;
        }
    }
}
