package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Les versions des services rendus avec leurs tâches réalisées et leur preuve (critères 7.1 à 7.6, Liquibase 089 et
 * 143; ADR-0229), écrites et relues dans la transaction de {@link DepotServicesRendusJpa}. La lecture tient en trois
 * requêtes pour tous les services lus, jamais une par version.
 */
@Component
class VersionsDesServicesRendus {

    private final VersionsDesServicesRendusRepository versions;
    private final TachesDesServicesRendusRepository taches;
    private final PreuvesDeConfirmationRepository preuves;

    VersionsDesServicesRendus(VersionsDesServicesRendusRepository versions, TachesDesServicesRendusRepository taches,
                              PreuvesDeConfirmationRepository preuves) {
        this.versions = versions;
        this.taches = taches;
        this.preuves = preuves;
    }

    /** Écrit la version, sa preuve s'il y en a une, et ses tâches réalisées. */
    void inserer(ServiceRendu service, VersionDuServiceRendu version) {
        versions.save(VersionDuServiceRenduJpa.de(service, version));
        version.signature().preuve()
                .ifPresent(preuve -> preuves.save(PreuveDeConfirmationJpa.de(service, version.identifiant(), preuve)));
        for (IdentifiantValeur tache : version.constat().realisation().map(Realisation::taches).orElse(Set.of())) {
            taches.save(TacheDuServiceRenduJpa.de(service, UUID.randomUUID(), version.identifiant(), tache));
        }
    }

    /** Les versions de ces services, par service, dans l'ordre de leur numéro. */
    Map<UUID, List<VersionDuServiceRendu>> desServices(String etablissement, Collection<UUID> services) {
        List<VersionDuServiceRenduJpa> lignes = versions
                .findByEtablissementAndServiceRenduIdInOrderByServiceRenduIdAscNumeroAsc(etablissement, services);
        List<UUID> identifiants = ClauseInJamaisVide.ouAucune(lignes.stream().map(VersionDuServiceRenduJpa::getId)
                .toList());
        Map<UUID, Set<IdentifiantValeur>> realisees = taches.findByEtablissementAndVersionIdIn(etablissement,
                identifiants).stream().collect(Collectors.groupingBy(TacheDuServiceRenduJpa::versionId,
                Collectors.mapping(TacheDuServiceRenduJpa::tache, Collectors.toCollection(HashSet::new))));
        Map<UUID, PreuveDeConfirmation> prouvees = preuves.findByEtablissementAndVersionIdIn(etablissement,
                identifiants).stream().collect(Collectors.toMap(PreuveDeConfirmationJpa::versionId,
                PreuveDeConfirmationJpa::versDomaine));
        return lignes.stream().collect(Collectors.groupingBy(VersionDuServiceRenduJpa::serviceRenduId,
                Collectors.mapping(ligne -> ligne.versDomaine(realisees.getOrDefault(ligne.getId(), Set.of()),
                        Optional.ofNullable(prouvees.get(ligne.getId()))), Collectors.toList())));
    }
}
