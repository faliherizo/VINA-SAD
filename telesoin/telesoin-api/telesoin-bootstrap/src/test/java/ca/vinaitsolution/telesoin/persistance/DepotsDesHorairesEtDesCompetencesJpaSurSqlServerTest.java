package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.DepotExceptionsDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA des horaires, des compétences et des tournées, sur SQL Server réel (US-609-h4, ADR-0229) :
 * absences, exceptions d'horaire, horaires types, compétences, avis d'affectation et motifs d'écart, chaque appel sous la
 * portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA des horaires et des compétences sur SQL Server : contrat commun aux SGBD")
class DepotsDesHorairesEtDesCompetencesJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesHorairesEtDesCompetences {

    @Autowired private DepotAbsences absences;
    @Autowired private DepotExceptionsDHoraire exceptions;
    @Autowired private DepotHorairesTypes horaires;
    @Autowired private DepotCompetencesDesIntervenants competences;
    @Autowired private DepotAvisDAffectation avis;
    @Autowired private DepotJustificationsDEcart justifications;

    @Override
    public DepotAbsences depotDesAbsences() {
        return absences;
    }

    @Override
    public DepotExceptionsDHoraire depotDesExceptions() {
        return exceptions;
    }

    @Override
    public DepotHorairesTypes depotDesHoraires() {
        return horaires;
    }

    @Override
    public DepotCompetencesDesIntervenants depotDesCompetences() {
        return competences;
    }

    @Override
    public DepotAvisDAffectation depotDesAvis() {
        return avis;
    }

    @Override
    public DepotJustificationsDEcart depotDesJustifications() {
        return justifications;
    }
}
