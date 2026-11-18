package ca.vinaitsolution.telesoin.domain.interpretation;

/**
 * Port du rédacteur d'aide à l'interprétation.
 *
 * <p>Une seule opération, et une signature volontairement étroite : le rédacteur reçoit des données
 * déjà bornées et déjà dépouillées de tout identifiant direct, et rend un contenu libre. Il ne
 * choisit ni l'usager, ni la fenêtre, ni le nombre de sources déclarées — ces éléments sont posés
 * par le domaine à l'assemblage ({@link SyntheseClinique#produire}).
 *
 * <p>Deux implémentations coexistent, et c'est la raison d'être du port : un modèle de langage
 * distant, et un jeu de règles local qui ne sort du parc informatique aucune donnée de santé. Le
 * choix est une donnée de configuration ; aucun code métier ne le connaît. Les mêmes essais de
 * contrat s'exécutent contre les deux, ce qui garantit qu'un établissement qui refuse l'appel
 * externe obtient une aide de même forme, et non un écran vide.
 */
public interface InterpreteClinique {

    /**
     * Rédige une lecture des données fournies.
     *
     * @throws InterpretationIndisponible si le rédacteur ne peut pas répondre — panne, quota,
     *                                    refus du modèle, réponse non conforme au contrat.
     */
    SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees);

    /**
     * Désignation du rédacteur, affichée à l'écran et conservée dans la synthèse.
     *
     * <p>Elle nomme le modèle et sa version, ou le jeu de règles : « la plateforme » ne serait pas
     * une signature, et empêcherait de rejuger après coup une série de lectures produites par une
     * version donnée.
     */
    String signature();

    /**
     * Ce rédacteur fait-il sortir des données du parc informatique de l'établissement ?
     *
     * <p>Déclaré par le rédacteur lui-même, et non déduit de la configuration : c'est lui qui sait
     * ce qu'il fait de ce qu'il reçoit. Le consentement de l'usager s'évalue contre cette
     * déclaration ({@link ConsentementALAideAutomatisee#autorise(boolean)}), de sorte qu'ajouter un
     * jour un rédacteur hébergé chez un tiers ne puisse pas contourner en silence un refus déjà
     * exprimé.
     */
    boolean transmetHorsDuParc();

    /**
     * Ce rédacteur est-il un modèle appris, plutôt qu'un jeu de règles déclarées ?
     *
     * <p>Distinct de {@link #transmetHorsDuParc()} : un modèle hébergé dans l'établissement reste un
     * système d'intelligence artificielle. C'est cette déclaration, et elle seule, qui soumet la
     * rédaction à l'autorisation écrite de l'organisme (Contrat 10.26, ADR-0020) — déclarée par le
     * rédacteur pour la même raison que sa sortie du parc : un nouveau moteur ne peut pas s'y
     * soustraire par la configuration.
     */
    boolean estFondeSurUnModele();
}
