package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.VersionDeLaFiche;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA de l'historique de la fiche usager (critère 3.4, Liquibase 073; ADR-0229). On n'y fait qu'ajouter :
 * la base refuse toute réécriture (déclencheurs en ajout seul). Le numéro suivant se lit dans la même transaction, et
 * l'unicité (usager, numéro) refuse deux modifications concurrentes qui prétendraient au même numéro.
 */
@Repository
public class DepotHistoriqueDeLaFicheJpa implements DepotHistoriqueDeLaFiche {

    private static final List<String> ORDRE_DES_CHAMPS = List.copyOf(ChangementDeChamp.LIBELLES.keySet());

    private final VersionsDesFichesRepository versions;
    private final ChangementsDesFichesRepository changements;

    public DepotHistoriqueDeLaFicheJpa(VersionsDesFichesRepository versions,
                                       ChangementsDesFichesRepository changements) {
        this.versions = versions;
        this.changements = changements;
    }

    @Override
    @Transactional
    public void ajouter(ModificationDeLaFiche modification) {
        UUID version = UUID.randomUUID();
        int numero = versions.dernierNumero(modification.usager().valeur()) + 1;
        versions.saveAndFlush(VersionDeLaFicheJpa.de(version, numero, modification));
        changements.saveAllAndFlush(modification.changements().stream()
                .map(changement -> ChangementDeLaFicheJpa.de(version, modification, changement)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDeLaFiche> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        String etablissement = contexte.etablissement().code();
        Map<UUID, List<ChangementDeChamp>> parVersion = changements
                .findByUsagerIdAndEtablissement(usager.valeur(), etablissement).stream()
                .collect(Collectors.groupingBy(ChangementDeLaFicheJpa::version,
                        Collectors.mapping(ChangementDeLaFicheJpa::versDomaine, Collectors.toList())));
        return versions.findByUsagerIdAndEtablissementOrderByNumeroDesc(usager.valeur(), etablissement).stream()
                .map(version -> new VersionDeLaFiche(version.numero(), new ModificationDeLaFiche(usager,
                        contexte.etablissement(), version.auteur(), version.survenueA(),
                        ordonnes(parVersion.getOrDefault(version.getId(), List.of())))))
                .toList();
    }

    /* Dans l'ordre où la fiche présente ses champs, non dans celui de la base. */
    private static List<ChangementDeChamp> ordonnes(List<ChangementDeChamp> changements) {
        return changements.stream()
                .sorted(Comparator.comparingInt(changement -> ORDRE_DES_CHAMPS.indexOf(changement.champ()))).toList();
    }
}
