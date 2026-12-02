package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * La présence datée d'une personne dans un fil (ADR-0182).
 *
 * <p>Datée, parce qu'une personne ne lit que ce qui a été écrit pendant qu'elle participait : la nouvelle venue d'un
 * comité n'hérite pas des échanges d'avant son arrivée, celle qui en part ne lit plus ce qui suit. Un partenaire porte
 * son partenaire : il n'est jamais modérateur.
 *
 * @param identifiant la participation, inscrite une fois et close une fois
 * @param compte le compte qui participe
 * @param role membre ou modérateur
 * @param partenaire le partenaire au nom duquel ce compte participe; vide pour une personne de l'établissement
 * @param depuis le début de la participation
 * @param jusqua sa fin; vide tant qu'elle dure
 */
public record Participation(UUID identifiant, String compte, RoleDansLeFil role, Optional<UUID> partenaire,
                            Instant depuis, Optional<Instant> jusqua) {

    public Participation {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(depuis, "depuis");
        partenaire = Objects.requireNonNullElse(partenaire, Optional.empty());
        jusqua = Objects.requireNonNullElse(jusqua, Optional.empty());
        if (compte == null || compte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.participant-toujours-nomme",
                    "Une personne qui participe à un fil est toujours nommée par son compte.");
        }
        compte = compte.strip();
        if (partenaire.isPresent() && role == RoleDansLeFil.MODERATEUR) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.partenaire-jamais-moderateur",
                    "Un partenaire participe à un groupe, il ne le modère pas.");
        }
    }

    /** Une participation qui commence maintenant, pour l'établissement. */
    public static Participation ouverte(UUID identifiant, String compte, RoleDansLeFil role, Instant depuis) {
        return new Participation(identifiant, compte, role, Optional.empty(), depuis, Optional.empty());
    }

    /** Vraie à cet instant, bornes comprises. */
    public boolean estActiveA(Instant instant) {
        return !instant.isBefore(depuis) && jusqua.map(fin -> !instant.isAfter(fin)).orElse(true);
    }

    public boolean estModeratrice() {
        return role == RoleDansLeFil.MODERATEUR;
    }

    public boolean estPartenaire() {
        return partenaire.isPresent();
    }

    /** La même participation, close à cet instant. */
    public Participation close(Instant le) {
        return new Participation(identifiant, compte, role, partenaire, depuis, Optional.of(le));
    }
}
