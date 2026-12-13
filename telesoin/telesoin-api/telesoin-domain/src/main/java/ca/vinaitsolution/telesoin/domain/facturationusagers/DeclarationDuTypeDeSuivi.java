package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Le type de suivi déclaré d'un épisode (bordereau, items 11 et 12; US-630, ADR-0250), en ajout seul : chaque
 * changement ajoute une déclaration, et l'historique dit qui a classé l'épisode, quand, et pourquoi.
 *
 * <p>Le type se <strong>déduit</strong> de la durée prévue. Il ne s'impose autrement qu'avec un motif, et tout
 * changement d'une déclaration en exige un : c'est ce qui fait de la classification un fait vérifiable, non une
 * préférence de facturation.
 *
 * @param finPrevue fin prévue déclarée, ou {@code null} pour un type imposé sans durée
 * @param motif     motif d'un type imposé ou d'un changement, ou {@code null} pour une première déduction
 */
public record DeclarationDuTypeDeSuivi(UUID episode, IdentifiantEtablissement etablissement, TypeDeSuivi type,
                                       LocalDate finPrevue, String motif, String auteur, Instant decideeLe) {

    /** Longueur maximale d'un motif. */
    public static final int MOTIF_MAXIMUM = 500;

    public DeclarationDuTypeDeSuivi {
        if (episode == null || etablissement == null || type == null || auteur == null || auteur.isBlank()
                || decideeLe == null) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.declaration-complete",
                    "Une déclaration du type de suivi porte son épisode, son type, son auteur et sa date.");
        }
        motif = motif == null || motif.isBlank() ? null : motif.strip();
        if (motif != null && motif.length() > MOTIF_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.motif-trop-long",
                    "Un motif compte 500 caractères au plus.");
        }
    }

    /**
     * Déclare le type de l'épisode, à la suite de la déclaration précédente s'il y en a une.
     *
     * @throws RegleMetierViolee si la fin prévue précède le début, si ni fin ni type ne sont donnés, si le motif
     *                           exigé manque ou si rien ne change
     */
    public static DeclarationDuTypeDeSuivi declarer(EpisodeAClasser episode,
                                                    Optional<DeclarationDuTypeDeSuivi> precedente,
                                                    DemandeDeTypeDeSuivi demande, Geste geste) {
        LocalDate finPrevue = demande.finPrevue();
        if (finPrevue != null && !finPrevue.isAfter(episode.debut())) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.fin-prevue-suit-le-debut",
                    "La fin prévue du suivi suit son premier jour.");
        }
        TypeDeSuivi deduit = finPrevue == null ? null : TypeDeSuivi.deduit(episode.debut(), finPrevue);
        TypeDeSuivi retenu = demande.type() != null ? demande.type() : deduit;
        if (retenu == null) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.fin-prevue-ou-type",
                    "Déclarez la fin prévue du suivi, ou imposez son type avec un motif.");
        }
        DeclarationDuTypeDeSuivi declaration = new DeclarationDuTypeDeSuivi(episode.episode(),
                episode.etablissement(), retenu, finPrevue, demande.motif(), geste.par(), geste.le());
        boolean motivationExigee = precedente.isPresent() || retenu != deduit;
        if (motivationExigee && declaration.motif() == null) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.motif-exige",
                    "Un type imposé ou un changement de type se motive.");
        }
        if (precedente.filter(declaration::memeClassementQue).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.declaration-inchangee",
                    "Cette déclaration ne change ni le type ni la fin prévue du suivi.");
        }
        return declaration;
    }

    private boolean memeClassementQue(DeclarationDuTypeDeSuivi autre) {
        return type == autre.type && Objects.equals(finPrevue, autre.finPrevue);
    }
}
