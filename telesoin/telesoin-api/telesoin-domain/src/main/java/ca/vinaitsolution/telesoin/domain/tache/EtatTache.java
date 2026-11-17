package ca.vinaitsolution.telesoin.domain.tache;

/**
 * États d'une tâche de suivi.
 *
 * <p>Il n'existe pas d'état « supprimée » : une tâche qui n'a plus lieu d'être est
 * <strong>annulée avec un motif</strong>. Une tâche qui disparaît sans trace laisse l'équipe sans
 * moyen de savoir si le travail a été fait, écarté, ou simplement perdu.
 */
public enum EtatTache {
    A_FAIRE("À faire"),
    EN_COURS("En cours"),
    FAITE("Faite"),
    ANNULEE("Annulée");

    private final String libelle;

    EtatTache(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estTerminale() {
        return this == FAITE || this == ANNULEE;
    }
}
