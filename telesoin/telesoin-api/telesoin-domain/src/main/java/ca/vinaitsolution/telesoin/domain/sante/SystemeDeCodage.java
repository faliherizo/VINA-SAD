package ca.vinaitsolution.telesoin.domain.sante;

/**
 * Terminologies admises pour coder un problème de santé.
 *
 * <p>Le codage est facultatif (décision d'architecture AD-33) : aucun serveur de terminologie n'est
 * disponible dans le périmètre du projet, et exiger un code ferait saisir un « code le plus proche » —
 * pire qu'aucun code, parce qu'il a l'apparence de la précision.
 */
public enum SystemeDeCodage {
    CIM_10("CIM-10", "Classification internationale des maladies, 10ᵉ révision"),
    SNOMED_CT("SNOMED CT", "Systematized Nomenclature of Medicine — Clinical Terms");

    private final String libelle;
    private final String description;

    SystemeDeCodage(String libelle, String description) {
        this.libelle = libelle;
        this.description = description;
    }

    public String libelle() {
        return libelle;
    }

    public String description() {
        return description;
    }
}
