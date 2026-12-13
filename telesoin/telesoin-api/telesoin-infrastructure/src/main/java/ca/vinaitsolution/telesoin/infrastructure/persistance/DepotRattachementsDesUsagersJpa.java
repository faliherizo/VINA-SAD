package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des rattachements des usagers (critères 1.3 et 5.10; ADR-0229). Les décomptes par territoire et par
 * programme se font en base, par les index de la migration 071 : la charge des territoires se lit sur des milliers
 * d'usagers sans en charger un seul.
 */
@Repository
public class DepotRattachementsDesUsagersJpa implements DepotRattachementsDesUsagers {

    private final RattachementsDesUsagersRepository rattachements;
    private final ProgrammesDesUsagersRepository programmes;

    public DepotRattachementsDesUsagersJpa(RattachementsDesUsagersRepository rattachements,
                                           ProgrammesDesUsagersRepository programmes) {
        this.rattachements = rattachements;
        this.programmes = programmes;
    }

    @Override
    @Transactional
    public void enregistrer(RattachementDeLUsager rattachement) {
        UUID usager = rattachement.usager().valeur();
        String etablissement = rattachement.etablissement().code();
        String territoire = rattachement.territoire().orElse(null);
        rattachements.findByUsagerIdAndEtablissement(usager, etablissement).ifPresentOrElse(
                connu -> connu.rattacherA(territoire),
                () -> rattachements.save(new RattachementDeLUsagerJpa(usager, etablissement, territoire)));
        remplacerLesProgrammes(usager, etablissement, rattachement.programmes());
    }

    /** Seuls les programmes retirés s'effacent et seuls les nouveaux s'insèrent : ceux qui restent ne bougent pas. */
    private void remplacerLesProgrammes(UUID usager, String etablissement, Set<IdentifiantValeur> voulus) {
        Set<UUID> restants = new HashSet<>();
        voulus.forEach(programme -> restants.add(programme.valeur()));
        List<ProgrammeDeLUsagerJpa> actuels = programmes.findByEtablissementAndUsagerIdIn(etablissement,
                List.of(usager));
        programmes.deleteAll(actuels.stream().filter(actuel -> !restants.contains(actuel.programme())).toList());
        actuels.forEach(actuel -> restants.remove(actuel.programme()));
        programmes.saveAll(restants.stream()
                .map(programme -> new ProgrammeDeLUsagerJpa(usager, etablissement, programme)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RattachementDeLUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        String etablissement = contexte.etablissement().code();
        List<UUID> vises = usagers.stream().map(IdentifiantUsager::valeur).toList();
        Map<UUID, Set<IdentifiantValeur>> parUsager = new HashMap<>();
        programmes.findByEtablissementAndUsagerIdIn(etablissement, vises).forEach(ligne -> parUsager
                .computeIfAbsent(ligne.usagerId(), cle -> new HashSet<>()).add(new IdentifiantValeur(ligne.programme())));
        return rattachements.findByEtablissementAndUsagerIdIn(etablissement, vises).stream()
                .map(ligne -> new RattachementDeLUsager(new IdentifiantUsager(ligne.usagerId()),
                        contexte.etablissement(), Optional.ofNullable(ligne.territoire()),
                        parUsager.getOrDefault(ligne.usagerId(), Set.of()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> usagersParTerritoire(ContexteAutorisation contexte) {
        Map<String, Long> parTerritoire = new TreeMap<>();
        rattachements.parTerritoire(contexte.etablissement().code())
                .forEach(compte -> parTerritoire.put(compte.territoire(), compte.usagers()));
        return parTerritoire;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Map<IdentifiantValeur, Long>> usagersParTerritoireEtProgramme(ContexteAutorisation contexte) {
        Map<String, Map<IdentifiantValeur, Long>> repartition = new TreeMap<>();
        rattachements.parTerritoireEtProgramme(contexte.etablissement().code())
                .forEach(compte -> repartition.computeIfAbsent(compte.territoire(), cle -> new HashMap<>())
                        .put(new IdentifiantValeur(compte.programme()), compte.usagers()));
        return repartition;
    }
}
