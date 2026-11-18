package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;

/**
 * À quel titre une personne figure parmi les correspondants d'un usager.
 *
 * <p>Le titre est affiché, et ce n'est pas décoratif : avant de lancer un appel, l'usager doit
 * savoir s'il s'adresse à son équipe de soins ou à son fils. Une liste de noms sans qualité conduit
 * à appeler la mauvaise personne — et, pour un usager âgé, à renoncer.
 */
public enum RoleCorrespondant {

    USAGER("Usager suivi"),
    EQUIPE_DE_SOINS("Équipe de soins"),
    PROCHE_AIDANT("Proche aidant"),
    MILIEU_DE_VIE("Personnel du milieu de vie");

    private final String libelle;

    RoleCorrespondant(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /**
     * Titre d'un tiers consenti, lu sur l'attribut {@link Consentement#TITRE_DU_CORRESPONDANT} de son
     * type de bénéficiaire — jamais sur le code de la valeur : un type créé par l'établissement est
     * titré comme il l'a déclaré.
     *
     * <p>Seul « milieu de vie » est un titre explicite; tout le reste, attribut absent compris, désigne
     * une personne de l'entourage. Présenter un inconnu comme personnel d'un milieu de vie prêterait
     * à l'établissement un lien institutionnel qu'il n'a pas déclaré.
     */
    public static RoleCorrespondant duTypeDeBeneficiaire(ValeurDeReferentiel type) {
        return type.attribut(Consentement.TITRE_DU_CORRESPONDANT)
                .filter(Consentement.TITRE_MILIEU_DE_VIE::equals)
                .map(titre -> MILIEU_DE_VIE)
                .orElse(PROCHE_AIDANT);
    }
}
