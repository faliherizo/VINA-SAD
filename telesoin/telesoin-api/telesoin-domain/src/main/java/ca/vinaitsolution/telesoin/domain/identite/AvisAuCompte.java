package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un avis au titulaire d'un compte, montré à sa connexion jusqu'à ce qu'il en prenne connaissance (US-647,
 * ADR-0244). Prendre connaissance une seconde fois ne change rien.
 *
 * @param compte l'identifiant de connexion du compte avisé
 * @param cause  la décision qui l'a fait naître : pour une fusion, le doublon
 */
public record AvisAuCompte(UUID identifiant, IdentifiantEtablissement etablissement, String compte,
                           NatureDAvisAuCompte nature, UUID cause, Instant emisLe, Optional<Instant> luLe) {

    public AvisAuCompte {
        if (identifiant == null || etablissement == null || compte == null || compte.isBlank() || nature == null
                || cause == null || emisLe == null) {
            throw new RegleMetierViolee("refus.domaine.identite.avis-nomme-compte-nature-cause",
                    "Un avis nomme son compte, sa nature, sa cause et sa date.");
        }
        luLe = luLe == null ? Optional.empty() : luLe;
    }

    /** Un avis émis à ce compte. */
    public static AvisAuCompte emettre(UUID identifiant, CompteUtilisateur compte, NatureDAvisAuCompte nature,
                                       UUID cause, Instant le) {
        return new AvisAuCompte(identifiant, compte.etablissement(), compte.identifiant(), nature, cause, le,
                Optional.empty());
    }

    public boolean estLu() {
        return luLe.isPresent();
    }

    /** L'avis lu à cet instant; déjà lu, il garde son premier instant. */
    public AvisAuCompte lu(Instant le) {
        return estLu() ? this : new AvisAuCompte(identifiant, etablissement, compte, nature, cause, emisLe,
                Optional.of(le));
    }
}
