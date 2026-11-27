package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Objects;

/**
 * Une version publiée, signée et immuable des règles d'un type de prestataire (critère 8.3, ADR-0141), comme les
 * autres configurations versionnées (FONC-T05) : la plus récente fait foi; les précédentes se relisent telles
 * qu'elles étaient. Une version ne se publie que si elle change quelque chose, et elle dit pourquoi.
 *
 * @param numero croissant sans trou par type, à partir de 1
 */
public record VersionDesReglesDuType(IdentifiantEtablissement etablissement, IdentifiantValeur type, int numero,
                                     ReglesDuTypeDePartenaire regles, Signature signature) {

    static final int MOTIF_MAXIMAL = 500;

    /** Qui a publié la version, quand et pourquoi. */
    public record Signature(String par, Instant le, String motif) {

        public Signature {
            motif = Coordonnees.nettoyer(motif, MOTIF_MAXIMAL, "Le motif");
            if (par == null || par.isBlank() || le == null || motif == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.regles-du-type-signees-et-motivees",
                        "Une version des règles d'un type dit qui la publie, quand et pourquoi.");
            }
        }
    }

    public VersionDesReglesDuType {
        Objects.requireNonNull(etablissement, "etablissement");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(regles, "regles");
        Objects.requireNonNull(signature, "signature");
        if (numero < 1) {
            throw new RegleMetierViolee("refus.domaine.partenaire.version-des-regles-numerotee-depuis-un",
                    "Les versions des règles d'un type se numérotent à partir de 1.");
        }
    }

    /** La première version des règles d'un type. */
    public static VersionDesReglesDuType premiere(IdentifiantEtablissement etablissement, IdentifiantValeur type,
                                                  ReglesDuTypeDePartenaire regles, Signature signature) {
        return new VersionDesReglesDuType(etablissement, type, 1, regles, signature);
    }

    /** La version qui suit celle-ci, si elle change les règles. */
    public VersionDesReglesDuType suivante(ReglesDuTypeDePartenaire nouvelles, Signature signature) {
        if (regles.equals(nouvelles)) {
            throw new RegleMetierViolee("refus.domaine.partenaire.regles-du-type-inchangees",
                    "Ces règles sont déjà celles du type : aucune version n'est publiée.");
        }
        return new VersionDesReglesDuType(etablissement, type, numero + 1, nouvelles, signature);
    }
}
