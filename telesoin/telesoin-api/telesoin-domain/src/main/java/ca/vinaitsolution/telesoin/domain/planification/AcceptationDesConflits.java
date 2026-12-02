package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Ce que la personne qui assigne oppose aux conflits relevés (critères 5.3 et 5.5, ADR-0040, US-585) : un motif,
 * et, si un conflit bloque, la dérogation qu'elle demande en toutes lettres.
 *
 * <p>La dérogation n'est jamais implicite : un motif donné pour des avertissements ne lève pas un blocage apparu
 * entre-temps. Elle exige les deux — la demande explicite et la permission de déroger, que seul le cas
 * d'utilisation sait lire — en plus du motif, consigné avec les conflits levés.
 *
 * @param motif               pourquoi l'on passe outre; obligatoire dès qu'un conflit est accepté
 * @param derogationDemandee  vrai si la personne demande de lever les conflits bloquants
 * @param derogationPermise   vrai si ses permissions lui permettent de déroger à la règle de l'établissement
 */
public record AcceptationDesConflits(String motif, boolean derogationDemandee, boolean derogationPermise) {

    public AcceptationDesConflits {
        motif = motif == null || motif.isBlank() ? null : motif.strip();
    }

    /** Un motif d'acceptation des avertissements, sans dérogation. */
    public static AcceptationDesConflits motif(String motif) {
        return new AcceptationDesConflits(motif, false, false);
    }

    public boolean aUnMotif() {
        return motif != null;
    }

    /** Vrai si les conflits bloquants sont levés : demande explicite, permission tenue, motif donné. */
    public boolean leveLesBlocages() {
        return derogationDemandee && derogationPermise && aUnMotif();
    }
}
