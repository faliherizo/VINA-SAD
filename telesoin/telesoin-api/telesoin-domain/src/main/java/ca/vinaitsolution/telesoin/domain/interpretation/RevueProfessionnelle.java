package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Statut donné à une synthèse par la personne soignante qui l'a lue.
 *
 * <p>Rien de ce que produit l'aide à l'interprétation n'entre dans le dossier sans passer par ici :
 * c'est le point où une lecture automatique devient — ou ne devient pas — un élément clinique. La
 * revue nomme son auteur et son heure, comme toute note d'intervention.
 */
public record RevueProfessionnelle(String auteur, Statut statut, String commentaire, Instant faiteA) {

    public RevueProfessionnelle {
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.revue-toujours-signee",
                    "Une revue est toujours signée.");
        }
        if (statut == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.statut-revue-obligatoire",
                    "Le statut de la revue est obligatoire.");
        }
        if (faiteA == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.horodatage-revue-obligatoire",
                    "L'horodatage de la revue est obligatoire.");
        }
        if (statut.exigeUnMotif() && (commentaire == null || commentaire.isBlank())) {
            throw new RegleMetierViolee("refus.domaine.interpretation.corriger-ecarter-synthese-demande-dire-pourquoi-sans",
                    "Corriger ou écarter une synthèse demande de dire pourquoi : sans motif, la "
                            + "correction est invisible pour la personne suivante, et l'erreur du "
                            + "rédacteur ne peut être ni comprise ni corrigée.");
        }
        commentaire = commentaire == null || commentaire.isBlank() ? null : commentaire.strip();
    }

    public enum Statut {
        /** La lecture est conforme à ce que la personne soignante constate. */
        VALIDEE(false),
        /** La lecture est retenue, mais amendée : le commentaire fait foi. */
        CORRIGEE(true),
        /** La lecture est écartée : elle demeure tracée, sans valeur clinique. */
        ECARTEE(true);

        private final boolean exigeUnMotif;

        Statut(boolean exigeUnMotif) {
            this.exigeUnMotif = exigeUnMotif;
        }

        public boolean exigeUnMotif() {
            return exigeUnMotif;
        }
    }
}
