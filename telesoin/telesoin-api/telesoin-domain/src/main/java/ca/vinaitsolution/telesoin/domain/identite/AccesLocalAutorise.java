package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;

/**
 * Autorisation expresse de se connecter par mot de passe local alors que l'établissement exige la
 * connexion institutionnelle (devis 18.3, 18.10).
 *
 * <p>Inventoriée, motivée, signée et <strong>à échéance</strong> : une exception qui ne se revoit
 * jamais devient un accès permanent que plus personne ne sait justifier. Passée sa date de revue,
 * elle ne dispense plus de rien, et le compte retombe sous la règle commune.
 */
public record AccesLocalAutorise(IdentifiantEtablissement etablissement, String compte, MotifDAccesLocal motif,
                                 String justification, String autorisePar, Instant autoriseLe,
                                 Instant revoirAvant) {

    /** Au-delà d'un an, l'exception n'est plus « périodiquement révisée ». */
    public static final Duration DUREE_MAXIMALE = Duration.ofDays(366);

    public AccesLocalAutorise {
        if (etablissement == null || estVide(compte) || motif == null || estVide(autorisePar)
                || autoriseLe == null || revoirAvant == null) {
            throw new RegleMetierViolee("refus.domaine.identite.autorisation-acces-local-nomme-son-compte-son",
                    "Une autorisation d'accès local nomme son compte, son motif et son auteur.");
        }
        if (estVide(justification)) {
            throw new RegleMetierViolee("refus.domaine.identite.autorisation-acces-local-justifie-ecrit",
                    "Une autorisation d'accès local se justifie par écrit.");
        }
        if (!revoirAvant.isAfter(autoriseLe) || revoirAvant.isAfter(autoriseLe.plus(DUREE_MAXIMALE))) {
            throw new RegleMetierViolee("refus.domaine.identite.autorisation-acces-local-revoit-annee-suit",
                    "Une autorisation d'accès local se revoit dans l'année qui suit.");
        }
        compte = compte.trim().toLowerCase();
        justification = justification.strip();
    }

    public boolean estEnVigueurA(Instant maintenant) {
        return maintenant.isBefore(revoirAvant);
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
