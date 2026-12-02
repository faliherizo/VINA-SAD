package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Une fenêtre de travaux planifiés (Devis 14.8, 17.1; ADR-0187) : ce qui a été annoncé, par qui et quand, et son
 * annulation s'il y a lieu. Une fenêtre ne se modifie pas : on l'annule et on en annonce une autre, parce que les
 * établissements ont été avisés de celle-ci et que le préavis court depuis cet avis.
 *
 * @param annulation {@code null} tant que la fenêtre n'est pas annulée
 */
public record FenetreDeTravaux(UUID identifiant, AnnonceDeTravaux annonce, Signature annoncee, Signature annulation) {

    public FenetreDeTravaux {
        Objects.requireNonNull(identifiant, "Une fenêtre de travaux a un identifiant.");
        Objects.requireNonNull(annonce, "Une fenêtre de travaux a son annonce.");
        Objects.requireNonNull(annoncee, "Une fenêtre de travaux a été annoncée par quelqu'un.");
    }

    /** Qui a fait le geste, et quand. */
    public record Signature(String par, Instant a) {

        public Signature {
            Objects.requireNonNull(par, "Un geste a son auteur.");
            Objects.requireNonNull(a, "Un geste a son instant.");
        }
    }

    public static FenetreDeTravaux annoncer(UUID identifiant, AnnonceDeTravaux annonce, Signature annoncee) {
        return new FenetreDeTravaux(identifiant, annonce, annoncee, null);
    }

    public Optional<Signature> annulee() {
        return Optional.ofNullable(annulation);
    }

    public boolean estAnnulee() {
        return annulation != null;
    }

    public EtatDeLaFenetre etat() {
        return estAnnulee() ? EtatDeLaFenetre.ANNULEE : EtatDeLaFenetre.PLANIFIEE;
    }

    /**
     * Annule la fenêtre avant son début. Commencés, les travaux ne s'annulent plus : ils ont eu lieu, et le calcul de
     * disponibilité doit les voir.
     */
    public FenetreDeTravaux annuler(Signature signature) {
        if (estAnnulee()) {
            throw new RegleMetierViolee("refus.domaine.travaux.deja-annulee",
                    "Cette fenêtre de travaux est déjà annulée.");
        }
        if (!signature.a().isBefore(annonce.plage().debut())) {
            throw new RegleMetierViolee("refus.domaine.travaux.deja-commencee",
                    "Des travaux commencés ne s'annulent plus.");
        }
        return new FenetreDeTravaux(identifiant, annonce, annoncee, signature);
    }

    /** Vraie si la fenêtre compte parmi celles que le calcul de disponibilité exclut. */
    public boolean estExclueDuCalcul() {
        return !estAnnulee() && annonce.regime().exclueDuCalcul();
    }

    /** Vraie si la fenêtre, non annulée, n'est pas encore terminée à l'instant donné. */
    public boolean estAnnonceeA(Instant instant) {
        return !estAnnulee() && instant.isBefore(annonce.plage().fin());
    }
}
