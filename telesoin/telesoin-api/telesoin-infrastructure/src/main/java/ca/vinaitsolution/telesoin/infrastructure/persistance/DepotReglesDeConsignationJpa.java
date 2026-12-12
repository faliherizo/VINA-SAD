package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des règles de consignation (critères 4.1 et 4.7, Liquibase 085; ADR-0229), en ajout seul — la base
 * le garantit par déclencheur. Définir une règle ajoute une définition; la plus récente de chaque type d'information
 * fait foi.
 */
@Repository
public class DepotReglesDeConsignationJpa implements DepotReglesDeConsignation {

    private final ReglesDeConsignationRepository regles;
    private final ChampsDesReglesDeConsignationRepository champs;

    public DepotReglesDeConsignationJpa(ReglesDeConsignationRepository regles,
                                        ChampsDesReglesDeConsignationRepository champs) {
        this.regles = regles;
        this.champs = champs;
    }

    @Override
    @Transactional
    public void definir(RegleDeConsignation regle) {
        UUID identifiant = UUID.randomUUID();
        // Seule une règle définie par l'établissement s'enregistre : la règle par défaut n'a pas de signature.
        SignatureDeVersion signature = regle.definition().orElseThrow();
        regles.save(RegleDeConsignationJpa.de(identifiant, regle, signature));
        regle.champsAutorises().forEach(champ -> champs.save(
                new ChampDeRegleDeConsignationJpa(identifiant, regle.etablissement().code(), champ)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement, NatureDeConsignation nature,
                                                   String reference) {
        return regles.enVigueur(etablissement.code(), nature, reference).map(List::of).map(this::enDomaine)
                .map(List::getFirst);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement) {
        return enDomaine(regles.enVigueur(etablissement.code()));
    }

    private List<RegleDeConsignation> enDomaine(List<RegleDeConsignationJpa> lignes) {
        Map<UUID, Set<IdentifiantValeur>> parRegle = champs.findByRegleIdIn(ClauseInJamaisVide.ouAucune(
                lignes.stream().map(RegleDeConsignationJpa::getId).toList())).stream()
                .collect(Collectors.groupingBy(ChampDeRegleDeConsignationJpa::regleId,
                        Collectors.mapping(ChampDeRegleDeConsignationJpa::champ, Collectors.toSet())));
        return lignes.stream().map(ligne -> ligne.versDomaine(parRegle.getOrDefault(ligne.getId(), Set.of())))
                .toList();
    }
}
