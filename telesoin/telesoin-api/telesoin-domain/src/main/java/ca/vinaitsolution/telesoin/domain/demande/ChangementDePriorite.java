package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Une ligne de l'historique des priorités d'une inscription en liste d'attente (critère 2.5),
 * immuable, conservée en ajout seul. La première, celle de l'inscription, n'a pas de priorité
 * antérieure ni de motif; chaque changement suivant exige le sien.
 */
public record ChangementDePriorite(UUID identifiant, IdentifiantValeur avant, IdentifiantValeur apres, String auteur,
                                   Instant survenuA, String motif) {

    /** Qui change la priorité, quand, sous quel identifiant de ligne. */
    public record Auteur(UUID ligne, String par, Instant le) {
    }

    public ChangementDePriorite {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(apres, "apres");
        Objects.requireNonNull(survenuA, "survenuA");
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.demande.changement-priorite-imputable",
                    "Un changement de priorité est imputable.");
        }
        motif = motif == null || motif.isBlank() ? null : motif.strip();
        if (avant != null && motif == null) {
            throw new RegleMetierViolee("refus.domaine.demande.changement-priorite-liste-attente-exige-motif",
                    "Un changement de priorité en liste d'attente exige un motif.");
        }
        if (motif != null && motif.length() > EvenementDeDemande.MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.demande.motif-tient-caracteres",
                    "Un motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(EvenementDeDemande.MOTIF_MAXIMAL)));
        }
    }

    public boolean estLInscription() {
        return avant == null;
    }
}
