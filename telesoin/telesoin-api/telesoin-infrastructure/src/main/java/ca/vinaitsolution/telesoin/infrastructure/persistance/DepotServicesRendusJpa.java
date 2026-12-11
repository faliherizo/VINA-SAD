package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.DecisionSurCorrection;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des services rendus (critères 7.1 à 7.6, Liquibase 089 et 143; ADR-0229). Tout s'insère, rien ne se
 * met à jour : la base refuse de réécrire un en-tête, une version, une tâche, une preuve ou une décision. Une lecture
 * charge les en-têtes, puis leurs versions, tâches, preuves et décisions en une requête chacune.
 */
@Repository
public class DepotServicesRendusJpa implements DepotServicesRendus {

    private final ServicesRendusRepository entetes;
    private final VersionsDesServicesRendus versions;
    private final DecisionsSurCorrectionRepository decisions;

    public DepotServicesRendusJpa(ServicesRendusRepository entetes, VersionsDesServicesRendus versions,
                                  DecisionsSurCorrectionRepository decisions) {
        this.entetes = entetes;
        this.versions = versions;
        this.decisions = decisions;
    }

    @Override
    @Transactional
    public void confirmer(ServiceRendu service) {
        entetes.save(ServiceRenduJpa.de(service));
        service.versions().forEach(version -> versions.inserer(service, version));
    }

    @Override
    @Transactional
    public void ajouter(ServiceRendu service, VersionDuServiceRendu correction) {
        versions.inserer(service, correction);
    }

    @Override
    @Transactional
    public void ajouter(ServiceRendu service, DecisionSurCorrection decision) {
        decisions.save(DecisionSurCorrectionJpa.de(service, decision));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceRendu> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        String ici = contexte.etablissement().code();
        return reconstituer(ici, entetes.findByEtablissementAndIdentifiant(ici, identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceRendu> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
        return desOccurrences(contexte, List.of(occurrence)).values().stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, ServiceRendu> desOccurrences(ContexteAutorisation contexte, Collection<UUID> occurrences) {
        String ici = contexte.etablissement().code();
        return reconstituer(ici, entetes.findByEtablissementAndOccurrenceIdInOrderByIdentifiantAsc(ici,
                ClauseInJamaisVide.ouAucune(occurrences))).stream()
                .collect(Collectors.toMap(service -> service.entete().occurrence(), Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRendu> aCorrectionEnAttente(ContexteAutorisation contexte) {
        String ici = contexte.etablissement().code();
        return reconstituer(ici, entetes.aCorrectionEnAttente(ici));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRendu> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        String ici = contexte.etablissement().code();
        return reconstituer(ici, entetes.findByEtablissementAndUsagerIdOrderByIdentifiantAsc(ici, usager.valeur()));
    }

    private List<ServiceRendu> reconstituer(String ici, List<ServiceRenduJpa> lignes) {
        if (lignes.isEmpty()) {
            return List.of();
        }
        List<UUID> services = lignes.stream().map(ServiceRenduJpa::getId).toList();
        Map<UUID, List<VersionDuServiceRendu>> parService = versions.desServices(ici, services);
        Map<UUID, List<DecisionSurCorrection>> decisionsParService = decisionsDe(ici, parService);
        return lignes.stream().map(ligne -> ServiceRendu.reconstituer(ligne.entete(), parService.get(ligne.getId()),
                decisionsParService.getOrDefault(ligne.getId(), List.of()))).toList();
    }

    private Map<UUID, List<DecisionSurCorrection>> decisionsDe(String ici,
                                                              Map<UUID, List<VersionDuServiceRendu>> parService) {
        Map<UUID, UUID> serviceDeLaVersion = parService.entrySet().stream().flatMap(entree -> entree.getValue()
                .stream().map(version -> Map.entry(version.identifiant(), entree.getKey())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return decisions.findByEtablissementAndVersionIdIn(ici, ClauseInJamaisVide.ouAucune(serviceDeLaVersion.keySet()))
                .stream().collect(Collectors.groupingBy(decision -> serviceDeLaVersion.get(decision.versionId()),
                        Collectors.mapping(DecisionSurCorrectionJpa::versDomaine, Collectors.toList())));
    }
}
