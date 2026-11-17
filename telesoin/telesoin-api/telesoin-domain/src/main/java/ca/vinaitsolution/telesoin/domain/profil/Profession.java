package ca.vinaitsolution.telesoin.domain.profil;

/**
 * Métier de la personne, tel qu'il est présenté à l'usager.
 *
 * <p>À ne pas confondre avec le rôle d'habilitation : {@code ROLE_TS_INTERVENANT} dit ce qu'une
 * personne a le droit de faire, la profession dit <strong>qui elle est</strong>. Un usager n'appelle
 * pas « un intervenant clinique » : il appelle son infirmière, ou son médecin. Confondre les deux
 * obligerait à créer une habilitation par métier, et à redéployer la sécurité chaque fois qu'un
 * nouveau métier rejoint l'équipe.
 *
 * <p>La liste reste courte et se termine par « autre » : énumérer les quarante professions de la
 * santé donnerait un formulaire que personne ne remplit correctement, et le libellé libre du profil
 * précise ce qu'il faut.
 */
public enum Profession {

    INFIRMIERE("Infirmière ou infirmier"),
    MEDECIN("Médecin"),
    INHALOTHERAPEUTE("Inhalothérapeute"),
    TRAVAILLEUR_SOCIAL("Travailleuse ou travailleur social"),
    NUTRITIONNISTE("Nutritionniste"),
    PHYSIOTHERAPEUTE("Physiothérapeute"),
    PHARMACIEN("Pharmacienne ou pharmacien"),
    PREPOSE("Préposé aux bénéficiaires"),
    ADMINISTRATIF("Personnel administratif"),
    PROCHE_AIDANT("Proche aidant"),
    USAGER("Usager suivi"),
    AUTRE("Autre");

    private final String libelle;

    Profession(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /**
     * Cette profession donne-t-elle accès au dossier clinique ?
     *
     * <p>Renseignement d'affichage seulement : l'accès est décidé par les habilitations et les
     * consentements, jamais par la profession déclarée. Une profession qui commanderait un droit
     * ferait d'un champ de profil un mécanisme de sécurité — modifiable par son titulaire.
     */
    public boolean estSoignante() {
        return this == INFIRMIERE || this == MEDECIN || this == INHALOTHERAPEUTE
                || this == PHYSIOTHERAPEUTE || this == NUTRITIONNISTE || this == PHARMACIEN;
    }
}
