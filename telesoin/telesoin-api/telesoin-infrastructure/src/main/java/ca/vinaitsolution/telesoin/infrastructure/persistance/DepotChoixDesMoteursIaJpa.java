package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historique des moteurs d'IA retenus (Liquibase 074, ADR-0027; ADR-0229) : ajout seul, aucune mise à jour. Un choix
 * saisi au même instant qu'un autre pour le même système est refusé par la clé primaire, à l'écriture même.
 */
@Repository
public class DepotChoixDesMoteursIaJpa implements DepotChoixDesMoteursIa {

    private final ChoixDesMoteursIaRepository choix;

    public DepotChoixDesMoteursIaJpa(ChoixDesMoteursIaRepository choix) {
        this.choix = choix;
    }

    @Override
    @Transactional(readOnly = true)
    public ChoixDesMoteursIa de(IdentifiantEtablissement etablissement) {
        return new ChoixDesMoteursIa(etablissement, choix.findByEtablissementOrderBySaisiAAscSystemeAsc(
                etablissement.code()).stream().map(ChoixDeMoteurIaJpa::versDomaine).toList());
    }

    @Override
    @Transactional
    public void ajouter(IdentifiantEtablissement etablissement, ChoixDeMoteurIa retenu) {
        choix.saveAndFlush(ChoixDeMoteurIaJpa.de(etablissement, retenu));
    }
}
