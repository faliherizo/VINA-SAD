package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les factures de prestataires, leurs lignes rapprochées et leurs décisions, en ajout seul (critère 9.1, ADR-0067). */
public interface DepotFactures {

    void enregistrer(FactureDePrestataire facture);

    void decider(FactureDePrestataire decidee);

    Optional<FactureDePrestataire> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Les plus récentes, d'un prestataire ou de tous. */
    List<FactureDePrestataire> recentes(ContexteAutorisation contexte, Optional<UUID> partenaire, int limite);
}
