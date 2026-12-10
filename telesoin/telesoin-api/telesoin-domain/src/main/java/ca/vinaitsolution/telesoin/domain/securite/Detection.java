package ca.vinaitsolution.telesoin.domain.securite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Événement proposé par la détection, en attente qu'une personne le qualifie.
 *
 * <p>La détection propose, elle ne décide pas : un verrouillage peut n'être qu'une personne qui a
 * oublié son mot de passe. Ouvrir un événement — et faire courir le délai de signalement — reste un
 * jugement humain, motivé, consigné une fois.
 *
 * @param qualification {@code null} tant que personne n'a statué
 */
public record Detection(UUID identifiant, IdentifiantEtablissement etablissement, Constat constat,
                        Qualification qualification) {

    public Detection {
        if (identifiant == null || etablissement == null || constat == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.detection-porte-identifiant-etablissement-constat",
                    "Une détection porte son identifiant, son établissement et son constat.");
        }
    }

    public static Detection proposer(UUID identifiant, IdentifiantEtablissement etablissement, Constat constat) {
        return new Detection(identifiant, etablissement, constat, null);
    }

    public boolean estAQualifier() {
        return qualification == null;
    }

    public Optional<Qualification> qualificationEventuelle() {
        return Optional.ofNullable(qualification);
    }

    public Detection qualifier(Qualification decision) {
        Objects.requireNonNull(decision, "qualification");
        if (!estAQualifier()) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.detection-qualifiee-qualification-refait",
                    "Cette détection est déjà qualifiée : sa qualification ne se refait pas.");
        }
        return new Detection(identifiant, etablissement, constat, decision);
    }
}
