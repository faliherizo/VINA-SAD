package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La personne, telle que son fournisseur d'identités la désigne <strong>pour toujours</strong> : le couple émetteur
 * ({@code iss}) et sujet ({@code sub}) du jeton d'identité (OpenID Connect Core 1.0, § 5.7 : « the sub (subject) and
 * iss (issuer) Claims, used together, are the only Claims that an RP can rely upon as a stable identifier for the
 * End-User »; ADR-0158).
 *
 * <p>Ni le nom d'utilisateur ({@code preferred_username}, l'UPN d'Entra ID) ni le courriel n'en tiennent lieu : l'un et
 * l'autre se modifient et se <em>réattribuent</em> — un départ libère une adresse, un homonyme la reçoit — et le compte
 * de l'ancien titulaire, avec ses accès aux dossiers de santé, passerait au nouveau.
 *
 * <p>Le sujet est comparé <strong>tel quel</strong>, sans changer sa casse : la spécification le déclare sensible à
 * la casse, et deux sujets qui ne diffèrent que par elle désignent deux personnes.
 */
public record SujetInstitutionnel(String emetteur, String sujet) {

    /** OpenID Connect Core 1.0 : le sujet ne dépasse pas 255 caractères ASCII. */
    static final int LONGUEUR_MAXIMALE_DU_SUJET = 255;

    /** Longueur de la colonne de l'émetteur, comme pour la configuration du fournisseur. */
    static final int LONGUEUR_MAXIMALE_DE_L_EMETTEUR = 512;

    public SujetInstitutionnel {
        if (emetteur == null || emetteur.isBlank() || emetteur.length() > LONGUEUR_MAXIMALE_DE_L_EMETTEUR) {
            throw new RegleMetierViolee("refus.domaine.identite.sujet-institutionnel-nomme-son-emetteur",
                    "Un sujet institutionnel nomme l'émetteur qui l'atteste.");
        }
        if (sujet == null || sujet.isBlank() || sujet.length() > LONGUEUR_MAXIMALE_DU_SUJET) {
            throw new RegleMetierViolee("refus.domaine.identite.sujet-institutionnel-1-255-caracteres",
                    "Le sujet attesté par le fournisseur compte de 1 à 255 caractères.");
        }
    }
}
