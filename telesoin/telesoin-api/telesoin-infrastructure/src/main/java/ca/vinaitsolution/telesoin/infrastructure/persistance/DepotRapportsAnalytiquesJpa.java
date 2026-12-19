package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DepotRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.RapportAnalytique;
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
 * Rapports composés dans le constructeur (critère 11.3, ADR-0098; Liquibase 139; ADR-0229). Colonnes et filtres sont
 * rangés en JSON : ils n'ont pas d'histoire propre, seul le rapport en a une.
 */
@Repository
public class DepotRapportsAnalytiquesJpa implements DepotRapportsAnalytiques {

    private static final TypeReference<List<String>> NOMS = new TypeReference<>() {
    };
    private static final TypeReference<List<FiltreEnregistre>> FILTRES = new TypeReference<>() {
    };

    private final RapportsAnalytiquesRepository rapports;
    private final ObjectMapper json = JsonMapper.builderWithJackson2Defaults().build();

    public DepotRapportsAnalytiquesJpa(RapportsAnalytiquesRepository rapports) {
        this.rapports = rapports;
    }

    /** Un filtre tel qu'il est rangé. */
    record FiltreEnregistre(String colonne, String operateur, String valeur) {
    }

    @Override
    @Transactional
    public void enregistrer(RapportAnalytique rapport) {
        DefinitionDeRapport definition = rapport.definition();
        String etablissement = rapport.etablissement().code();
        RapportAnalytiqueJpa.Contenu contenu = new RapportAnalytiqueJpa.Contenu(rapport.nom(), definition.vue(),
                ecrire(definition.colonnes()), ecrire(definition.filtres().stream().map(filtre -> new FiltreEnregistre(
                        filtre.colonne(), filtre.operateur().name(), filtre.valeur())).toList()), definition.compter(),
                rapport.partage().name(), rapport.modifieA());
        rapports.findByIdentifiantAndEtablissement(rapport.identifiant(), etablissement).ifPresentOrElse(
                connu -> connu.reecrire(contenu), () -> rapports.save(RapportAnalytiqueJpa.nouveau(
                        rapport.identifiant(), etablissement, rapport.proprietaire(), rapport.creeA(), contenu)));
        rapports.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RapportAnalytique> rapport(IdentifiantEtablissement etablissement, UUID identifiant) {
        return rapports.findByIdentifiantAndEtablissement(identifiant, etablissement.code()).map(this::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RapportAnalytique> visibles(IdentifiantEtablissement etablissement, String utilisateur) {
        return rapports.visibles(etablissement.code(), utilisateur).stream().map(this::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
        return rapports.existsByEtablissementAndProprietaireAndNomAndIdentifiantNot(etablissement.code(), proprietaire,
                nom, sauf == null ? ClauseInJamaisVide.AUCUN : sauf);
    }

    @Override
    @Transactional
    public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
        rapports.deleteDeLEtablissement(etablissement.code(), identifiant);
    }

    private RapportAnalytique versDomaine(RapportAnalytiqueJpa ligne) {
        RapportAnalytiqueJpa.Contenu contenu = ligne.contenu();
        List<DefinitionDeRapport.Filtre> filtres = lire(contenu.filtres(), FILTRES).stream()
                .map(filtre -> new DefinitionDeRapport.Filtre(filtre.colonne(),
                        OperateurDeFiltre.valueOf(filtre.operateur()), filtre.valeur())).toList();
        return new RapportAnalytique(ligne.getId(), new IdentifiantEtablissement(ligne.etablissement()),
                ligne.proprietaire(), contenu.nom(), new DefinitionDeRapport(contenu.vue(),
                lire(contenu.colonnes(), NOMS), filtres, contenu.compter()), PorteeDuPartage.valueOf(contenu.partage()),
                ligne.creeA(), contenu.modifieA());
    }

    private String ecrire(Object valeur) {
        return json.valueToTree(valeur).toString();
    }

    private <T> T lire(String texte, TypeReference<T> type) {
        try {
            return json.readValue(texte, type);
        } catch (JacksonException illisible) {
            throw new IllegalStateException("Définition de rapport illisible en base.", illisible);
        }
    }
}
