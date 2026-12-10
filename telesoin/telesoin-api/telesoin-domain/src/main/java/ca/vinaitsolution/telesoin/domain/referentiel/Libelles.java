package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

/**
 * Libellés d'une valeur (ADR-0017) : le français est obligatoire — c'est la langue de la Charte
 * (Contrat 10.03) —, l'anglais facultatif, et toute langue manquante retombe sur le français.
 */
public record Libelles(String francais, String anglais) {

    private static final int LONGUEUR = 120;

    public Libelles {
        francais = nettoyer(francais);
        anglais = nettoyer(anglais);
        if (francais == null) {
            throw new ReferentielInvalide("refus.domaine.referentiel.libelle-francais-obligatoire",
                    "Le libellé français est obligatoire.");
        }
    }

    public static Libelles francais(String francais) {
        return new Libelles(francais, null);
    }

    /** Libellé dans la langue demandée (« fr », « en », « fr-CA »…), le français à défaut. */
    public String dans(String langue) {
        if (langue != null && langue.toLowerCase(java.util.Locale.ROOT).startsWith("en") && anglais != null) {
            return anglais;
        }
        return francais;
    }

    private static String nettoyer(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String propre = texte.strip();
        if (propre.length() > LONGUEUR) {
            throw new ReferentielInvalide("refus.domaine.referentiel.libelle-depasse-caracteres",
                    "Un libellé ne dépasse pas {{longueur}} caractères.",
                    ParametreDeRefus.nombre("longueur", LONGUEUR));
        }
        return propre;
    }
}
