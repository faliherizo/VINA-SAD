package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * La suspension d'un compte, avec son motif et la décision qui l'a causée (US-647, ADR-0244). Elle se lève une fois :
 * lever une suspension déjà levée ne change rien, pour qu'un geste rejoué ne réactive pas deux fois le même compte.
 *
 * @param compte l'identifiant de connexion du compte suspendu
 * @param cause  la décision qui l'a suspendu : pour une fusion, le doublon fusionné
 */
public record SuspensionDeCompte(UUID identifiant, IdentifiantEtablissement etablissement, String compte,
                                 MotifDeSuspension motif, UUID cause, Instant suspendueLe,
                                 Optional<Instant> leveeLe) {

    public SuspensionDeCompte {
        if (identifiant == null || etablissement == null || compte == null || compte.isBlank() || motif == null
                || cause == null || suspendueLe == null) {
            throw new RegleMetierViolee("refus.domaine.identite.suspension-nomme-compte-motif-cause",
                    "Une suspension nomme son compte, son motif, sa cause et sa date.");
        }
        leveeLe = leveeLe == null ? Optional.empty() : leveeLe;
    }

    /** Une suspension qui commence. */
    public static SuspensionDeCompte commencer(UUID identifiant, CompteUtilisateur compte, MotifDeSuspension motif,
                                               UUID cause, Instant le) {
        return new SuspensionDeCompte(identifiant, compte.etablissement(), compte.identifiant(), motif, cause, le,
                Optional.empty());
    }

    public boolean estEnVigueur() {
        return leveeLe.isEmpty();
    }

    /** La suspension levée à cet instant; déjà levée, elle reste telle quelle. */
    public SuspensionDeCompte lever(Instant le) {
        return estEnVigueur()
                ? new SuspensionDeCompte(identifiant, etablissement, compte, motif, cause, suspendueLe, Optional.of(le))
                : this;
    }
}
