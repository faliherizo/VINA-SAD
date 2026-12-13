package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versions des règles du calendrier de conservation (Liquibase 082 et 132; ADR-0036, ADR-0092; ADR-0229), en ajout
 * seul : ce dépôt n'écrit que des insertions, et la base refuse toute modification ou suppression hors de la
 * destruction de fin de contrat.
 */
@Repository
public class DepotCalendrierDeConservationJpa implements DepotCalendrierDeConservation {

    private final ReglesDeConservationRepository regles;

    public DepotCalendrierDeConservationJpa(ReglesDeConservationRepository regles) {
        this.regles = regles;
    }

    /**
     * Une version déjà consignée est reconnue par lecture avant d'écrire; deux consignations simultanées de la même
     * version heurtent l'unicité, et la seconde devient le même refus métier : relire le calendrier.
     */
    @Override
    @Transactional
    public void ajouter(RegleDeConservation regle) {
        if (regles.existsByEtablissementAndCategorieValeurIdAndVersion(regle.consignation().etablissement().code(),
                regle.categorie().valeur(), regle.version())) {
            throw versionConcurrente();
        }
        try {
            regles.saveAndFlush(RegleDeConservationJpa.de(regle));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw versionConcurrente();
        }
    }

    private static RegleMetierViolee versionConcurrente() {
        return new RegleMetierViolee("refus.infrastructure.conservation.autre-version-regle-vient-etre-consignee-relisez",
                "Une autre version de cette règle vient d'être consignée : relisez le calendrier avant de recommencer.");
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegleDeConservation> de(IdentifiantEtablissement etablissement) {
        return regles.findByEtablissementOrderByCategorieValeurIdAscVersionAsc(etablissement.code()).stream()
                .map(RegleDeConservationJpa::versDomaine).toList();
    }
}
