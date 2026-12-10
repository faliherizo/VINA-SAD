package ca.vinaitsolution.telesoin.domain.partage;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Une donnée citée par un refus, nommée comme le paramètre {@code {{nom}}} de son gabarit (critère 1.2,
 * ADR-0123).
 *
 * <p>Typée plutôt que déjà rédigée : la frontière qui traduit le refus met un nombre ou une date à la forme
 * de la langue demandée. Le domaine, lui, la rédige au plus simple — c'est la forme du texte français qu'il
 * composait déjà par concaténation, conservé tel quel.
 */
public sealed interface ParametreDeRefus extends Serializable {

    /** Les noms admis par {@code ParametresDInterpolation} : une lettre, puis des lettres, chiffres ou soulignés. */
    Pattern NOM = Pattern.compile("[A-Za-z]\\w*");

    String nom();

    /** La valeur telle que le texte français la cite. */
    String enFrancais();

    static ParametreDeRefus texte(String nom, String valeur) {
        return new Texte(nom, valeur);
    }

    static ParametreDeRefus nombre(String nom, long valeur) {
        return new Nombre(nom, valeur);
    }

    static ParametreDeRefus jour(String nom, LocalDate valeur) {
        return new Jour(nom, valeur);
    }

    static ParametreDeRefus motifs(String nom, List<MotifDeRefus> motifs) {
        return new Motifs(nom, motifs);
    }

    static ParametreDeRefus motif(String nom, MotifDeRefus motif) {
        return new Motifs(nom, List.of(motif));
    }

    /** Un texte cité tel quel : un code, un nom, une valeur saisie. Nul, il s'écrit {@code null}, comme concaténé. */
    record Texte(String nom, String valeur) implements ParametreDeRefus {
        public Texte {
            exigerNom(nom);
        }

        @Override
        public String enFrancais() {
            return String.valueOf(valeur);
        }
    }

    /** Un nombre entier : une limite, un compte. */
    record Nombre(String nom, long valeur) implements ParametreDeRefus {
        public Nombre {
            exigerNom(nom);
        }

        @Override
        public String enFrancais() {
            return Long.toString(valeur);
        }
    }

    /** Un jour du calendrier, cité en français sous sa forme ISO, comme le faisait la concaténation. */
    record Jour(String nom, LocalDate valeur) implements ParametreDeRefus {
        public Jour {
            exigerNom(nom);
            Objects.requireNonNull(valeur, "Un jour cité par un refus est connu.");
        }

        @Override
        public String enFrancais() {
            return valeur.toString();
        }
    }

    /**
     * D'autres refus cités par celui-ci, à la suite, séparés d'une espace (US-604) : le détail d'une expression
     * invalide, les anomalies d'une fiche. Chacun porte sa clé, et la frontière qui traduit le refus traduit
     * aussi chacun d'eux — sans quoi le refus traduit citerait un détail resté en français.
     */
    record Motifs(String nom, List<MotifDeRefus> motifs) implements ParametreDeRefus {
        public Motifs {
            exigerNom(nom);
            motifs = List.copyOf(motifs);
        }

        @Override
        public String enFrancais() {
            return motifs.stream().map(MotifDeRefus::enFrancais).collect(Collectors.joining(" "));
        }
    }

    private static void exigerNom(String nom) {
        if (nom == null || !NOM.matcher(nom).matches()) {
            throw new IllegalArgumentException("« %s » n'est pas un nom de paramètre de refus.".formatted(nom));
        }
    }
}
