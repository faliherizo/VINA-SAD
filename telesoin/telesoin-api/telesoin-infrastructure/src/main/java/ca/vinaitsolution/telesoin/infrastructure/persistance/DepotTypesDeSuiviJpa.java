package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturationusagers.DeclarationDuTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotTypesDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des déclarations du type de suivi (US-630), en ajout seul. */
@Repository
public class DepotTypesDeSuiviJpa implements DepotTypesDeSuivi {

    /* Une liste vide dans « in () » n'est pas du SQL : au-delà, la base découpe d'elle-même. */
    private static final int LOT = 1000;

    private final FacturationDesUsagersRepositories.TypesDeSuiviRepository lignes;

    public DepotTypesDeSuiviJpa(FacturationDesUsagersRepositories.TypesDeSuiviRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional
    public void ajouter(DeclarationDuTypeDeSuivi declaration) {
        TypeDeSuiviDEpisodeJpa ligne = new TypeDeSuiviDEpisodeJpa();
        ligne.setIdentifiant(UUID.randomUUID());
        ligne.setEtablissement(declaration.etablissement().code());
        ligne.setEpisodeId(declaration.episode());
        ligne.setType(declaration.type().name());
        ligne.setFinPrevue(declaration.finPrevue());
        ligne.setMotif(declaration.motif());
        ligne.setAuteur(declaration.auteur());
        ligne.setDecideeLe(declaration.decideeLe());
        lignes.save(ligne);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeclarationDuTypeDeSuivi> historique(IdentifiantEtablissement etablissement, UUID episode) {
        return lignes.findByEtablissementAndEpisodeIdOrderByDecideeLeAscIdentifiantAsc(etablissement.code(), episode)
                .stream().map(DepotTypesDeSuiviJpa::declaration).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, TypeDeSuivi> enVigueur(IdentifiantEtablissement etablissement, Collection<UUID> episodes) {
        Map<UUID, TypeDeSuivi> types = new HashMap<>();
        List<UUID> tous = List.copyOf(episodes);
        for (int debut = 0; debut < tous.size(); debut += LOT) {
            lignes.findByEtablissementAndEpisodeIdInOrderByDecideeLeAscIdentifiantAsc(etablissement.code(),
                            tous.subList(debut, Math.min(debut + LOT, tous.size())))
                    .forEach(ligne -> types.put(ligne.getEpisodeId(), TypeDeSuivi.valueOf(ligne.getType())));
        }
        return types;
    }

    private static DeclarationDuTypeDeSuivi declaration(TypeDeSuiviDEpisodeJpa ligne) {
        return new DeclarationDuTypeDeSuivi(ligne.getEpisodeId(), new IdentifiantEtablissement(ligne.getEtablissement()),
                TypeDeSuivi.valueOf(ligne.getType()), ligne.getFinPrevue(), ligne.getMotif(), ligne.getAuteur(),
                ligne.getDecideeLe());
    }
}
