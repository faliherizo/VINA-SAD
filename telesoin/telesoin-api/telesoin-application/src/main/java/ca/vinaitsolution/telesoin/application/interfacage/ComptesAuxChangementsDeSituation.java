package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.UUID;

/**
 * Ce qu'un changement de situation fait au compte du portail de l'usager (US-645, ADR-0244) : le décès le suspend sans
 * délai, et l'annulation du décès par sa source lève cette suspension-là. Port du module interfaçage, servi par le
 * module usager à la composition : l'interfaçage ne connaît pas les comptes.
 */
public interface ComptesAuxChangementsDeSituation {

    /** Le décès signalé par ce changement : suspendre le compte, révoquer ses invitations. */
    void deces(ContexteAutorisation contexte, IdentifiantUsager usager, UUID changement);

    /** Le décès signalé par ce changement est annulé par sa source : lever la suspension qu'il a causée. */
    void decesAnnule(ContexteAutorisation contexte, IdentifiantUsager usager, UUID changement);
}
