package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Les fusions en vigueur autour d'un dossier (critère 19.7, US-637, ADR-0243) : seules comptent celles dont la dernière
 * décision est « fusionné » — une fusion annulée rend les deux dossiers distincts. Un dossier versé dans un dossier
 * lui-même versé mène au dernier conservé; une boucle, que rien ne devrait produire, s'arrête au premier dossier revu.
 */
public record ReseauDesFusions(List<DoublonDUsagers> fusions) {

    public ReseauDesFusions {
        fusions = fusions == null ? List.of()
                : fusions.stream().filter(doublon -> doublon.etat() == DoublonDUsagers.Etat.FUSIONNE).distinct()
                        .toList();
    }

    /** Le dossier qui demeure pour ce dossier : lui-même s'il n'a été versé dans aucun autre. */
    public IdentifiantUsager conserveDe(IdentifiantUsager dossier) {
        Set<IdentifiantUsager> vus = new HashSet<>(Set.of(dossier));
        IdentifiantUsager courant = dossier;
        Optional<IdentifiantUsager> suivant = versementDe(courant);
        while (suivant.isPresent() && vus.add(suivant.get())) {
            courant = suivant.get();
            suivant = versementDe(courant);
        }
        return courant;
    }

    /** Ce dossier a-t-il été versé dans un autre ? */
    public boolean estVerse(IdentifiantUsager dossier) {
        return !conserveDe(dossier).equals(dossier);
    }

    /** Les dossiers versés dans celui-ci, directement ou par un dossier versé, du plus proche au plus lointain. */
    public List<IdentifiantUsager> versesDans(IdentifiantUsager conserve) {
        List<IdentifiantUsager> verses = new ArrayList<>();
        Set<IdentifiantUsager> vus = new HashSet<>(Set.of(conserve));
        Deque<IdentifiantUsager> aParcourir = new ArrayDeque<>(List.of(conserve));
        while (!aParcourir.isEmpty()) {
            IdentifiantUsager courant = aParcourir.poll();
            fusions.stream().filter(doublon -> doublon.conserve().equals(courant)).map(DoublonDUsagers::verse)
                    .filter(vus::add).forEach(verse -> {
                        verses.add(verse);
                        aParcourir.add(verse);
                    });
        }
        return List.copyOf(verses);
    }

    /** L'autre dossier de chaque fusion qui nomme celui-ci : ce qu'il reste à lire pour compléter le réseau. */
    public Set<IdentifiantUsager> voisinsDe(IdentifiantUsager dossier) {
        Set<IdentifiantUsager> voisins = new HashSet<>();
        fusions.stream().filter(doublon -> doublon.conserve().equals(dossier)).forEach(d -> voisins.add(d.verse()));
        fusions.stream().filter(doublon -> doublon.verse().equals(dossier)).forEach(d -> voisins.add(d.conserve()));
        return Set.copyOf(voisins);
    }

    private Optional<IdentifiantUsager> versementDe(IdentifiantUsager dossier) {
        return fusions.stream().filter(doublon -> doublon.verse().equals(dossier)).map(DoublonDUsagers::conserve)
                .findFirst();
    }
}
