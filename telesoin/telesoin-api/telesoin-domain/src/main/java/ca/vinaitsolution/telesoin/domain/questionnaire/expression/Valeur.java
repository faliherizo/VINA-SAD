package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Valeur manipulée par le langage d'expressions des formulaires (ADR-0032).
 *
 * <p>Six natures, et pas une de plus : nombre, texte, booléen, jour, liste et « nul ». Le nul n'est
 * pas une erreur : c'est « inconnu », et il se propage. Une addition dont un terme manque n'invente
 * pas zéro; une comparaison qui porte sur une réponse absente ne décide rien. C'est ce qui permet au
 * serveur et au navigateur de rendre exactement le même verdict sans jamais lever d'exception en
 * cours de saisie.
 *
 * <p>Le nombre est un double IEEE 754 : c'est le seul nombre que JavaScript connaisse, et c'est la
 * condition pour que les deux évaluateurs calculent au bit près la même chose.
 */
public sealed interface Valeur {

    /** Plus grande valeur absolue admise : au-delà, un calcul clinique n'a plus de sens. */
    double BORNE = 1e15;

    Valeur NUL = new Nulle();
    Valeur VRAI = new Booleen(true);
    Valeur FAUX = new Booleen(false);

    /** Nombre borné : l'infini, le non-nombre et l'excès deviennent « inconnu ». */
    static Valeur nombre(double valeur) {
        if (Double.isNaN(valeur) || Math.abs(valeur) > BORNE) {
            return NUL;
        }
        return new Nombre(valeur == 0 ? 0 : valeur);
    }

    static Valeur booleen(boolean valeur) {
        return valeur ? VRAI : FAUX;
    }

    /** Représentation canonique, identique à celle de l'évaluateur du navigateur (cas partagés). */
    String decrire();

    record Nombre(double valeur) implements Valeur {
        @Override
        public String decrire() {
            return "nombre:" + Formatage.nombre(valeur);
        }
    }

    record Texte(String valeur) implements Valeur {
        @Override
        public String decrire() {
            return "texte:" + valeur;
        }
    }

    record Booleen(boolean valeur) implements Valeur {
        @Override
        public String decrire() {
            return valeur ? "booleen:vrai" : "booleen:faux";
        }
    }

    /** Jour civil, compté en jours depuis le 1970-01-01 — un entier se compare et se soustrait. */
    record Jour(long jourEpoque) implements Valeur {
        @Override
        public String decrire() {
            return "jour:" + LocalDate.ofEpochDay(jourEpoque);
        }
    }

    /** Valeurs d'un groupe répétable, ou options d'un choix multiple. */
    record Liste(List<Valeur> elements) implements Valeur {
        public Liste {
            elements = List.copyOf(elements);
        }

        @Override
        public String decrire() {
            return elements.stream().map(Valeur::decrire).collect(Collectors.joining(",", "liste:[", "]"));
        }
    }

    record Nulle() implements Valeur {
        @Override
        public String decrire() {
            return "nul";
        }
    }
}
