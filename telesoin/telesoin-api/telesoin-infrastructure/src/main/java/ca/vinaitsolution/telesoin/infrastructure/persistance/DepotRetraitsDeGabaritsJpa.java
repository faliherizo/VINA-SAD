package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des retraits de versions de gabarits de notes (critère 4.10, US-615, Liquibase 258; ADR-0219,
 * ADR-0229), en ajout seul — la base le garantit par déclencheur, et n'admet qu'un retrait par version.
 */
@Repository
public class DepotRetraitsDeGabaritsJpa implements DepotRetraitsDeGabarits {

    private final RetraitsDeGabaritsDeNotesRepository retraits;

    public DepotRetraitsDeGabaritsJpa(RetraitsDeGabaritsDeNotesRepository retraits) {
        this.retraits = retraits;
    }

    @Override
    @Transactional
    public void consigner(RetraitDeVersion retrait) {
        retraits.save(RetraitDeGabaritDeNoteJpa.de(UUID.randomUUID(), retrait));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement) {
        return retraits.findByEtablissementOrderByCodeAscVersionAsc(etablissement.code()).stream()
                .map(RetraitDeGabaritDeNoteJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement, String code) {
        return retraits.findByEtablissementAndCodeOrderByVersionAsc(etablissement.code(), code).stream()
                .map(RetraitDeGabaritDeNoteJpa::versDomaine).toList();
    }
}
