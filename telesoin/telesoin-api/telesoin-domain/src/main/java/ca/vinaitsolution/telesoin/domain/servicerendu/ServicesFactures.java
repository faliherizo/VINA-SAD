package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.List;

/**
 * Port de lecture du service facturé (critère 7.4, ADR-0071), offert par la facturation des prestataires : les lignes
 * des factures reçues pour des services rendus sur la période, avec leurs écarts.
 */
public interface ServicesFactures {

    /** Les lignes facturées dont le jour de service tombe du premier au dernier jour, compris. */
    List<ServiceFacture> du(ContexteAutorisation contexte, LocalDate du, LocalDate au);
}
