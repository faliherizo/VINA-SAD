package ca.vinaitsolution.telesoin.domain.communication.echanges;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * À qui va un message, et à quel message il répond (ADR-0182, l'{@code Adresse} d'Urgences-Santé).
 *
 * <p>Une réponse « à l'auteur seulement » qui partirait au fil entier ne se rattrape pas : la visibilité se décide
 * ici, une fois, et voyage avec le message; toutes les lectures — fil, non-lus, recherche, réactions, pièces — passent
 * par {@link Fil#dansLaPortee}.
 *
 * @param priveA le seul destinataire d'une réponse privée; vide : tout le fil
 * @param repondA le message auquel celui-ci répond; vide : aucun
 */
public record Adresse(Optional<String> priveA, Optional<UUID> repondA) {

    /** Au fil entier, en réponse à rien. */
    public static final Adresse PUBLIQUE = new Adresse(Optional.empty(), Optional.empty());

    public Adresse {
        priveA = Objects.requireNonNullElse(priveA, Optional.<String>empty()).map(String::strip)
                .filter(compte -> !compte.isEmpty());
        repondA = Objects.requireNonNullElse(repondA, Optional.empty());
    }

    /** Un message privé n'est lu que de son auteur et de son destinataire. */
    public boolean visiblePar(String lecteur, String auteur) {
        return priveA.isEmpty() || priveA.get().equals(lecteur) || auteur.equals(lecteur);
    }

    public boolean estPrivee() {
        return priveA.isPresent();
    }
}
