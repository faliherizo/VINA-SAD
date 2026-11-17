package ca.vinaitsolution.telesoin.domain.communication;

/**
 * Politique d'enregistrement des appels.
 *
 * <p><strong>Une seule valeur possible.</strong> L'énumération existe pour rendre la garantie
 * explicite dans le modèle plutôt qu'implicite dans l'absence de code : un lecteur voit que la
 * question a été tranchée, et un test d'architecture vérifie qu'aucune autre valeur n'apparaît.
 *
 * <p>La décision tient en une phrase : <em>enregistrer un appel clinique crée une catégorie de
 * donnée sensible qui n'existait pas</em>. Un enregistrement se conserve, se copie, s'exfiltre et
 * se réquisitionne ; il change la nature de ce que l'usager accepte quand il accepte un appel. Le
 * projet pilote n'en a aucun besoin : ce qui doit rester au dossier, c'est la note d'intervention
 * que l'intervenant rédige, pas la voix de l'usager.
 *
 * <p>La garantie est doublée au déploiement : le composant d'enregistrement du serveur média n'est
 * pas déployé, et le jeton d'accès n'accorde jamais l'autorisation correspondante. Elle est donc
 * <strong>structurelle</strong>, non désactivable par un réglage.
 */
public enum PolitiqueEnregistrement {

    /** Aucun appel n'est jamais enregistré. */
    JAMAIS
}
