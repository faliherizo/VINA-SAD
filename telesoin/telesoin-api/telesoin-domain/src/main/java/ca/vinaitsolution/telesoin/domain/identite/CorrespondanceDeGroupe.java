package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Un groupe du fournisseur d'identités qui <strong>propose</strong> un rôle de l'établissement à la première connexion
 * de ses membres (critère 18.8; ADR-0249).
 *
 * <p>Proposer, et non accorder : l'administration de l'établissement confirme chaque proposition, et la séparation des
 * tâches s'applique à la confirmation comme à toute attribution. Les rôles ne sont jamais recalculés du jeton ensuite;
 * un groupe quitté dans l'annuaire ne retire rien, un groupe rejoint n'ajoute rien.
 *
 * @param groupe          identifiant du groupe tel que le jeton le porte (Entra ID : l'identifiant d'objet, un GUID)
 * @param libelleDuGroupe nom lisible du groupe pour l'écran, ou {@code null}
 * @param declaration     qui a déclaré la correspondance, et quand
 */
public record CorrespondanceDeGroupe(UUID identifiant, IdentifiantEtablissement etablissement, String groupe,
                                     String libelleDuGroupe, IdentifiantRole role, SignatureDeVersion declaration) {

    private static final Pattern GROUPE = Pattern.compile("[A-Za-z0-9._@-]{1,64}");
    private static final int LONGUEUR_LIBELLE = 120;

    public CorrespondanceDeGroupe {
        if (identifiant == null || etablissement == null || role == null || declaration == null) {
            throw new RegleMetierViolee("refus.domaine.identite.correspondance-groupe-complete",
                    "Une correspondance nomme son établissement, le rôle proposé et qui l'a déclarée.");
        }
        String net = groupe == null ? "" : groupe.strip();
        if (!GROUPE.matcher(net).matches()) {
            throw new RegleMetierViolee("refus.domaine.identite.groupe-du-fournisseur-invalide",
                    "Le groupe se désigne par l'identifiant que porte le jeton (1 à 64 caractères : lettres, chiffres, "
                    + "point, tiret, soulignement ou arobase), par exemple l'identifiant d'objet Entra ID.");
        }
        groupe = net;
        libelleDuGroupe = libelleDuGroupe == null || libelleDuGroupe.isBlank() ? null : libelleDuGroupe.strip();
        if (libelleDuGroupe != null && libelleDuGroupe.length() > LONGUEUR_LIBELLE) {
            throw new RegleMetierViolee("refus.domaine.identite.libelle-groupe-120",
                    "Le nom du groupe compte au plus 120 caractères.");
        }
    }

    /** Cette correspondance relie-t-elle déjà ce groupe à ce rôle ? */
    public boolean relie(String autreGroupe, IdentifiantRole autreRole) {
        return groupe.equals(autreGroupe) && role.equals(autreRole);
    }
}
