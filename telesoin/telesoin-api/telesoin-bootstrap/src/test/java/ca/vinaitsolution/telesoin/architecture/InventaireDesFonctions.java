package ca.vinaitsolution.telesoin.architecture;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * FONC-S12 — inventaire de référence des fonctions offertes, tel qu'il est versionné dans le dépôt
 * ({@code telesoin-api/fonctions-offertes.txt}).
 *
 * <p>Format, une entrée par ligne :
 * <pre>
 * module plateforme
 * ecran WEB /nouveautes
 * http GET /api/nouveautes
 * retrait http GET /api/ancienne | décision : DEC-2027-03 (comité de pilotage du 2027-03-14)
 * </pre>
 * Les lignes vides et celles qui commencent par « # » sont des commentaires. Toute autre forme est
 * refusée : une ligne mal écrite qui serait ignorée laisserait passer le retrait qu'elle consignait.
 */
record InventaireDesFonctions(SortedSet<String> offertes, SortedMap<String, String> retraits) {

    private static final Pattern ENTREE = Pattern.compile("^(module|ecran|http) \\S.*$");
    private static final Pattern RETRAIT =
            Pattern.compile("^retrait ((?:module|ecran|http) \\S.*?) \\| décision : (\\S.*)$");

    static InventaireDesFonctions lire(String texte) {
        SortedSet<String> offertes = new TreeSet<>();
        SortedMap<String, String> retraits = new TreeMap<>();
        List<String> malFormees = new ArrayList<>();
        for (String brute : texte.split("\n")) {
            String ligne = brute.strip();
            if (ligne.isEmpty() || ligne.startsWith("#")) {
                continue;
            }
            Matcher retrait = RETRAIT.matcher(ligne);
            if (retrait.matches()) {
                retraits.put(retrait.group(1).strip(), retrait.group(2).strip());
            } else if (ENTREE.matcher(ligne).matches()) {
                offertes.add(ligne);
            } else {
                malFormees.add(ligne);
            }
        }
        if (!malFormees.isEmpty()) {
            throw new IllegalArgumentException("Lignes mal formées dans l'inventaire : " + malFormees);
        }
        return new InventaireDesFonctions(offertes, retraits);
    }

    /** Ce qui sépare le code de la référence. Vide partout : la construction peut continuer. */
    record Ecarts(SortedSet<String> retireesSansDecision, SortedSet<String> ajoutsNonConsignes,
                  SortedSet<String> retraitsReintroduits, SortedSet<String> offertesEtRetirees) {

        boolean aucun() {
            return retireesSansDecision.isEmpty() && ajoutsNonConsignes.isEmpty()
                    && retraitsReintroduits.isEmpty() && offertesEtRetirees.isEmpty();
        }
    }

    Ecarts comparer(Set<String> courantes) {
        SortedSet<String> retirees = new TreeSet<>(offertes);
        retirees.removeAll(courantes);
        SortedSet<String> ajouts = new TreeSet<>(courantes);
        ajouts.removeAll(offertes);
        ajouts.removeAll(retraits.keySet());
        SortedSet<String> reintroduits = new TreeSet<>(retraits.keySet());
        reintroduits.retainAll(courantes);
        SortedSet<String> contradictoires = new TreeSet<>(offertes);
        contradictoires.retainAll(retraits.keySet());
        return new Ecarts(retirees, ajouts, reintroduits, contradictoires);
    }

    /**
     * Texte de l'inventaire après consignation des ajouts : les entrées offertes de la référence
     * sont gardées, même absentes du code — un retrait ne se consigne jamais tout seul, il exige
     * qu'une personne écrive sa décision.
     */
    String avecLesAjouts(String entete, Set<String> courantes) {
        SortedSet<String> toutes = new TreeSet<>(offertes);
        toutes.addAll(courantes);
        toutes.removeAll(retraits.keySet());
        StringBuilder texte = new StringBuilder(entete);
        String section = "";
        for (String entree : toutes) {
            String type = entree.substring(0, entree.indexOf(' '));
            if (!type.equals(section)) {
                texte.append('\n');
                section = type;
            }
            texte.append(entree).append('\n');
        }
        texte.append("\n# Retraits décidés : « retrait <entrée> | décision : <référence de la décision> ».\n");
        for (Map.Entry<String, String> retrait : retraits.entrySet()) {
            texte.append("retrait ").append(retrait.getKey()).append(" | décision : ")
                    .append(retrait.getValue()).append('\n');
        }
        return texte.toString();
    }
}
