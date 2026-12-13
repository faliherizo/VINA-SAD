package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.DepotVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.VueEnregistree;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vues de rapport enregistrées (critère 11.2 du Devis, Liquibase 081; ADR-0229). Les filtres d'une vue sont réécrits
 * à chaque enregistrement : ils n'ont pas d'histoire propre, seule la vue en a une.
 */
@Repository
public class DepotVuesEnregistreesJpa implements DepotVuesEnregistrees {

    private final VuesDeRapportRepository vues;
    private final FiltresDeVuesDeRapportRepository filtres;

    public DepotVuesEnregistreesJpa(VuesDeRapportRepository vues, FiltresDeVuesDeRapportRepository filtres) {
        this.vues = vues;
        this.filtres = filtres;
    }

    /** La vue d'abord, puis ses filtres retirés et réécrits dans leur ordre : le retrait part avant les insertions. */
    @Override
    @Transactional
    public void enregistrer(VueEnregistree vue) {
        vues.findByIdentifiantAndEtablissement(vue.identifiant(), vue.etablissement().code())
                .ifPresentOrElse(connue -> connue.reecrire(vue), () -> vues.save(VueDeRapportJpa.de(vue)));
        filtres.deleteDeLaVue(vue.identifiant());
        List<FiltreDeColonne> saisis = vue.parametres().affichage().filtres();
        filtres.saveAllAndFlush(IntStream.range(0, saisis.size()).mapToObj(rang ->
                FiltreDeVueDeRapportJpa.de(vue.identifiant(), rang, vue.etablissement(), saisis.get(rang))).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VueEnregistree> vue(IdentifiantEtablissement etablissement, UUID identifiant) {
        return vues.findByIdentifiantAndEtablissement(identifiant, etablissement.code()).map(this::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VueEnregistree> visibles(IdentifiantEtablissement etablissement, String utilisateur,
                                         Set<IdentifiantEquipe> equipes) {
        return vues.visibles(etablissement.code(), utilisateur, ClauseInJamaisVide.ouAucune(equipes.stream()
                .map(IdentifiantEquipe::valeur).toList())).stream().map(this::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
        return vues.existsByEtablissementAndProprietaireAndNomAndIdentifiantNot(etablissement.code(), proprietaire, nom,
                sauf == null ? ClauseInJamaisVide.AUCUN : sauf);
    }

    @Override
    @Transactional
    public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
        filtres.deleteDeLaVueDeLEtablissement(etablissement.code(), identifiant);
        vues.deleteDeLEtablissement(etablissement.code(), identifiant);
    }

    private VueEnregistree versDomaine(VueDeRapportJpa ligne) {
        return ligne.versDomaine(filtres.findByVueOrderByRangAsc(ligne.getId()).stream()
                .map(FiltreDeVueDeRapportJpa::versDomaine).toList());
    }
}
