package ca.vinaitsolution.telesoin.application.identite;

import java.time.Duration;

/**
 * Trop de tentatives d'authentification depuis cette adresse ou pour cet identifiant.
 *
 * <p>Le message ne dit pas laquelle des deux limites a joué : le dire indiquerait à qui pulvérise
 * des mots de passe s'il doit changer d'adresse ou de cible.
 */
public class TropDeTentatives extends RuntimeException {

    private final Duration attente;

    public TropDeTentatives(Duration attente) {
        super("Trop de tentatives. Patientez quelques minutes avant de réessayer.");
        this.attente = attente;
    }

    public Duration attente() {
        return attente;
    }
}
