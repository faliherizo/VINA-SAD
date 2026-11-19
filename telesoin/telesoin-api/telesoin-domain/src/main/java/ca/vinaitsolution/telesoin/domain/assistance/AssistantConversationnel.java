package ca.vinaitsolution.telesoin.domain.assistance;

/**
 * Port de l'assistant conversationnel — section 10.6 de l'avis.
 *
 * <p>Même forme que {@code InterpreteClinique}, et ce n'est pas une coïncidence : les deux font
 * intervenir un traitement automatisé sur le dossier d'une personne, et relèvent donc du même
 * consentement. Ce qui les distingue est à qui ils s'adressent — l'aide à l'interprétation écrit
 * pour une personne soignante qui relira, l'assistant répond directement à l'usagère, sans
 * relecture. C'est pourquoi son contrat est plus étroit : il ne peut rendre qu'une réponse sourcée
 * ou une orientation, jamais du texte libre.
 */
public interface AssistantConversationnel {

    /**
     * Répond à une question posée depuis le domicile.
     *
     * @throws AssistanceIndisponible si l'assistant ne peut pas répondre — panne, quota, refus du
     *                                modèle, réponse non conforme au contrat. L'écran dit alors que
     *                                le service manque ; il n'invente rien pour combler, et propose
     *                                d'écrire à l'équipe.
     */
    ReponseAssistant repondre(QuestionDuDomicile question);

    /** Désignation de l'assistant, affichée à côté de sa réponse : personne ne doit s'y tromper. */
    String signature();

    /**
     * Cet assistant fait-il sortir des données du parc informatique de l'établissement ?
     *
     * <p>Déclaré par l'assistant lui-même, comme pour le rédacteur clinique : c'est lui qui sait ce
     * qu'il fait de ce qu'il reçoit, et le consentement s'évalue contre cette déclaration. Ajouter
     * un jour un assistant hébergé chez un tiers ne peut donc pas contourner en silence un refus
     * déjà exprimé.
     */
    boolean transmetHorsDuParc();

    /**
     * Cet assistant est-il un modèle appris, plutôt qu'un jeu de règles déclarées ?
     *
     * <p>Déclaré par l'assistant, comme par le rédacteur clinique (ADR-0020) : c'est ce qui soumet son
     * usage à l'autorisation écrite de l'organisme, et un nouvel assistant ne peut pas s'y soustraire par
     * la configuration.
     */
    boolean estFondeSurUnModele();
}
