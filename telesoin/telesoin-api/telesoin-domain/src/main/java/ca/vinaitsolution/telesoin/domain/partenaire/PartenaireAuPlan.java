package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un partenaire externe nommé au plan d'un usager (addenda 1, Q18; critères 4.2 et 8.2; ADR-0178) : une organisation
 * du répertoire, le rôle qu'elle tient au plan et, au besoin, la personne-ressource — un compte rattaché à ce
 * partenaire — à qui seule l'accès s'ouvrira. La nomination documente le plan; elle n'ouvre rien au portail : seul
 * un {@link AccesAuPlan} accordé le fait. Elle ne se modifie pas; elle se retire, motivée, une fois.
 *
 * @param engagement le partenaire, son rôle au plan et sa personne-ressource
 * @param nomination qui l'a nommé, et quand
 */
public record PartenaireAuPlan(UUID identifiant, IdentifiantEtablissement etablissement, PlanVise vise,
                               Engagement engagement, InscriptionAuPlan nomination, Optional<RetraitAuPlan> retrait) {

    /**
     * Ce à quoi le partenaire s'engage au plan.
     *
     * @param role              son rôle au plan, en clair (par exemple « Aide à l'hygiène deux fois par semaine »)
     * @param personneRessource le compte rattaché au partenaire à qui seul l'accès s'ouvre; vide : tout compte
     *                          rattaché au partenaire
     */
    public record Engagement(UUID partenaire, String role, Optional<String> personneRessource) {

        static final int ROLE_MAXIMAL = 300;

        public Engagement {
            role = role == null ? null : role.strip();
            if (partenaire == null || role == null || role.isEmpty() || role.length() > ROLE_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.partenaire.nommez-partenaire-et-role-au-plan",
                        "Nommez le partenaire et son rôle au plan ({{maximum}} caractères au plus).",
                        ParametreDeRefus.nombre("maximum", ROLE_MAXIMAL));
            }
            personneRessource = Objects.requireNonNullElse(personneRessource, Optional.<String>empty())
                    .map(String::strip).filter(compte -> !compte.isEmpty());
        }
    }

    public PartenaireAuPlan {
        if (identifiant == null || etablissement == null || vise == null || engagement == null || nomination == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.nomination-nomme-plan-partenaire-auteur",
                    "Une nomination au plan nomme son plan, son partenaire, son auteur et sa date.");
        }
        retrait = Objects.requireNonNullElse(retrait, Optional.empty());
    }

    public UUID partenaire() {
        return engagement.partenaire();
    }

    public boolean estActive() {
        return retrait.isEmpty();
    }

    /** Vrai si l'accès accordé sur cette nomination s'ouvre à ce compte : la personne-ressource, ou tout compte. */
    public boolean ouverteA(String compte) {
        return engagement.personneRessource().map(personne -> personne.equalsIgnoreCase(compte)).orElse(true);
    }

    /** La même nomination, retirée; une seule fois. */
    public PartenaireAuPlan retirer(RetraitAuPlan leRetrait) {
        Objects.requireNonNull(leRetrait, "retrait");
        if (!estActive()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.partenaire-deja-retire-du-plan",
                    "Ce partenaire est déjà retiré du plan.");
        }
        return new PartenaireAuPlan(identifiant, etablissement, vise, engagement, nomination, Optional.of(leRetrait));
    }
}
