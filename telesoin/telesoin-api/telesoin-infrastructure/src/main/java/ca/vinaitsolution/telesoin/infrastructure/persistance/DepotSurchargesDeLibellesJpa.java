package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historique des surcharges de libellés (critère 1.2, ADR-0087, Liquibase 127; ADR-0229) : ajout seul, que la base
 * garantit; aucune mise à jour.
 *
 * <p>L'ordre de lecture est celui de la saisie, le rang attribué par la base départageant deux saisies du même
 * instant : la plus récente fait foi.
 */
@Repository
public class DepotSurchargesDeLibellesJpa implements DepotSurchargesDeLibelles {

    private final SurchargesDeLibellesRepository surcharges;
    private final Supplier<UUID> identifiants;

    @Autowired
    public DepotSurchargesDeLibellesJpa(SurchargesDeLibellesRepository surcharges) {
        this(surcharges, UUID::randomUUID);
    }

    DepotSurchargesDeLibellesJpa(SurchargesDeLibellesRepository surcharges, Supplier<UUID> identifiants) {
        this.surcharges = surcharges;
        this.identifiants = identifiants;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurchargeDeLibelle> historique(IdentifiantEtablissement etablissement) {
        return surcharges.findByEtablissementOrderBySaisieAAscRangAsc(etablissement.code()).stream()
                .map(SurchargeDeLibelleJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeLibelle surcharge) {
        surcharges.saveAndFlush(SurchargeDeLibelleJpa.de(identifiants.get(), etablissement, surcharge));
    }
}
