package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

/**
 * Raisons, limitativement énumérées, pour lesquelles un traitement lit ou écrit hors du cloisonnement par
 * établissement de la base (critère 13.9, ADR-0090).
 *
 * <p>La sécurité au niveau des lignes refuse tout ce qui n'est pas de l'établissement courant; un traitement
 * qui n'a pas d'établissement courant, ou qui en parcourt plusieurs, doit donc le dire. Il le dit par l'un de ces
 * motifs, jamais par une valeur libre : l'inventaire des contournements est cette énumération, et chacun est
 * consigné au journal technique quand il s'ouvre.
 */
public enum MotifDeContournement {

    /**
     * Migrations du schéma (Liquibase) : connexion du propriétaire des tables, que la sécurité au niveau des
     * lignes ne vise pas. Seul motif qui rend les droits du propriétaire.
     */
    MIGRATION("migration", true),

    /** Amorçage du premier compte d'exploitation d'une base neuve, avant toute session. */
    AMORCAGE("amorcage", false),

    /**
     * Ouverture de session (mot de passe, second facteur, fédération) : l'identifiant de connexion désigne un
     * compte avant que son établissement soit connu.
     */
    AUTHENTIFICATION("authentification", false),

    /**
     * Accusé de réception de fin de contrat, sans session : l'établissement est clôturé et n'en ouvre plus; le cas
     * d'utilisation exige l'empreinte de l'archive remise.
     */
    FIN_DE_CONTRAT("fin-de-contrat", false),

    /**
     * Exploitation de la plateforme (super-administration) : registre des établissements, premier compte
     * d'administration, destruction de fin de contrat. Rôle sans accès aux données de santé (ADR-0003). Aussi
     * l'écriture des demandes de soutien que la supervision ouvre, communes à la plateforme (ADR-0105).
     */
    EXPLOITATION("exploitation", false),

    /**
     * Tâches planifiées qui parcourent tous les établissements (échéances, rappels, épurations, invitations,
     * interfaces) : chaque cas d'utilisation appelé pour un établissement s'y restreint de nouveau.
     */
    ORDONNANCEUR("ordonnanceur", false),

    /**
     * Trame d'un appareil qu'aucun appairage ne rattache à un établissement : archivée sous le code {@code INCONNU},
     * puis relue par la détection des événements de sécurité, qui la rapproche du dernier appairage de l'appareil.
     */
    APPAREIL_INCONNU("appareil-inconnu", false),

    /**
     * Vérification qu'un identifiant unique sur toute la plateforme — identifiant de connexion, appareil apparié —
     * n'est pas déjà pris dans un autre établissement. La lecture ne rend qu'un booléen, ou les seuls codes de protocole
     * et de questionnaire possédés ailleurs (export et destruction, ADR-0229), jamais une ligne.
     */
    VERIFICATION_D_UNICITE("verification-d-unicite", false),

    /**
     * Événement signé d'un fournisseur de signature (ADR-0126) : il ne nomme qu'une enveloppe; l'établissement de la
     * signature personnelle qu'elle désigne n'est connu qu'après l'avoir retrouvée. Seuls l'état de cette signature et
     * le journal des événements sont écrits.
     */
    FOURNISSEUR_DE_SIGNATURE("fournisseur-de-signature", false);

    private final String valeur;
    private final boolean droitsDuProprietaire;

    MotifDeContournement(String valeur, boolean droitsDuProprietaire) {
        this.valeur = valeur;
        this.droitsDuProprietaire = droitsDuProprietaire;
    }

    /** Valeur posée dans la variable de session {@code telesoin.contournement}, lue par les politiques. */
    public String valeur() {
        return valeur;
    }

    /** Vrai si le traitement garde le rôle propriétaire du schéma au lieu d'endosser le rôle applicatif. */
    public boolean droitsDuProprietaire() {
        return droitsDuProprietaire;
    }

    /**
     * Vrai si ce contournement l'emporte sur l'identité authentifiée du fil (US-609-g, ADR-0229) :
     * <ul>
     *   <li>{@link #APPAREIL_INCONNU} : la passerelle qui dépose la trame est authentifiée sous son établissement, mais
     *       la trame d'un appareil qu'aucun appairage ne rattache s'archive sous le code {@code INCONNU}, qu'aucun
     *       établissement ne peut écrire. Sans cette préséance, la base refusait l'archivage, et la trame refusée — ce
     *       qu'il faut pouvoir consulter — était perdue avec une erreur 500;</li>
     *   <li>{@link #VERIFICATION_D_UNICITE} : la vérification est demandée par une personne authentifiée (un
     *       administrateur qui crée un compte, qui exporte); sous son seul établissement, elle ne verrait jamais ce
     *       qu'elle doit vérifier ailleurs. Sur PostgreSQL, des fonctions du propriétaire hors RLS tenaient ce rôle pour
     *       les codes (133); la Security Policy de SQL Server vise aussi le propriétaire.</li>
     * </ul>
     * Les autres motifs, ouverts plus haut sur le fil, cèdent à l'identité.
     */
    public boolean prevautSurLIdentite() {
        return this == APPAREIL_INCONNU || this == VERIFICATION_D_UNICITE;
    }
}
