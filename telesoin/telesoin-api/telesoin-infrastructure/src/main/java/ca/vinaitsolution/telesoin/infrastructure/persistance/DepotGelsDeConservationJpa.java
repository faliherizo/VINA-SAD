package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gels de conservation et leurs levées (Liquibase 082; ADR-0036; ADR-0229), en ajout seul : la levée est une ligne de
 * plus, une seule par gel (clé primaire), jamais une modification du gel.
 */
@Repository
public class DepotGelsDeConservationJpa implements DepotGelsDeConservation {

    private final GelsDeConservationRepository gels;
    private final LeveesDeGelRepository levees;

    public DepotGelsDeConservationJpa(GelsDeConservationRepository gels, LeveesDeGelRepository levees) {
        this.gels = gels;
        this.levees = levees;
    }

    @Override
    @Transactional
    public void poser(GelDeConservation gel) {
        gels.saveAndFlush(GelDeConservationJpa.de(gel));
    }

    /**
     * Un gel déjà levé est reconnu par lecture avant d'écrire; deux levées simultanées heurtent la clé, et la seconde
     * devient le même refus métier.
     */
    @Override
    @Transactional
    public void lever(GelDeConservation leve) {
        ActeDeGel levee = leve.levee().orElseThrow(() -> new RegleMetierViolee(
                "refus.infrastructure.conservation.gel-leve", "Ce gel n'est pas levé."));
        if (levees.existsById(leve.identifiant())) {
            throw leveeConcurrente();
        }
        try {
            levees.saveAndFlush(LeveeDeGelJpa.de(leve, levee));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw leveeConcurrente();
        }
    }

    private static RegleMetierViolee leveeConcurrente() {
        return new RegleMetierViolee("refus.infrastructure.conservation.gel-vient-etre-leve-autre-personne",
                "Ce gel vient d'être levé par une autre personne.");
    }

    @Override
    @Transactional(readOnly = true)
    public List<GelDeConservation> de(IdentifiantEtablissement etablissement) {
        Map<UUID, ActeDeGel> leves = levees.findByEtablissement(etablissement.code()).stream()
                .collect(Collectors.toMap(LeveeDeGelJpa::getId, LeveeDeGelJpa::versDomaine));
        return gels.findByEtablissementOrderByPoseADescIdentifiantAsc(etablissement.code()).stream()
                .map(gel -> gel.versDomaine(Optional.ofNullable(leves.get(gel.getId())))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GelDeConservation> gel(IdentifiantEtablissement etablissement, UUID identifiant) {
        return gels.findByEtablissementAndIdentifiant(etablissement.code(), identifiant)
                .map(gel -> gel.versDomaine(levees.findByEtablissementAndGel(etablissement.code(), identifiant)
                        .map(LeveeDeGelJpa::versDomaine)));
    }
}
