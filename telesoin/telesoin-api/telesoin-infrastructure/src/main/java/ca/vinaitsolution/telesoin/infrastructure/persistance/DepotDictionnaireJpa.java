package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.DepotDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dictionnaire des interventions et des services (critère 11.4 du Devis, Liquibase 081; ADR-0229).
 *
 * <p>Une fiche se réécrit; une correspondance s'insère une fois, puis seules sa fin de validité et son retrait
 * changent. Le reste de la ligne n'est jamais réécrit : ce qui a été transmis sous un code doit pouvoir se relire.
 */
@Repository
public class DepotDictionnaireJpa implements DepotDictionnaire {

    private final EntreesDuDictionnaireRepository entrees;
    private final CorrespondancesDuDictionnaireRepository correspondances;

    public DepotDictionnaireJpa(EntreesDuDictionnaireRepository entrees,
                                CorrespondancesDuDictionnaireRepository correspondances) {
        this.entrees = entrees;
        this.correspondances = correspondances;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntreeDuDictionnaire> entrees(IdentifiantEtablissement etablissement) {
        Map<UUID, List<Correspondance>> parEntree = correspondances.deLEtablissement(etablissement.code()).stream()
                .collect(Collectors.groupingBy(CorrespondanceDuDictionnaireJpa::entree,
                        Collectors.mapping(CorrespondanceDuDictionnaireJpa::versDomaine, Collectors.toList())));
        return entrees.deLEtablissement(etablissement.code()).stream()
                .map(ligne -> ligne.versDomaine(parEntree.getOrDefault(ligne.getId(), List.of()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EntreeDuDictionnaire> entree(IdentifiantEtablissement etablissement, IdentifiantValeur valeur) {
        return entrees.findByEtablissementAndValeurId(etablissement.code(), valeur.valeur())
                .map(ligne -> ligne.versDomaine(correspondances.deLEntree(etablissement.code(), ligne.getId())
                        .stream().map(CorrespondanceDuDictionnaireJpa::versDomaine).toList()));
    }

    @Override
    @Transactional
    public void enregistrer(EntreeDuDictionnaire entree) {
        String etablissement = entree.etablissement().code();
        entrees.findByIdentifiantAndEtablissement(entree.identifiant(), etablissement).ifPresentOrElse(
                connue -> connue.definir(entree), () -> entrees.save(EntreeDuDictionnaireJpa.de(entree)));
        for (Correspondance correspondance : entree.correspondances()) {
            correspondances.findByIdentifiantAndEtablissement(correspondance.identifiant(), etablissement)
                    .ifPresentOrElse(connue -> connue.cloturer(correspondance), () -> correspondances.save(
                            CorrespondanceDuDictionnaireJpa.de(entree.identifiant(), entree.etablissement(),
                                    correspondance)));
        }
        entrees.flush();
    }
}
