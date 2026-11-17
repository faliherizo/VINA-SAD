package ca.vinaitsolution.telesoin.domain.parc;

import java.util.Set;

/**
 * Cycle de vie d'un appareil, du stock à la sortie définitive (sections 9 et 11 de l'avis).
 *
 * <p>Les transitions sont explicites : un appareil ne passe pas du domicile d'un usager au stock sans
 * passer par la récupération puis la désinfection. C'est ce qui rend le cycle
 * « attribution → récupération → désinfection → réattribution » vérifiable plutôt que déclaratif, et
 * ce qui permet de compter les réattributions exigées à la section 12.
 */
public enum EtatAppareil {

    EN_STOCK("En stock — disponible en réserve"),
    ATTRIBUE("Attribué à un usager, livraison en cours"),
    ACTIF("Actif au domicile de l'usager"),
    EN_DEFAUT("Défaut signalé"),
    EN_REPARATION("En réparation"),
    PERDU("Perdu"),
    EN_RECUPERATION("Récupération demandée"),
    EN_DESINFECTION("En désinfection"),
    RETIRE("Retiré définitivement du parc");

    private final String libelle;

    EtatAppareil(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean peutAllerVers(EtatAppareil cible) {
        return switch (this) {
            case EN_STOCK -> Set.of(ATTRIBUE, EN_DEFAUT, RETIRE).contains(cible);
            case ATTRIBUE -> Set.of(ACTIF, EN_STOCK, EN_DEFAUT, PERDU).contains(cible);
            case ACTIF -> Set.of(EN_DEFAUT, EN_RECUPERATION, PERDU).contains(cible);
            case EN_DEFAUT -> Set.of(EN_REPARATION, EN_RECUPERATION, RETIRE).contains(cible);
            case EN_REPARATION -> Set.of(EN_DESINFECTION, RETIRE).contains(cible);
            case EN_RECUPERATION -> Set.of(EN_DESINFECTION, PERDU).contains(cible);
            // La désinfection est le seul chemin de retour vers le stock : un appareil ne
            // revient jamais directement du domicile d'un usager à la réserve.
            case EN_DESINFECTION -> Set.of(EN_STOCK, RETIRE).contains(cible);
            case PERDU -> Set.of(EN_STOCK, RETIRE).contains(cible);
            case RETIRE -> false;
        };
    }

    /** L'appareil est-il chez un usager ? */
    public boolean estChezLUsager() {
        return this == ATTRIBUE || this == ACTIF;
    }

    /** L'appareil compte-t-il dans la réserve disponible (section 12) ? */
    public boolean estDisponible() {
        return this == EN_STOCK;
    }

    public boolean estTerminal() {
        return this == RETIRE;
    }
}
