package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Port des déclarations du type de suivi des épisodes, en ajout seul (US-630, ADR-0250). */
public interface DepotTypesDeSuivi {

    void ajouter(DeclarationDuTypeDeSuivi declaration);

    /** L'historique d'un épisode, de la plus ancienne déclaration à la plus récente. */
    List<DeclarationDuTypeDeSuivi> historique(IdentifiantEtablissement etablissement, UUID episode);

    /** Le type en vigueur de chacun de ces épisodes qui en a un : sa déclaration la plus récente. */
    Map<UUID, TypeDeSuivi> enVigueur(IdentifiantEtablissement etablissement, Collection<UUID> episodes);
}
