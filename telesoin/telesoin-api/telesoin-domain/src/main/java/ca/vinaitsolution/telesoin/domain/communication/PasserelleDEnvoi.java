package ca.vinaitsolution.telesoin.domain.communication;

/**
 * Port d'envoi vers un canal externe — section 10.6 de l'avis.
 *
 * <p>Ce qui manquait n'était ni la règle ni la trace : {@link CanalCommunication} déclare depuis
 * l'origine ce que chaque canal peut porter, et {@link EnvoiNotification} refuse à la construction
 * un contenu clinique sur un canal externe. Ce qui manquait était <strong>le fil</strong> — rien
 * n'émettait réellement. Les notifications étaient modélisées et journalisées comme si elles
 * partaient.
 *
 * <p>Une passerelle ne décide de rien. Elle ne choisit pas le destinataire, ne rédige pas le
 * message, ne juge pas de son contenu : tout cela est tranché en amont, par le domaine et par la
 * couche application. Elle transporte, et elle dit si le transport a abouti.
 */
public interface PasserelleDEnvoi {

    /**
     * Canal servi par cette passerelle.
     *
     * <p>Déclaré par elle, non déduit de la configuration — même principe que pour l'assistant et
     * le rédacteur clinique. C'est ce qui permet de vérifier, avant tout envoi, que la passerelle
     * configurée sert bien le canal qu'on croit lui confier.
     */
    CanalCommunication canal();

    /**
     * Transporte la notification.
     *
     * <p>Rend le résultat plutôt que de lever : un envoi qui échoue n'est pas une faute de
     * l'appelant, et il ne doit pas interrompre la série. Sur quatre cents usagers notifiés à huit
     * heures du matin, une adresse invalide ne peut pas empêcher les trois cent quatre-vingt-dix-neuf
     * autres de partir.
     */
    ResultatEnvoi envoyer(EnvoiNotification envoi);

    /**
     * La passerelle est-elle en mesure d'émettre ?
     *
     * <p>Interrogée avant la série, pour que l'absence de configuration se dise une fois plutôt que
     * de produire quatre cents échecs identiques dans le journal.
     */
    boolean estDisponible();

    /** Ce qu'un transport a donné : abouti, ou non — et pourquoi. */
    record ResultatEnvoi(boolean remis, String motifDEchec) {

        /** Nommée « aboutit » et non « remis » : l'accesseur du champ porte déjà ce nom. */
        public static ResultatEnvoi aboutit() {
            return new ResultatEnvoi(true, null);
        }

        /**
         * Échec.
         *
         * <p>Le motif est conservé au journal, jamais montré à l'usager : « adresse rejetée par le
         * serveur de courriel » se dit à l'exploitation, pas à une personne de quatre-vingts ans
         * qui n'y peut rien.
         */
        public static ResultatEnvoi echoue(String motif) {
            return new ResultatEnvoi(false, motif == null || motif.isBlank() ? "cause inconnue" : motif);
        }
    }
}
