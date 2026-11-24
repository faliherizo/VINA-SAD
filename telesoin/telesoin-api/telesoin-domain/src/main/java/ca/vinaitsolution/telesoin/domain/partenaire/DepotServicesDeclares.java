package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les services déclarés par les partenaires et les décisions de l'établissement (critère 8.5, ADR-0081). */
public interface DepotServicesDeclares {

    void declarer(ServiceDeclareParLePartenaire service);

    /** Consigne la décision d'un service; la déclaration elle-même ne change pas. */
    void decider(ServiceDeclareParLePartenaire decide);

    Optional<ServiceDeclareParLePartenaire> service(ContexteAutorisation contexte, UUID identifiant);

    /** Les services de ces mandats, du plus récemment déclaré au plus ancien. */
    List<ServiceDeclareParLePartenaire> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats);
}
