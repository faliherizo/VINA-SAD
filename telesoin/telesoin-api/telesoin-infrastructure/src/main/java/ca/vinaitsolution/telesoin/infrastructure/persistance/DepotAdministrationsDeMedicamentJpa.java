package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des administrations de médicaments consignées (addenda 1, Q40; Liquibase 218; ADR-0176, ADR-0229).
 * Une administration s'insère et ne se réécrit jamais; les index uniques de la base tranchent entre deux
 * consignations concurrentes d'une même prise ou d'une même correction, et le refus devient un refus métier.
 */
@Repository
public class DepotAdministrationsDeMedicamentJpa implements DepotAdministrationsDeMedicament {

    private final AdministrationsDeMedicamentRepository administrations;

    public DepotAdministrationsDeMedicamentJpa(AdministrationsDeMedicamentRepository administrations) {
        this.administrations = administrations;
    }

    @Override
    @Transactional
    public void consigner(AdministrationDeMedicament administration) {
        try {
            administrations.saveAndFlush(AdministrationDeMedicamentJpa.de(administration));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.domaine.sante.administration-deja-liee",
                    "Cette prise est déjà documentée, ou cette administration déjà corrigée : relisez le dossier.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdministrationDeMedicament> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return administrations.findByEtablissementAndUsagerIdOrderByConsigneeLeAscIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()).stream()
                .map(AdministrationDeMedicamentJpa::versDomaine).toList();
    }
}
