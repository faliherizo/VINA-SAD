package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Pause;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des versions d'horaire type (critère 5.1, Liquibase 080; ADR-0229). Une version s'écrit d'un bloc —
 * elle, ses quarts, leurs pauses, ses secteurs — et ne se réécrit jamais. Une lecture charge chaque niveau en une
 * requête, filtrée sur l'établissement du contexte et les intervenants visés.
 */
@Repository
public class DepotHorairesTypesJpa implements DepotHorairesTypes {

    private final HorairesTypesRepository versions;
    private final QuartsDesHorairesTypesRepository quarts;
    private final PausesDesHorairesTypesRepository pauses;
    private final SecteursDesHorairesTypesRepository secteurs;

    public DepotHorairesTypesJpa(HorairesTypesRepository versions, QuartsDesHorairesTypesRepository quarts,
                                 PausesDesHorairesTypesRepository pauses, SecteursDesHorairesTypesRepository secteurs) {
        this.versions = versions;
        this.quarts = quarts;
        this.pauses = pauses;
        this.secteurs = secteurs;
    }

    @Override
    @Transactional
    public void ajouter(HoraireType version) {
        String etablissement = version.etablissement().code();
        versions.save(HoraireTypeJpa.de(version));
        for (int rang = 1; rang <= version.quarts().size(); rang++) {
            QuartDHoraireTypeJpa quart = quarts.save(QuartDHoraireTypeJpa.de(version, rang));
            List<Pause> sesPauses = version.quarts().get(rang - 1).plage().pauses();
            pauses.saveAll(IntStream.rangeClosed(1, sesPauses.size()).mapToObj(rangDePause -> PauseDHoraireTypeJpa
                    .de(quart, etablissement, rangDePause, sesPauses.get(rangDePause - 1))).toList());
        }
        secteurs.saveAll(version.secteurs().stream().map(secteur -> SecteurDHoraireTypeJpa.de(version, secteur))
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<HoraireType> versionsDe(ContexteAutorisation contexte, String intervenant) {
        return versionsDe(contexte, List.of(intervenant)).getOrDefault(intervenant, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<HoraireType>> versionsDe(ContexteAutorisation contexte, Collection<String> intervenants) {
        if (intervenants.isEmpty()) {
            return Map.of();
        }
        String etablissement = contexte.etablissement().code();
        Map<UUID, List<String>> secteursParVersion = new HashMap<>();
        secteurs.desIntervenants(etablissement, intervenants).forEach(secteur -> secteursParVersion
                .computeIfAbsent(secteur.horaire(), cle -> new ArrayList<>()).add(secteur.territoire()));
        Map<UUID, List<Pause>> pausesParQuart = new HashMap<>();
        pauses.desIntervenants(etablissement, intervenants).forEach(pause -> pausesParQuart
                .computeIfAbsent(pause.quart(), cle -> new ArrayList<>()).add(pause.versDomaine()));
        Map<UUID, List<Quart>> quartsParVersion = new HashMap<>();
        quarts.desIntervenants(etablissement, intervenants).forEach(quart -> quartsParVersion
                .computeIfAbsent(quart.horaire(), cle -> new ArrayList<>())
                .add(quart.versDomaine(pausesParQuart.getOrDefault(quart.identifiant(), List.of()))));
        Map<String, List<HoraireType>> parIntervenant = new LinkedHashMap<>();
        versions.findByEtablissementAndIntervenantInOrderByIntervenantAscVersionAsc(etablissement, intervenants)
                .forEach(ligne -> {
                    HoraireType version = ligne.versDomaine(quartsParVersion.getOrDefault(ligne.identifiant(),
                            List.of()), secteursParVersion.getOrDefault(ligne.identifiant(), List.of()));
                    parIntervenant.computeIfAbsent(version.intervenant(), cle -> new ArrayList<>()).add(version);
                });
        return parIntervenant;
    }
}
