package ca.vinaitsolution.telesoin.domain.assistance;

/**
 * Guide d'usage de l'application — port du domaine.
 *
 * <p>Distinct de {@link AssistantConversationnel}, et délibérément : les deux n'ont ni le même
 * lecteur, ni la même matière, ni le même risque. L'assistant du domicile lit un <em>dossier</em> et
 * répond à une personne suivie ; ce guide-ci lit un <em>mode d'emploi</em> et répond à qui se sert
 * de l'outil. Les réunir sous une seule interface aurait fait circuler du dossier là où il n'a rien
 * à faire, pour économiser une abstraction.
 *
 * <p>C'est cette séparation qui permet d'ouvrir ce guide à l'équipe soignante, à qui l'assistant du
 * domicile reste fermé.
 */
public interface GuideDeLApplication {

    ReponseDUsage repondre(QuestionDUsage question);

    /** Ce qui s'affiche sous la réponse : qui a répondu, et si quelque chose est sorti du parc. */
    String signature();

    /** Des données quittent-elles l'infrastructure de l'établissement ? */
    boolean transmetHorsDuParc();

    /** Un modèle appris plutôt que des règles déclarées : soumis à l'autorisation de l'organisme (ADR-0020). */
    boolean estFondeSurUnModele();
}
