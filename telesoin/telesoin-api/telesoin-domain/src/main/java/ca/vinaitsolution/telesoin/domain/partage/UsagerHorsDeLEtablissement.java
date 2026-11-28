package ca.vinaitsolution.telesoin.domain.partage;

/**
 * Écriture refusée : l'usager visé n'est pas inscrit dans l'établissement de la session (C-2026-006).
 *
 * <p>Introuvable, et non interdit : répondre 403 révélerait qu'un usager de cet identifiant existe
 * ailleurs. Le refus est le même pour un identifiant inconnu partout.
 */
public final class UsagerHorsDeLEtablissement extends RessourceIntrouvable {

    public static final String CLE = "refus.domaine.partage.usager-hors-de-l-etablissement";

    public UsagerHorsDeLEtablissement() {
        // La clé s'écrit en littéral : l'essai d'architecture des refus la rapproche ainsi du français déclaré.
        super("refus.domaine.partage.usager-hors-de-l-etablissement", "Usager introuvable.");
    }
}
