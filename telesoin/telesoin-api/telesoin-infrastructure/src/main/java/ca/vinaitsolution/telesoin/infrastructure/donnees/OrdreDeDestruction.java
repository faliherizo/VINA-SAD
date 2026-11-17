package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dans quel ordre effacer : une table passe avant celles qu'elle désigne (clé étrangère) et avant
 * celles que sa sélection lit — sinon la base refuserait la suppression du parent, ou la sélection de
 * l'enfant, privée de son parent, ne trouverait plus rien et laisserait ses lignes en place.
 *
 * <p>Des tables qui se désignent mutuellement (un paquet d'export et la demande qu'il remet) forment
 * un même lot : elles s'effacent dans une seule instruction, où les contrôles de clés étrangères ne
 * s'appliquent qu'à la fin, et où chaque sélection voit encore toutes les lignes.
 */
public final class OrdreDeDestruction {

    private OrdreDeDestruction() {
    }

    /** Les lots, dans l'ordre où les effacer; à égalité, par ordre alphabétique. */
    public static List<List<TableAEffacer>> lots(List<TableAEffacer> tables, List<Relation> relations) {
        Map<String, TableAEffacer> parNom = tables.stream()
                .collect(Collectors.toMap(TableAEffacer::nom, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Map<String, Set<String>> avant = precedences(parNom, relations);
        List<Set<String>> composantes = composantes(parNom.keySet(), avant);
        List<List<TableAEffacer>> ordonnes = new ArrayList<>();
        while (!composantes.isEmpty()) {
            Set<String> pret = composantes.stream()
                    .filter(lot -> composantes.stream().filter(autre -> autre != lot)
                            .noneMatch(autre -> autre.stream().anyMatch(table -> !Collections.disjoint(avant.get(table), lot))))
                    .min(Comparator.comparing(lot -> lot.iterator().next()))
                    .orElseThrow();
            composantes.remove(pret);
            ordonnes.add(pret.stream().map(parNom::get).toList());
        }
        return ordonnes;
    }

    /** {@code avant.get(a)} : les tables que {@code a} doit précéder. */
    private static Map<String, Set<String>> precedences(Map<String, TableAEffacer> parNom, List<Relation> relations) {
        Map<String, Set<String>> avant = new LinkedHashMap<>();
        parNom.forEach((nom, table) -> {
            Set<String> suivantes = new HashSet<>(table.tablesLues());
            suivantes.retainAll(parNom.keySet());
            avant.put(nom, suivantes);
        });
        List<Relation> toutes = new ArrayList<>(relations);
        toutes.addAll(PerimetreDeLaDestruction.RATTACHEMENTS_AUX_COMPTES);
        toutes.stream()
                .filter(relation -> parNom.containsKey(relation.table()) && parNom.containsKey(relation.tableParente()))
                .filter(relation -> !relation.table().equals(relation.tableParente()))
                .forEach(relation -> avant.get(relation.table()).add(relation.tableParente()));
        return avant;
    }

    /** Composantes fortement connexes : chaque table, avec celles qui l'atteignent et qu'elle atteint. */
    private static List<Set<String>> composantes(Set<String> noms, Map<String, Set<String>> avant) {
        Map<String, Set<String>> atteintes = new LinkedHashMap<>();
        noms.forEach(nom -> atteintes.put(nom, atteintes(nom, avant)));
        List<Set<String>> composantes = new ArrayList<>();
        Set<String> placees = new HashSet<>();
        for (String nom : new TreeSet<>(noms)) {
            if (placees.add(nom)) {
                Set<String> composante = new TreeSet<>();
                composante.add(nom);
                atteintes.get(nom).stream().filter(autre -> atteintes.get(autre).contains(nom)).forEach(composante::add);
                placees.addAll(composante);
                composantes.add(composante);
            }
        }
        return composantes;
    }

    private static Set<String> atteintes(String depart, Map<String, Set<String>> avant) {
        Set<String> vues = new HashSet<>();
        List<String> aVisiter = new ArrayList<>(avant.get(depart));
        while (!aVisiter.isEmpty()) {
            String courante = aVisiter.remove(aVisiter.size() - 1);
            if (vues.add(courante)) {
                aVisiter.addAll(avant.get(courante));
            }
        }
        return vues;
    }
}
