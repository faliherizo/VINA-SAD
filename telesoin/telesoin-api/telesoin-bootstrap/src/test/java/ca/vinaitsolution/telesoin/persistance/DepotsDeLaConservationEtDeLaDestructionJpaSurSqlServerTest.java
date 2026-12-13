package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA de la conservation, de la réversibilité et de la destruction, sur SQL Server réel (US-609-h11,
 * ADR-0229) : calendrier, gels, épurations, archives et faits de conservation; clés du destinataire, paquets, demandes
 * de transmission, fins de contrat et destructions — chaque appel sous la portée de l'établissement qu'il vise, les
 * gestes concurrents lancés ensemble.
 */
@DisplayName("Dépôts JPA de la conservation et de la destruction sur SQL Server : contrat commun aux SGBD")
class DepotsDeLaConservationEtDeLaDestructionJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDeLaConservation, ContratDeLaReversibiliteEtDeLaDestruction {

    @Autowired private DepotCalendrierDeConservation calendrier;
    @Autowired private DepotGelsDeConservation gels;
    @Autowired private DepotEpurations epurations;
    @Autowired private DepotArchives archives;
    @Autowired private FaitsDeConservation faits;
    @Autowired private DepotDestructions destructions;
    @Autowired private DepotClesDuDestinataire cles;
    @Autowired private DepotPaquetsDeDonnees paquets;
    @Autowired private DepotDemandesDeTransmission demandes;
    @Autowired private DepotFinsDeContrat finsDeContrat;

    @Override
    public DepotCalendrierDeConservation depotDuCalendrier() {
        return calendrier;
    }

    @Override
    public DepotGelsDeConservation depotDesGels() {
        return gels;
    }

    @Override
    public DepotEpurations depotDesEpurations() {
        return epurations;
    }

    @Override
    public DepotArchives depotDesArchives() {
        return archives;
    }

    @Override
    public FaitsDeConservation faitsDeConservation() {
        return faits;
    }

    @Override
    public DepotDestructions depotDesDestructions() {
        return destructions;
    }

    @Override
    public DepotClesDuDestinataire depotDesCles() {
        return cles;
    }

    @Override
    public DepotPaquetsDeDonnees depotDesPaquets() {
        return paquets;
    }

    @Override
    public DepotDemandesDeTransmission depotDesDemandes() {
        return demandes;
    }

    @Override
    public DepotFinsDeContrat depotDesFinsDeContrat() {
        return finsDeContrat;
    }
}
