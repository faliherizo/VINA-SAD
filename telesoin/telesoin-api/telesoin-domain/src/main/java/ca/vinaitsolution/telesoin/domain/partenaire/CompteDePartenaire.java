package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Rattachement d'un compte de la plateforme à un partenaire (critères 8.2 et 8.3, ADR-0047) : c'est lui qui
 * dit au nom de quel partenaire une personne agit au portail. Le compte lui-même, son rôle partenaire et son
 * authentification relèvent de l'administration des comptes; le rattachement se retire, motivé, une fois.
 */
public record CompteDePartenaire(UUID identifiant, UUID partenaire, IdentifiantEtablissement etablissement,
                                 String compte, String rattachePar, Instant rattacheLe, Optional<Retrait> retrait) {

    static final int MOTIF_MAXIMAL = 500;

    /** Le retrait du rattachement : qui, quand, pourquoi. */
    public record Retrait(String par, Instant le, String motif) {

        public Retrait {
            motif = Coordonnees.nettoyer(motif, MOTIF_MAXIMAL, "Le motif du retrait");
            if (par == null || par.isBlank() || le == null || motif == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.retrait-compte-dit-retire-quand-pourquoi",
                        "Un retrait de compte dit qui l'a retiré, quand et pourquoi.");
            }
        }
    }

    public CompteDePartenaire {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(partenaire, "partenaire");
        Objects.requireNonNull(etablissement, "etablissement");
        retrait = retrait == null ? Optional.empty() : retrait;
        if (compte == null || compte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.nommez-compte-rattacher-partenaire",
                    "Nommez le compte à rattacher au partenaire.");
        }
        compte = compte.strip();
        if (rattachePar == null || rattachePar.isBlank() || rattacheLe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.rattachement-compte-imputable-date",
                    "Un rattachement de compte est imputable et daté.");
        }
    }

    public boolean estActif() {
        return retrait.isEmpty();
    }

    /** Retire le rattachement, une fois. */
    public CompteDePartenaire retirer(Retrait leRetrait) {
        Objects.requireNonNull(leRetrait, "retrait");
        if (!estActif()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.compte-deja-plus-rattache-partenaire",
                    "Ce compte n'est déjà plus rattaché au partenaire.");
        }
        return new CompteDePartenaire(identifiant, partenaire, etablissement, compte, rattachePar, rattacheLe,
                Optional.of(leRetrait));
    }
}
