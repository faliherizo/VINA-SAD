package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Les moteurs d'IA qu'un établissement a retenus, système par système, en ajout seul (Devis 20.3).
 *
 * <p>Le choix appartient à l'établissement, non à une variable d'environnement de la plateforme : deux
 * établissements servis par la même plateforme peuvent retenir deux moteurs différents, et chacun peut
 * revenir aux règles locales sans attendre un redéploiement (Devis 21.6).
 */
public final class ChoixDesMoteursIa {

    private static final Comparator<ChoixDeMoteurIa> CHRONOLOGIE = Comparator
            .comparing(ChoixDeMoteurIa::effectifDu)
            .thenComparing(choix -> choix.saisie().a());

    private final IdentifiantEtablissement etablissement;
    private final List<ChoixDeMoteurIa> choix;

    public ChoixDesMoteursIa(IdentifiantEtablissement etablissement, List<ChoixDeMoteurIa> choix) {
        if (etablissement == null) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.choix-moteurs-ia-ceux-etablissement",
                    "Les choix de moteurs d'IA sont ceux d'un établissement.");
        }
        this.etablissement = etablissement;
        this.choix = (choix == null ? List.<ChoixDeMoteurIa>of() : choix).stream().sorted(CHRONOLOGIE).toList();
    }

    public static ChoixDesMoteursIa aucun(IdentifiantEtablissement etablissement) {
        return new ChoixDesMoteursIa(etablissement, List.of());
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    /** Les choix d'un système, du plus récent (par date d'effet, puis par saisie) au plus ancien. */
    public List<ChoixDeMoteurIa> historique(String systeme) {
        return choix.stream().filter(ligne -> ligne.systeme().equals(systeme))
                .sorted(CHRONOLOGIE.reversed()).toList();
    }

    /** Le choix qui gouverne ce jour-là : le dernier entré en effet, à date égale le dernier saisi. */
    public Optional<ChoixDeMoteurIa> enVigueurLe(String systeme, LocalDate jour) {
        return historique(systeme).stream().filter(ligne -> !ligne.effectifDu().isAfter(jour)).findFirst();
    }

    /**
     * Ajoute un choix. Jamais rétroactif : ce qui a été produit sous l'ancien moteur l'a été, et
     * l'historique doit continuer de le dire.
     */
    public ChoixDesMoteursIa choisir(ChoixDeMoteurIa nouveau, LocalDate aujourdHui) {
        if (nouveau.effectifDu().isBefore(aujourdHui)) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.choix-moteur-ia-inscrit-retroactivement-choisissez-aujourd",
                    "Un choix de moteur d'IA ne s'inscrit pas rétroactivement : choisissez aujourd'hui ou une "
                    + "date future.");
        }
        List<ChoixDeMoteurIa> suivants = new ArrayList<>(choix);
        suivants.add(nouveau);
        return new ChoixDesMoteursIa(etablissement, suivants);
    }
}
