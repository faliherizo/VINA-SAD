package ca.vinaitsolution.telesoin.domain.communication;

/**
 * Port d'émission des jetons d'accès au serveur média.
 *
 * <p>Le jeton n'est émis qu'<strong>après</strong> vérification du consentement et de
 * l'appartenance à l'établissement. Le serveur média n'a donc aucune décision d'autorisation à
 * prendre : un proche sans consentement n'obtient jamais de jeton, et le serveur média ne connaît
 * rien du domaine clinique.
 *
 * <p>C'est ce partage qui permet d'employer un serveur média du commerce sans lui confier la moindre
 * règle de confidentialité — il ne voit qu'un nom de salle opaque et un identifiant de participant.
 */
public interface EmetteurJetonMedia {

    /**
     * Émet un jeton pour un participant d'un appel.
     *
     * @param session appel auquel le jeton donne accès
     * @param participant identifiant du participant
     * @param peutPublier autorisation de publier son propre flux audio et vidéo
     */
    JetonAccesMedia emettre(SessionAppel session, String participant, boolean peutPublier);

    /**
     * Émet un jeton pour une salle nommée hors d'une session avec un usager : l'appel lancé depuis un fil d'échanges
     * entre intervenants (ADR-0182). Mêmes garanties : durée courte, une seule salle, aucun enregistrement; le nom de
     * salle est opaque.
     *
     * @param nomDeSalle salle à laquelle le jeton donne accès
     * @param participant identifiant du participant
     * @param peutPublier autorisation de publier son propre flux audio et vidéo
     */
    JetonAccesMedia emettrePourLaSalle(String nomDeSalle, String participant, boolean peutPublier);
}
