package ca.vinaitsolution.telesoin.infrastructure.donnees;

import java.util.List;

/**
 * Une destruction que l'effaceur refuse de poursuivre, plutôt que d'effacer ce que son bilan n'a pas vu ou de laisser
 * une partie du périmètre (FONC-S06, FONC-S07). Levée dans la transaction de l'effacement : rien n'est effacé ni
 * journalisé.
 */
public final class EffacementInterrompu extends IllegalStateException {

    private EffacementInterrompu(String message) {
        super(message);
    }

    /** La suppression n'a pas atteint le nombre de lignes dont le bilan a pris l'empreinte. */
    static EffacementInterrompu compteDifferent(String table, long attendues, long effacees) {
        return new EffacementInterrompu("Destruction interrompue : « " + table + " » comptait " + attendues
                + " ligne(s) au bilan, la suppression en a atteint " + effacees + ".");
    }

    /** Des tables qui se désignent mutuellement, sans lien déclaré à rompre pour les effacer l'une après l'autre. */
    static EffacementInterrompu cycleSansLienARompre(List<String> tables) {
        return new EffacementInterrompu("Destruction interrompue : les tables " + String.join(", ", tables)
                + " se désignent mutuellement, sans lien à rompre déclaré pour ce SGBD.");
    }

}
