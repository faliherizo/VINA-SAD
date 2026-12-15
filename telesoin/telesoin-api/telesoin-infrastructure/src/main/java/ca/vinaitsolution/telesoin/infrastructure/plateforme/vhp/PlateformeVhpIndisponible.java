package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

/** La plateforme VHP, ou son émetteur de jetons, n'a pas rendu ce qu'on lui demandait. Le message ne cite ni jeton ni secret. */
class PlateformeVhpIndisponible extends RuntimeException {

    PlateformeVhpIndisponible(String message) {
        super(message);
    }

    PlateformeVhpIndisponible(String message, Throwable cause) {
        super(message, cause);
    }
}
