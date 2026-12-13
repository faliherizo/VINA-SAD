package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des champs d'exercice (critère 4.1, Liquibase 085; ADR-0229), en ajout seul. Le rang ordonne les mouvements
 * d'un compte : deux mouvements inscrits dans la même milliseconde se rejouent dans l'ordre où ils ont été inscrits, et
 * la contrainte d'unicité refuse un rang disputé, à l'écriture même ({@code saveAndFlush}).
 */
@Repository
public class DepotChampsDExerciceJpa implements DepotChampsDExercice {

    private final MouvementsDeChampsDExerciceRepository mouvements;
    private final Supplier<UUID> identifiants;

    @Autowired
    public DepotChampsDExerciceJpa(MouvementsDeChampsDExerciceRepository mouvements) {
        this(mouvements, UUID::randomUUID);
    }

    DepotChampsDExerciceJpa(MouvementsDeChampsDExerciceRepository mouvements, Supplier<UUID> identifiants) {
        this.mouvements = mouvements;
        this.identifiants = identifiants;
    }

    @Override
    @Transactional
    public void inscrire(MouvementDExercice mouvement) {
        long rang = mouvements.dernierRang(mouvement.etablissement().code(), mouvement.compte()) + 1;
        mouvements.saveAndFlush(MouvementDeChampDExerciceJpa.de(identifiants.get(), mouvement, rang));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MouvementDExercice> mouvements(IdentifiantEtablissement etablissement, String compte) {
        return mouvements.findByEtablissementAndCompteOrderByRangAsc(etablissement.code(), compte).stream()
                .map(MouvementDeChampDExerciceJpa::versDomaine).toList();
    }
}
