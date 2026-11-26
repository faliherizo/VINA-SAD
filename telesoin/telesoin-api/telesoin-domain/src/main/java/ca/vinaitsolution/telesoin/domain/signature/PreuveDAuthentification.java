package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Ce que Télésoin atteste de l'authentification d'une personne au moment d'ouvrir sa signature personnelle (ADR-0126) :
 * l'instant de sa dernière preuve d'identité ({@code auth_time}) et les méthodes réellement franchies ({@code amr},
 * RFC 8176 : {@code pwd} pour le mot de passe, {@code otp} pour le code temporel du second facteur). Rien n'est
 * déduit : une méthode que la session n'a pas constatée n'y figure pas.
 */
public record PreuveDAuthentification(Instant authentifieeA, Set<String> methodes) {

    private static final Pattern METHODE = Pattern.compile("[a-z]{2,10}");

    public PreuveDAuthentification {
        Objects.requireNonNull(authentifieeA, "authentifieeA");
        methodes = Set.copyOf(Objects.requireNonNullElse(methodes, Set.of()));
        if (methodes.stream().anyMatch(methode -> !METHODE.matcher(methode).matches())) {
            throw new RegleMetierViolee("refus.domaine.signature.methode-invalide",
                    "Méthode d'authentification invalide (RFC 8176).");
        }
    }

    /** Les méthodes, triées : la même preuve s'écrit toujours de la même façon. */
    public String methodesEnTexte() {
        return String.join(" ", new TreeSet<>(methodes));
    }

    /** La preuve écrite par {@link #methodesEnTexte()}. */
    public static PreuveDAuthentification lue(Instant authentifieeA, String methodes) {
        return new PreuveDAuthentification(authentifieeA, methodes == null || methodes.isBlank() ? Set.of()
                : Set.of(methodes.trim().split(" +")));
    }
}
