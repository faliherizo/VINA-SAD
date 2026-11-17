package ca.vinaitsolution.telesoin.domain.communication;

import java.util.Set;

/**
 * États d'une session d'appel.
 *
 * <p>« Manqué » est distinct de « terminé », et la distinction porte une information clinique : un
 * usager qui ne répond pas trois fois de suite n'est pas un usager dont les appels se sont bien
 * déroulés trois fois. Les confondre effacerait précisément le signal qu'on cherche.
 */
public enum EtatAppel {

    /** L'appel est ouvert, on attend les participants. */
    OUVERT("Ouvert"),

    /** Au moins deux participants sont connectés. */
    EN_COURS("En cours"),

    /** L'appel s'est déroulé et a été raccroché. */
    TERMINE("Terminé"),

    /** Personne n'a rejoint : l'appel s'est éteint faute de réponse. */
    MANQUE("Manqué"),

    /** L'appel a été annulé avant d'aboutir. */
    ANNULE("Annulé");

    private final String libelle;

    EtatAppel(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estTerminal() {
        return this == TERMINE || this == MANQUE || this == ANNULE;
    }

    /** Transitions autorisées — toute autre est refusée par l'agrégat. */
    public boolean peutAllerVers(EtatAppel cible) {
        return switch (this) {
            case OUVERT -> Set.of(EN_COURS, MANQUE, ANNULE).contains(cible);
            case EN_COURS -> Set.of(TERMINE).contains(cible);
            case TERMINE, MANQUE, ANNULE -> false;
        };
    }
}
