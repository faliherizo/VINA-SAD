package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DepotTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tableaux de bord (critère 11.3, ADR-0139; Liquibase 188; ADR-0229). Les tuiles sont rangées en JSON : elles n'ont
 * pas d'histoire propre, seul le tableau en a une; relues, elles repassent par les constructeurs du domaine, qui en
 * vérifient la forme.
 */
@Repository
public class DepotTableauxDeBordJpa implements DepotTableauxDeBord {

    private static final TypeReference<List<TuileEnregistree>> TUILES = new TypeReference<>() {
    };

    private final TableauxDeBordRepository tableaux;
    private final ObjectMapper json = JsonMapper.builderWithJackson2Defaults().build();

    public DepotTableauxDeBordJpa(TableauxDeBordRepository tableaux) {
        this.tableaux = tableaux;
    }

    /** Un filtre tel qu'il est rangé. */
    record FiltreEnregistre(String colonne, String operateur, String valeur) {
    }

    /** Une tuile telle qu'elle est rangée; le regroupement est absent pour un indicateur. */
    record TuileEnregistree(String titre, String vue, String type, String agregat, String colonneMesuree,
                            String colonneRegroupee, String granularite, List<FiltreEnregistre> filtres) {

        static TuileEnregistree de(TuileDeTableau tuile) {
            DefinitionDeGraphique graphique = tuile.graphique();
            Optional<RegroupementDeGraphique> regroupement = graphique.regroupementChoisi();
            return new TuileEnregistree(tuile.titre(), graphique.vue(), graphique.type().name(),
                    graphique.mesure().agregat().name(), graphique.mesure().colonne(),
                    regroupement.map(RegroupementDeGraphique::colonne).orElse(null),
                    regroupement.map(choisi -> choisi.granularite().name()).orElse(null),
                    graphique.filtres().stream().map(filtre -> new FiltreEnregistre(filtre.colonne(),
                            filtre.operateur().name(), filtre.valeur())).toList());
        }

        TuileDeTableau versLeDomaine() {
            RegroupementDeGraphique regroupement = colonneRegroupee == null ? null
                    : new RegroupementDeGraphique(colonneRegroupee, GranulariteDeRegroupement.valueOf(granularite));
            List<DefinitionDeRapport.Filtre> lus = filtres == null ? List.of() : filtres.stream()
                    .map(filtre -> new DefinitionDeRapport.Filtre(filtre.colonne(),
                            OperateurDeFiltre.valueOf(filtre.operateur()), filtre.valeur())).toList();
            return new TuileDeTableau(titre, new DefinitionDeGraphique(vue, TypeDeGraphique.valueOf(type),
                    new MesureDeGraphique(AgregatDeMesure.valueOf(agregat), colonneMesuree), regroupement, lus));
        }
    }

    @Override
    @Transactional
    public void enregistrer(TableauDeBord tableau) {
        String etablissement = tableau.etablissement().code();
        TableauDeBordJpa.Contenu contenu = new TableauDeBordJpa.Contenu(tableau.nom(), json.valueToTree(
                tableau.tuiles().stream().map(TuileEnregistree::de).toList()).toString(), tableau.partage().name(),
                tableau.modifieA());
        tableaux.findByIdentifiantAndEtablissement(tableau.identifiant(), etablissement).ifPresentOrElse(
                connu -> connu.reecrire(contenu), () -> tableaux.save(TableauDeBordJpa.nouveau(tableau.identifiant(),
                        etablissement, tableau.proprietaire(), tableau.creeA(), contenu)));
        tableaux.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TableauDeBord> tableau(IdentifiantEtablissement etablissement, UUID identifiant) {
        return tableaux.findByIdentifiantAndEtablissement(identifiant, etablissement.code()).map(this::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TableauDeBord> visibles(IdentifiantEtablissement etablissement, String utilisateur) {
        return tableaux.visibles(etablissement.code(), utilisateur).stream().map(this::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
        return tableaux.existsByEtablissementAndProprietaireAndNomAndIdentifiantNot(etablissement.code(), proprietaire,
                nom, sauf == null ? ClauseInJamaisVide.AUCUN : sauf);
    }

    @Override
    @Transactional
    public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
        tableaux.deleteDeLEtablissement(etablissement.code(), identifiant);
    }

    private TableauDeBord versDomaine(TableauDeBordJpa ligne) {
        TableauDeBordJpa.Contenu contenu = ligne.contenu();
        return new TableauDeBord(ligne.getId(), new IdentifiantEtablissement(ligne.etablissement()), ligne.proprietaire(),
                contenu.nom(), lire(contenu.tuiles()).stream().map(TuileEnregistree::versLeDomaine).toList(),
                PorteeDuPartage.valueOf(contenu.partage()), ligne.creeA(), contenu.modifieA());
    }

    private List<TuileEnregistree> lire(String texte) {
        try {
            return json.readValue(texte, TUILES);
        } catch (JacksonException illisible) {
            throw new IllegalStateException("Tuiles de tableau de bord illisibles en base.", illisible);
        }
    }
}
