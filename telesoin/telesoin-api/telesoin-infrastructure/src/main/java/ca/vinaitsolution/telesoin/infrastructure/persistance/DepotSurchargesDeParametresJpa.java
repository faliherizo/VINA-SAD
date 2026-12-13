package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historique des surcharges locales des paramètres de modules (ADR-0024, Liquibase 071; ADR-0229) : ajout seul, aucune
 * mise à jour. Les instants sont écrits et lus en UTC, comme pour les autres historiques.
 */
@Repository
public class DepotSurchargesDeParametresJpa implements DepotSurchargesDeParametres {

    private final SurchargesDeParametresRepository surcharges;

    public DepotSurchargesDeParametresJpa(SurchargesDeParametresRepository surcharges) {
        this.surcharges = surcharges;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurchargeDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
        return surcharges.findByEtablissementAndModuleOrderBySaisieAAsc(etablissement.code(), module.valeur())
                .stream().map(SurchargeDeParametreJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeParametre surcharge) {
        surcharges.saveAndFlush(SurchargeDeParametreJpa.de(etablissement, surcharge));
    }
}
