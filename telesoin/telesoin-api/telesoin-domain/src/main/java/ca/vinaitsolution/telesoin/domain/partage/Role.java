package ca.vinaitsolution.telesoin.domain.partage;

/**
 * Rôles applicatifs du télésuivi. Le nommage reprend la convention du socle existant
 * ({@code ROLE_US_PILOTAGE} dans {@code usager-ng-app}).
 */
public enum Role {

    /** Tableau de bord, dossiers de ses usagers, traitement des alertes, documentation. */
    ROLE_TS_INTERVENANT,
    /** Inscription, activation, suspension et fermeture d'un suivi. */
    ROLE_TS_INSCRIPTION,
    /** Protocoles, questionnaires, seuils de référence, règles d'alerte, tables de référence. */
    ROLE_TS_PILOTAGE,
    /** Attribution, états et logistique des appareils. */
    ROLE_TS_PARC,
    /** Extraction des jeux de données d'évaluation. */
    ROLE_TS_EXTRACTION,
    /** Personnel de ressource intermédiaire ou de résidence privée pour aînés — saisie assistée. */
    ROLE_TS_MILIEU_VIE,
    /**
     * Personne d'un partenaire ou prestataire du réseau (EÉSAD, RPA, RI, RTF, autre fournisseur
     * autorisé — critères 8.2 et 8.3, ADR-0047). Son compte, rattaché à un partenaire du répertoire, n'ouvre
     * que le portail partenaire : les demandes qui lui sont orientées et les mandats qui lui sont confiés,
     * tant que l'usager admet le partage avec les partenaires. Aucun dossier, aucune liste d'usagers.
     */
    ROLE_TS_PARTENAIRE,
    /** Proche aidant — portée définie par le consentement de l'usager. */
    ROLE_TS_PROCHE,
    /**
     * Usager suivi, dans son propre espace. Il ne voit que son dossier, ne consulte aucune alerte
     * et ne peut modifier ni protocole ni seuil : son rôle donne accès à la saisie de ses mesures,
     * à ses questionnaires et à son contenu éducatif, rien de plus.
     */
    ROLE_TS_USAGER,
    /**
     * Administration des comptes de son établissement — et de son établissement seulement.
     *
     * <p>Distinct du pilotage clinique : ouvrir un accès au dossier de quatre cents personnes n'est
     * pas un acte clinique, et confondre les deux donnerait à qui règle les protocoles le pouvoir
     * de créer des comptes. Ce rôle ne donne accès à aucune donnée de santé.
     */
    ROLE_TS_ADMINISTRATION,

    /**
     * Administration de la plateforme elle-même : le registre des établissements.
     *
     * <p>C'est le seul rôle qui <strong>traverse les établissements</strong>, et il ne le fait que
     * pour deux gestes : inscrire un établissement au registre, et lui ouvrir son premier compte
     * d'administration. Tout le reste lui est fermé.
     *
     * <p>Il ne donne accès à <strong>aucune donnée de santé</strong>, et cela ne tient pas à une
     * exception écrite quelque part : les cas d'utilisation cliniques exigent des rôles cliniques,
     * qu'il ne porte pas. Un porteur de ce rôle qui appellerait le dossier d'un usager serait
     * refusé par la même règle que n'importe qui d'autre — il n'y a rien à contourner, parce qu'il
     * n'y a rien à accorder.
     *
     * <p>Il ne peut pas non plus se donner de rôle clinique : ouvrir un compte de soignant relève
     * de l'établissement concerné, jamais de l'exploitant de la plateforme.
     */
    ROLE_TS_SUPER_ADMIN;

    /**
     * Ce rôle occupe-t-il une licence d'intervenant ?
     *
     * <p>La section 12 exige de connaître « le nombre de licences d'intervenants » en temps réel.
     * La question n'a de réponse que si l'on dit ce qu'est une licence, et cette décision est
     * métier, non technique : elle vit donc ici, à côté des rôles, plutôt que dans une requête.
     *
     * <p>Une licence est un <strong>accès professionnel accordé par l'établissement</strong>. Trois
     * catégories n'en consomment donc pas, et pour trois raisons différentes :
     *
     * <ul>
     *   <li>l'<strong>usager</strong> — facturer l'accès d'une personne à son propre dossier serait
     *       lui faire payer d'être suivie ;</li>
     *   <li>le <strong>proche aidant</strong> — son accès est donné par l'usager, pas par
     *       l'établissement, et il est révocable par lui seul ;</li>
     *   <li>le <strong>super-administrateur</strong> — il appartient à l'exploitant de la
     *       plateforme, non à l'établissement, et ne voit aucune donnée de santé.</li>
     * </ul>
     *
     * <p>Le personnel de milieu de vie en consomme une, lui : il ne fait pas partie de
     * l'établissement, mais son accès lui est bien ouvert par celui-ci, qui en répond.
     */
    public boolean consommeUneLicenceDIntervenant() {
        return this != ROLE_TS_USAGER && this != ROLE_TS_PROCHE && this != ROLE_TS_SUPER_ADMIN;
    }

    /**
     * Ce rôle ne s'accorde-t-il qu'à l'activation d'une invitation à usage unique (ADR-0244, US-641) ?
     *
     * <p>Le compte d'un usager n'a de sens que rattaché à sa fiche : le domaine le reconnaît comme titulaire du dossier
     * par l'UUID de celle-ci, non par son identifiant de connexion ({@code AccesAuDossier}). L'écran des comptes ne
     * connaît pas la fiche; il ouvrirait un compte qui se connecte et n'atteint aucun dossier. Seule l'activation de
     * l'invitation, émise depuis le dossier, connaît les deux.
     *
     * <p>Le proche aidant n'est pas concerné : son identité est son compte lui-même, et le consentement de l'usager le
     * désigne par cet identifiant.
     */
    public boolean sObtientParInvitation() {
        return this == ROLE_TS_USAGER;
    }
}
