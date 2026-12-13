package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Répertoire des usagers qu'un fichier du RSIPA désigne (addenda 1, Q13; ADR-0177; ADR-0229) : par le NAM du registre,
 * ou par l'identifiant source de la fiche dont le système (référentiel {@code systeme-source}) porte ce code ou ce code
 * externe — comme la transmission à I-CLSC retrouve le sien (ADR-0170). Aucune recherche par nom.
 */
@Repository
public class RepertoireRsipaDesUsagersJpa implements RepertoireRsipaDesUsagers {

    /** Les valeurs cherchées par paquets : un fichier en porte jusqu'à cinq mille. */
    private static final int PAQUET = 1_000;

    private final RepertoireRsipaRepository repertoire;

    public RepertoireRsipaDesUsagersJpa(RepertoireRsipaRepository repertoire) {
        this.repertoire = repertoire;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<NumeroAssuranceMaladie, UsagerApparie> parNams(ContexteAutorisation contexte,
                                                             Collection<NumeroAssuranceMaladie> nams) {
        Map<NumeroAssuranceMaladie, UsagerApparie> trouves = new HashMap<>();
        for (List<String> paquet : paquets(nams.stream().map(NumeroAssuranceMaladie::valeur).toList())) {
            repertoire.parNams(contexte.etablissement().code(), paquet).forEach(trouve ->
                    trouves.put(new NumeroAssuranceMaladie(trouve.valeur()), usager(trouve)));
        }
        return trouves;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<UsagerApparie>> parIdentifiantsSources(ContexteAutorisation contexte, String systemeSource,
                                                                  Collection<String> identifiants) {
        Map<String, List<UsagerApparie>> trouves = new HashMap<>();
        for (List<String> paquet : paquets(identifiants)) {
            repertoire.parIdentifiantsSources(contexte.etablissement().code(), systemeSource, paquet).forEach(trouve ->
                    trouves.computeIfAbsent(trouve.valeur(), valeur -> new ArrayList<>()).add(usager(trouve)));
        }
        return trouves;
    }

    private static List<List<String>> paquets(Collection<String> valeurs) {
        List<String> distinctes = new ArrayList<>(new HashSet<>(valeurs));
        List<List<String>> paquets = new ArrayList<>();
        for (int debut = 0; debut < distinctes.size(); debut += PAQUET) {
            paquets.add(distinctes.subList(debut, Math.min(debut + PAQUET, distinctes.size())));
        }
        return paquets;
    }

    private static UsagerApparie usager(RepertoireRsipaRepository.UsagerTrouve trouve) {
        return new UsagerApparie(new IdentifiantUsager(trouve.identifiant()), trouve.nom(), trouve.prenom(),
                trouve.naissance());
    }
}
