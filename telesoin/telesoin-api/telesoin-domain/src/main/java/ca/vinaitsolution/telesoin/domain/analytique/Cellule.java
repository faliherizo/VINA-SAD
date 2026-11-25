package ca.vinaitsolution.telesoin.domain.analytique;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Une cellule lue dans une vue analytique, typée (critère 11.3, ADR-0098) : le flux OData la sert sous son type,
 * l'écran et le CSV sous sa forme texte.
 */
public sealed interface Cellule {

    /** Forme texte : ISO 8601 pour les jours et les instants, point décimal, « vrai » ou « faux », vide. */
    String enTexte();

    record Texte(String valeur) implements Cellule {
        @Override
        public String enTexte() {
            return valeur;
        }
    }

    record Nombre(BigDecimal valeur) implements Cellule {
        @Override
        public String enTexte() {
            return valeur.toPlainString();
        }
    }

    record Jour(LocalDate valeur) implements Cellule {
        @Override
        public String enTexte() {
            return valeur.toString();
        }
    }

    record Moment(Instant valeur) implements Cellule {
        @Override
        public String enTexte() {
            return valeur.toString();
        }
    }

    record Booleen(boolean valeur) implements Cellule {
        @Override
        public String enTexte() {
            return valeur ? "vrai" : "faux";
        }
    }

    /** Aucune valeur en base. */
    record Vide() implements Cellule {
        @Override
        public String enTexte() {
            return "";
        }
    }
}
