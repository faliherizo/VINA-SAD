package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.Optional;

/**
 * Une personne sans compte dans Télésoin — l'usager, ou son représentant légal — qui signe sur l'appareil du
 * professionnel présent (ADR-0209, VS-ADR-010 de VinaSign). Son nom est <strong>déclaré</strong> par Télésoin; ce que le
 * fournisseur atteste, c'est la présence du professionnel accompagnant, dont Télésoin certifie l'authentification.
 *
 * @param qualite      la qualité du signataire, code du référentiel du fournisseur ({@code usager},
 *                     {@code representant-legal})
 * @param represente   la personne représentée, exigée d'un représentant et refusée de l'usager lui-même
 * @param accompagnant le professionnel présent, attesté comme un signataire de l'application
 */
public record SignataireSurPlace(String nom, QualiteSurPlace qualite, Optional<String> represente,
                                 SignataireAtteste accompagnant) implements SignatairePersonnel {

    static final int NOM_MAXIMAL = 200;

    public SignataireSurPlace {
        nom = exigerUnNom(nom);
        Objects.requireNonNull(qualite, "qualite");
        Objects.requireNonNull(accompagnant, "accompagnant");
        represente = Objects.requireNonNullElse(represente, Optional.<String>empty()).map(String::strip)
                .filter(texte -> !texte.isEmpty());
        if (qualite.representeQuelquUn() != represente.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.signature.represente-selon-la-qualite",
                    "Un représentant nomme la personne qu'il représente; l'usager signe en son propre nom.");
        }
        represente.ifPresent(SignataireSurPlace::exigerUnNom);
    }

    /** Le professionnel présent : c'est lui que Télésoin atteste, le signataire n'ayant pas de compte. */
    @Override
    public SignataireAtteste atteste() {
        return accompagnant;
    }

    private static String exigerUnNom(String nom) {
        String nettoye = nom == null ? "" : nom.strip();
        if (nettoye.isEmpty() || nettoye.length() > NOM_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.signature.nom-du-signataire",
                    "Le nom du signataire compte de 1 à 200 caractères.");
        }
        return nettoye;
    }
}
