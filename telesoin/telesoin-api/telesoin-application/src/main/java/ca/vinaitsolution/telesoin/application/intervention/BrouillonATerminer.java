package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un brouillon en cours de la personne connectée, tel que l'accueil le liste (US-573, maquette E01, Q-E01-1) :
 * de quoi le nommer et le rouvrir, jamais son contenu. Le texte d'une note ou les réponses d'un formulaire restent
 * dans le dossier de l'usager, où le brouillon se reprend.
 *
 * @param identifiant   le brouillon de note ou la saisie de formulaire
 * @param nature        note d'intervention ou formulaire clinique
 * @param usager        l'usager du dossier où le brouillon se reprend
 * @param nomDeLUsager  « Prénom Nom », pour qu'une liste ne montre pas des identifiants
 * @param libelle       le gabarit de la note ou le titre du formulaire; {@code null} pour une note libre
 * @param modifieA      dernier enregistrement
 */
public record BrouillonATerminer(UUID identifiant, Nature nature, IdentifiantUsager usager, String nomDeLUsager,
                                 String libelle, Instant modifieA) {

    /** Ce que le brouillon deviendra une fois terminé. */
    public enum Nature {
        NOTE,
        FORMULAIRE
    }

    public BrouillonATerminer {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(nature, "nature");
        Objects.requireNonNull(usager, "usager");
        Objects.requireNonNull(nomDeLUsager, "nomDeLUsager");
        Objects.requireNonNull(modifieA, "modifieA");
    }
}
