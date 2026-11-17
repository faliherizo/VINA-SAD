package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Longueur minimale des mots de passe, paramètre de l'établissement (DYN-05).
 *
 * <p>Le paramètre ne descend jamais sous le plancher de la plateforme : son schéma le borne à 12. Un
 * établissement peut exiger davantage — c'est sa politique de sécurité —, jamais moins.
 */
public class PolitiqueDesMotsDePasse {

    static final String MODULE = "identite";
    static final String PARAMETRE = "motDePasseLongueurMinimale";

    private final ParametresDEtablissement parametres;
    private final EmpreinteMotDePasse empreintes;

    public PolitiqueDesMotsDePasse(ParametresDEtablissement parametres, EmpreinteMotDePasse empreintes) {
        this.parametres = parametres;
        this.empreintes = empreintes;
    }

    public void exigerAcceptable(IdentifiantEtablissement etablissement, String motDePasse) {
        long minimum = parametres.enVigueur(etablissement, MODULE).entier(PARAMETRE);
        if (motDePasse == null || motDePasse.length() < minimum) {
            throw new RegleMetierViolee("Le mot de passe compte au moins %d caractères.".formatted(minimum));
        }
    }

    /** Valide, puis calcule l'empreinte : on n'enregistre jamais un mot de passe refusé. */
    public String empreinteAcceptable(IdentifiantEtablissement etablissement, String motDePasse) {
        exigerAcceptable(etablissement, motDePasse);
        return empreintes.calculer(motDePasse);
    }
}
