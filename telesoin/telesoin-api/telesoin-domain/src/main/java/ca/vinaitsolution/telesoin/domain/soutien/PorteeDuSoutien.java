package ca.vinaitsolution.telesoin.domain.soutien;

/**
 * Ce qu'un accès de soutien permet de lire (Devis 16.7, ADR-0037) — liste fermée et courte.
 *
 * <p>Chaque portée désigne une lecture codée : en ajouter une n'ouvrirait rien tant qu'aucun cas
 * d'utilisation ne l'exerce. Aucune ne donne accès à un renseignement de santé : le soutien de la
 * plateforme n'en lit pas, même sur autorisation (ADR-0037, options écartées).
 */
public enum PorteeDuSoutien {

    CONFIGURATION("Lecture des paramètres en vigueur de l'établissement"),
    JOURNAL("Lecture du journal d'utilisation de l'établissement, sans l'usager concerné");

    private final String libelle;

    PorteeDuSoutien(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
