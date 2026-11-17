package ca.vinaitsolution.telesoin.application.plateforme;

/** RG-103-6 — un module déclaré n'a pas de libellé traduit : défaut de déploiement. */
public class LibelleManquant extends RuntimeException {
    public LibelleManquant(String cleModule, String cleLibelle) {
        super("Le module « %s » n'a aucune traduction pour « %s ».".formatted(cleModule, cleLibelle));
    }
}
