package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des cibles d'indicateurs (addenda 1, Q33; ADR-0175; ADR-0229). Une version s'insère et ne se réécrit
 * jamais : l'entité est immuable, et la base refuse toute mise à jour ou suppression hors destruction de fin de
 * contrat.
 */
@Repository
public class DepotCiblesDIndicateursJpa implements DepotCiblesDIndicateurs {

    private final CiblesDIndicateursRepository lignes;

    public DepotCiblesDIndicateursJpa(CiblesDIndicateursRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional
    public void declarer(CibleDIndicateur cible) {
        lignes.save(CibleDIndicateurJpa.de(cible));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CibleDIndicateur> versions(ContexteAutorisation contexte) {
        return lignes.findByEtablissementOrderByDeclareeLeAscIdentifiantAsc(contexte.etablissement().code()).stream()
                .map(CibleDIndicateurJpa::versDomaine).toList();
    }
}
