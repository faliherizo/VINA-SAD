package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRetraitsDeVersions;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des retraits de versions de formulaires (critère 4.10, Liquibase 079; ADR-0229), en ajout seul — la
 * base le garantit par déclencheur. Les codes de formulaire s'écrivent en capitales : le code cherché l'est aussi.
 */
@Repository
public class DepotRetraitsDeVersionsJpa implements DepotRetraitsDeVersions {

    private final RetraitsDeQuestionnairesRepository retraits;

    public DepotRetraitsDeVersionsJpa(RetraitsDeQuestionnairesRepository retraits) {
        this.retraits = retraits;
    }

    @Override
    @Transactional
    public void consigner(RetraitDeVersion retrait) {
        retraits.save(RetraitDeQuestionnaireJpa.de(UUID.randomUUID(), retrait));
    }

    /** Sans code, aucun retrait : la colonne n'est jamais vide. */
    @Override
    @Transactional(readOnly = true)
    public List<RetraitDeVersion> retraits(ContexteAutorisation contexte, String code) {
        if (code == null) {
            return List.of();
        }
        return retraits.findByEtablissementAndCodeOrderByVersionAsc(contexte.etablissement().code(),
                code.trim().toUpperCase(Locale.ROOT)).stream().map(RetraitDeQuestionnaireJpa::versDomaine).toList();
    }

    /** La version est-elle retirée, pour cet établissement, à cet instant ? Lue par le dépôt des formulaires. */
    @Transactional(readOnly = true)
    public boolean estRetiree(IdentifiantEtablissement etablissement, String code, int numero, Instant aLaDate) {
        return retraits.existsByEtablissementAndCodeAndVersionAndEffectifALessThanEqual(etablissement.code(), code,
                numero, aLaDate);
    }
}
