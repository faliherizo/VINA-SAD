package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee.AttributsDuLocataire;

/**
 * L'identité fédérée qu'une liaison préparée attend (ADR-0261) : le fournisseur déclaré par l'établissement
 * ({@code iss}) et, pour Entra ID, son locataire ({@code tid}); puis l'identifiant d'objet ({@code oid}), le sujet
 * ({@code sub}), ou les deux.
 *
 * <p>L'identifiant d'objet est préféré : l'administration le lit au portail Entra ID, et il est stable dans le
 * locataire. Le sujet, propre à l'inscription d'application, convient aux fournisseurs qui ne sont pas Entra ID.
 *
 * @param emetteur  émetteur déclaré par l'établissement au moment de la préparation
 * @param locataire locataire déclaré, ou {@code null} hors Entra ID
 * @param objet     {@code oid} attendu, ou {@code null}
 * @param sujet     {@code sub} attendu, ou {@code null}
 */
public record AttenteDeLiaison(String emetteur, LocataireEntra locataire, ObjetEntra objet, String sujet) {

    public AttenteDeLiaison {
        if (emetteur == null || emetteur.isBlank()
                || emetteur.length() > SujetInstitutionnel.LONGUEUR_MAXIMALE_DE_L_EMETTEUR) {
            throw new LiaisonPrepareeImpossible("refus.domaine.identite.liaison-preparee-sans-fournisseur",
                    "Déclarez d'abord le fournisseur d'identités de l'établissement : une liaison se prépare "
                    + "pour lui.");
        }
        emetteur = sansBarreFinale(emetteur.strip());
        sujet = sujet == null || sujet.isBlank() ? null : sujet.strip();
        if (objet == null && sujet == null) {
            throw new LiaisonPrepareeImpossible("refus.domaine.identite.liaison-preparee-nomme-identite",
                    "Saisissez l'identifiant d'objet Entra ID (Object ID) de la personne, ou le sujet attendu.");
        }
        if (sujet != null && sujet.length() > SujetInstitutionnel.LONGUEUR_MAXIMALE_DU_SUJET) {
            throw new LiaisonPrepareeImpossible("refus.domaine.identite.sujet-institutionnel-1-255-caracteres",
                    "Le sujet attesté par le fournisseur compte de 1 à 255 caractères.");
        }
    }

    /**
     * Ce jeton atteste-t-il l'identité attendue? Même émetteur, même locataire s'il est déclaré, et chaque
     * identifiant attendu concordant : un {@code oid} attendu que le jeton ne porte pas ne concorde pas.
     */
    public boolean estAttesteePar(SujetInstitutionnel attestee, AttributsDuLocataire attributs) {
        return emetteur.equals(sansBarreFinale(attestee.emetteur()))
                && (locataire == null || locataire.concordeAvec(attributs.locataire()))
                && (objet == null || objet.concordeAvec(attributs.objet()))
                && (sujet == null || sujet.equals(attestee.sujet()));
    }

    /**
     * L'émetteur sans sa barre oblique finale : le document de découverte peut la porter ou non, et la configuration
     * l'avoir saisie ou non; c'est le même fournisseur.
     */
    public static String sansBarreFinale(String emetteur) {
        return emetteur.endsWith("/") ? emetteur.substring(0, emetteur.length() - 1) : emetteur;
    }

    /** Le sujet attendu, avec son émetteur, s'il est nommé. */
    public SujetInstitutionnel sujetAttendu() {
        return sujet == null ? null : new SujetInstitutionnel(emetteur, sujet);
    }

    /** Ces deux attentes désignent-elles la même personne, par l'un ou l'autre identifiant? */
    public boolean recoupe(AttenteDeLiaison autre) {
        return emetteur.equals(autre.emetteur)
                && (objet != null && objet.equals(autre.objet) || sujet != null && sujet.equals(autre.sujet));
    }
}
