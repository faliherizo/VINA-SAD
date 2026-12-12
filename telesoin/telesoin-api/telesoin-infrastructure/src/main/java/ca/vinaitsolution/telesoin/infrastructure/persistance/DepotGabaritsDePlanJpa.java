package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.ActivationDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des gabarits de plan et de leurs activations (critère 4.2, Liquibase 193; ADR-0142, ADR-0229). On
 * n'y fait qu'insérer : la base refuse toute réécriture. Deux imports concurrents d'une même version : le second est
 * refusé par l'unicité du numéro, et reçoit un refus métier.
 */
@Repository
public class DepotGabaritsDePlanJpa implements DepotGabaritsDePlan {

    private final GabaritsDePlanRepository gabarits;
    private final ActivationsDeGabaritsRepository activations;

    public DepotGabaritsDePlanJpa(GabaritsDePlanRepository gabarits, ActivationsDeGabaritsRepository activations) {
        this.gabarits = gabarits;
        this.activations = activations;
    }

    @Override
    @Transactional
    public void definir(GabaritDePlan gabarit) {
        try {
            gabarits.saveAndFlush(GabaritDePlanJpa.de(gabarit));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.infrastructure.persistance.gabarit-de-plan-importe-entre-temps",
                    "Une autre version de ce gabarit vient d'être importée : relisez les gabarits avant d'importer.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<GabaritDePlan> versions(IdentifiantEtablissement etablissement) {
        return gabarits.findByEtablissementOrderByCodeAscVersionAsc(etablissement.code()).stream()
                .map(GabaritDePlanJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDePlan> enVigueur(IdentifiantEtablissement etablissement, String code) {
        return gabarits.findFirstByEtablissementAndCodeOrderByVersionDesc(etablissement.code(), code)
                .map(GabaritDePlanJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDePlan> version(IdentifiantEtablissement etablissement, ReferenceDeGabarit reference) {
        return gabarits.findByEtablissementAndCodeAndVersion(etablissement.code(), reference.code(),
                reference.version()).map(GabaritDePlanJpa::versDomaine);
    }

    @Override
    @Transactional
    public void activer(ActivationDeGabarit activation) {
        activations.save(ActivationDeGabaritJpa.de(activation));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActivationDeGabarit> activations(IdentifiantEtablissement etablissement) {
        return activations.dernieres(etablissement.code()).stream().map(ActivationDeGabaritJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDePlan> applicable(IdentifiantEtablissement etablissement, IdentifiantValeur type) {
        return activations.derniere(etablissement.code(), type.valeur()).map(ActivationDeGabaritJpa::versDomaine)
                .flatMap(ActivationDeGabarit::gabarit).flatMap(reference -> version(etablissement, reference));
    }
}
