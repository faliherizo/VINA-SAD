package ca.vinaitsolution.telesoin.application.identite;

import java.time.Duration;
import java.util.Optional;

/** Fenêtre glissante de tentatives par clé — port de la limitation de débit (devis 18.14). */
@FunctionalInterface
public interface CompteurDeTentatives {

    /**
     * Compte une tentative sous cette clé.
     *
     * @return vide si la tentative est admise; sinon, l'attente avant que la fenêtre ne la permette
     */
    Optional<Duration> consommer(String cle, int maximum, Duration fenetre);
}
