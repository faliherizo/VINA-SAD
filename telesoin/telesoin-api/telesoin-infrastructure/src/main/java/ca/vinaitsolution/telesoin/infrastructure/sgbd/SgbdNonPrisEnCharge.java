package ca.vinaitsolution.telesoin.infrastructure.sgbd;

/**
 * Un SGBD inconnu de l'API, ou une instruction qui n'a pas encore de version pour ce SGBD (ADR-0213).
 *
 * <p>Erreur de configuration ou de portage, jamais une donnée de l'utilisateur : elle arrête le démarrage, ou
 * l'opération du module pas encore porté, au lieu d'envoyer au SGBD une instruction qu'il comprendrait mal.
 */
public class SgbdNonPrisEnCharge extends IllegalStateException {

    private final String sgbd;

    public SgbdNonPrisEnCharge(String sgbd) {
        super("SGBD non pris en charge : « " + sgbd + " ».");
        this.sgbd = sgbd;
    }

    SgbdNonPrisEnCharge(Sgbd sgbd, String instruction) {
        super("Instruction « " + instruction + " » sans version pour " + sgbd.nomDuProduit() + ".");
        this.sgbd = sgbd.nomDeConfiguration();
    }

    /** Le SGBD en cause, tel qu'il a été nommé. */
    public String sgbd() {
        return sgbd;
    }
}
