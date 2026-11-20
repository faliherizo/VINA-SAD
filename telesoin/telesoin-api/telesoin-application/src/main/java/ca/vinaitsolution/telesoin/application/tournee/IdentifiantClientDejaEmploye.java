package ca.vinaitsolution.telesoin.application.tournee;

/**
 * Un identifiant client déjà reçu revient avec une autre saisie (ADR-0050) : l'appareil a réemployé un
 * identifiant, et rejouer l'une pour l'autre perdrait silencieusement la seconde. Le lot est refusé entier
 * (409), avant qu'aucune saisie n'y soit rejouée.
 */
public class IdentifiantClientDejaEmploye extends RuntimeException {

    public IdentifiantClientDejaEmploye(String message) {
        super(message);
    }
}
