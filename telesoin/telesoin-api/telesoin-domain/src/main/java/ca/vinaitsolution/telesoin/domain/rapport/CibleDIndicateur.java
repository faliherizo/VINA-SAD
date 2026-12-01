package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Une version de cible fixée par l'établissement pour un indicateur d'attente (addenda 1, Q33; ADR-0175).
 *
 * <p>Aucune cible n'est livrée : Santé Québec les fixe, l'établissement les déclare. Une cible se déclare, elle ne se
 * réécrit pas — une nouvelle version, plus récente, l'emporte sur les jours qu'elle couvre ({@link
 * CiblesDeLEtablissement}). Une version sans valeur dit que la cible reste <em>à fixer</em> : c'est aussi ainsi qu'on
 * retire une cible, sans effacer celle qui valait.
 *
 * @param valeur la cible dans l'unité de l'indicateur, à une décimale au plus; {@code null} : à fixer
 * @param source d'où vient la cible (entente de gestion, communication de Santé Québec…), facultative
 */
public record CibleDIndicateur(UUID identifiant, IdentifiantEtablissement etablissement, IndicateurCible indicateur,
                               StatistiqueCiblee statistique, PorteeDeCible portee, BigDecimal valeur,
                               Validite validite, String source, Declaration declaration) {

    /** Au-delà, la saisie est une erreur : aucune attente ne se compte en centaines de milliers. */
    public static final BigDecimal VALEUR_MAXIMALE = new BigDecimal("99999.9");

    public static final int SOURCE_MAXIMALE = 200;

    /** Les jours où la version vaut, bornes comprises; sans fin, jusqu'à la suivante. */
    public record Validite(LocalDate du, LocalDate au) {

        public Validite {
            if (du == null) {
                throw new RegleMetierViolee("refus.domaine.rapport.cible-a-un-debut-de-validite",
                        "Une cible vaut à partir d'un jour.");
            }
            if (au != null && au.isBefore(du)) {
                throw new RegleMetierViolee("refus.domaine.rapport.fin-de-validite-precede-debut",
                        "La fin de validité d'une cible ne précède pas son début.");
            }
        }

        public boolean couvre(LocalDate jour) {
            return !jour.isBefore(du) && (au == null || !jour.isAfter(au));
        }

        public Optional<LocalDate> fin() {
            return Optional.ofNullable(au);
        }
    }

    /** Qui a déclaré la version, et quand. */
    public record Declaration(String par, Instant le) {

        public Declaration {
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.rapport.cible-imputable",
                        "Une cible est imputable : qui l'a déclarée, et quand.");
            }
        }
    }

    public CibleDIndicateur {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(etablissement, "etablissement");
        Objects.requireNonNull(validite, "validite");
        Objects.requireNonNull(declaration, "declaration");
        if (indicateur == null || statistique == null || portee == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.cible-nomme-indicateur-statistique-portee",
                    "Une cible nomme son indicateur, sa statistique et sa portée.");
        }
        if (!indicateur.admet(statistique)) {
            throw new RegleMetierViolee("refus.domaine.rapport.statistique-hors-indicateur",
                    "Cette statistique ne s'applique pas à cet indicateur.");
        }
        if (valeur != null && (valeur.signum() < 0 || valeur.compareTo(VALEUR_MAXIMALE) > 0
                || valeur.stripTrailingZeros().scale() > 1)) {
            throw new RegleMetierViolee("refus.domaine.rapport.cible-nombre-positif",
                    "Une cible est un nombre positif ou nul, à une décimale au plus.");
        }
        source = source == null || source.isBlank() ? null : source.strip();
        if (source != null && source.length() > SOURCE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.rapport.source-de-cible-trop-longue",
                    "La source d'une cible tient en 200 caractères.");
        }
    }

    /** La valeur, si elle est fixée. */
    public Optional<BigDecimal> valeurFixee() {
        return Optional.ofNullable(valeur);
    }

    public Optional<String> sourceEventuelle() {
        return Optional.ofNullable(source);
    }

    /** Vrai si la version porte sur cet indicateur et cette portée. */
    public boolean vise(IndicateurCible lIndicateur, PorteeDeCible laPortee) {
        return indicateur == lIndicateur && portee.equals(laPortee);
    }
}
