package ca.vinaitsolution.telesoin.domain.debit;

import java.time.Duration;

/**
 * Verdict d'une requête au regard du quota de son client : acceptée ou non, ce qu'il reste dans la
 * fenêtre et dans combien de temps elle se renouvelle.
 *
 * <p>Ce sont exactement les valeurs que l'API rend au client dans ses en-têtes : un client qui règle
 * son débit sur elles ne rencontre jamais de refus.
 */
public record Consommation(boolean acceptee, int limite, long restant, Duration reinitialisation) {

    /**
     * Secondes avant la fenêtre suivante, arrondies au-dessus et jamais nulles : « réessayez dans
     * 0 seconde » inviterait à réessayer tout de suite, dans la fenêtre qui vient de refuser.
     */
    public long secondesAvantReinitialisation() {
        long secondes = reinitialisation.getSeconds() + (reinitialisation.getNano() > 0 ? 1 : 0);
        return Math.max(1, secondes);
    }
}
