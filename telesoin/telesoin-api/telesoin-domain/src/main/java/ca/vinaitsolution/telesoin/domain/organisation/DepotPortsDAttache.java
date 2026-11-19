package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Port des ports d'attache des intervenants, toujours lus dans l'établissement du contexte. */
public interface DepotPortsDAttache {

    void enregistrer(PortDAttache portDAttache);

    void retirer(ContexteAutorisation contexte, String intervenant);

    Optional<PortDAttache> de(ContexteAutorisation contexte, String intervenant);

    List<PortDAttache> tous(ContexteAutorisation contexte);

    /**
     * Nombre d'intervenants par unité, compté en base : la charge d'un territoire se lit sur des
     * milliers de comptes, non en les chargeant un à un.
     */
    Map<String, Long> intervenantsParUnite(ContexteAutorisation contexte);
}
