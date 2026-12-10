package ca.vinaitsolution.telesoin.domain.securite;

import java.util.UUID;

/**
 * Information additionnelle transmise « au fur et à mesure » qu'elle est connue (10.23.05 b), rattachée
 * à la rubrique qu'elle précise.
 */
public record Complement(UUID identifiant, RubriqueDuSignalement rubrique, String texte, Signature signature)
        implements InscriptionAuRegistre {

    public Complement {
        Inscriptions.exigerIdentite(identifiant, signature);
        if (rubrique == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.complement-precise-rubrique-signalement-vi",
                    "Un complément précise une rubrique du signalement (i à vi).");
        }
        texte = Textes.exiger(texte, "le complément");
    }
}
