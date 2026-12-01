package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation.Sens;
import java.time.Instant;
import java.util.Optional;

/**
 * Une saisie de terrain en conflit et ce que l'équipe en a décidé (critère 6.9 du Devis, ADR-0084).
 *
 * <p>Une seule décision : appliquer ou écarter. Appliquer se fait sous la version du service que la personne a
 * lue; si le service a changé depuis, rien n'est appliqué ({@link EtatChangeDepuisLaLecture}). Une note
 * d'intervention n'a pas de version : elle s'ajoute aux autres et ne remplace rien.
 *
 * @param decision la décision déjà prise, s'il y en a une
 */
public record ConflitDeTerrain(OperationRecue recue, Optional<DecisionDeReconciliation> decision) {

    public ConflitDeTerrain {
        if (recue == null || recue.issue().nature() != IssueDeLOperation.EN_CONFLIT || recue.usager().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.tournee.seule-saisie-conflit-qui-vise-usager-reconcilie",
                    "Seule une saisie en conflit, qui vise un usager, se réconcilie.");
        }
        decision = decision == null ? Optional.empty() : decision;
        if (decision.filter(prise -> !prise.reception().equals(recue.identifiant())).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.tournee.decision-porte-autre-saisie",
                    "La décision porte sur une autre saisie.");
        }
    }

    public IdentifiantUsager usager() {
        return recue.usager().orElseThrow();
    }

    public boolean estDecide() {
        return decision.isPresent();
    }

    /**
     * Applique la saisie sous la version lue par la personne.
     *
     * @param versionLue     version du service que l'écran montrait
     * @param versionActuelle version du service au moment de décider
     */
    public DecisionDeReconciliation appliquer(String par, Instant le, int versionLue, int versionActuelle) {
        exigerADecider();
        if (recue.operation().nature().estVersionnee() && versionLue != versionActuelle) {
            throw new EtatChangeDepuisLaLecture(("Le service de cette visite a changé depuis votre lecture "
                    + "(version %d lue, %d maintenant) : relisez-le avant de décider.")
                    .formatted(versionLue, versionActuelle));
        }
        return new DecisionDeReconciliation(recue.identifiant(), recue.emetteur().etablissement(), usager(),
                Sens.APPLIQUEE, Optional.of(versionActuelle), Optional.empty(), par, le);
    }

    /** Écarte la saisie, avec son motif. */
    public DecisionDeReconciliation ecarter(String par, Instant le, String motif) {
        exigerADecider();
        return new DecisionDeReconciliation(recue.identifiant(), recue.emetteur().etablissement(), usager(),
                Sens.ECARTEE, Optional.empty(), Optional.ofNullable(motif), par, le);
    }

    private void exigerADecider() {
        if (estDecide()) {
            throw new RegleMetierViolee("refus.domaine.tournee.saisie-deja-ete-appliquee-ecartee-decision-reprend",
                    "Cette saisie a déjà été appliquée ou écartée : la décision ne se reprend "
                    + "pas.");
        }
    }
}
