package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;

/** Les tarifs des ententes, en ajout seul (critère 9.1, ADR-0067). */
public interface DepotTarifs {

    void ajouter(Tarif tarif);

    List<Tarif> duPartenaire(ContexteAutorisation contexte, UUID partenaire);
}
