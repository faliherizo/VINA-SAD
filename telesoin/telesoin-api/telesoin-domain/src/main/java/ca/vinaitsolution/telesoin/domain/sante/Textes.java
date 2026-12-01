package ca.vinaitsolution.telesoin.domain.sante;

import java.util.Optional;

/** Le texte saisi au suivi de la médication, sans blancs autour; absent s'il est vide. */
final class Textes {

    private Textes() {
    }

    static Optional<String> nettoye(Optional<String> saisie) {
        return (saisie == null ? Optional.<String>empty() : saisie).map(String::strip)
                .filter(texte -> !texte.isEmpty());
    }
}
