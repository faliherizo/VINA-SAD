package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;

/**
 * Ce que lisent les cas d'utilisation de la médication en SAD (addenda 1, Q40; ADR-0176) : le profil médicamenteux
 * existant, les administrations et le suivi consignés, la portée du dossier et les référentiels de l'établissement.
 */
public record SourcesDuSuiviDeLaMedication(DepotMedication medication,
                                           DepotAdministrationsDeMedicament administrations,
                                           DepotObservationsDeLaMedication observations, PorteeDuDossier portee,
                                           ConsulterLesReferentiels referentiels) {
}
